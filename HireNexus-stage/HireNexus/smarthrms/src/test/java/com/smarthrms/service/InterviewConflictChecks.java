package com.smarthrms.service;

import com.smarthrms.dto.*;
import com.smarthrms.entity.*;
import com.smarthrms.enums.*;
import com.smarthrms.notification.NotificationEvents;
import com.smarthrms.notification.NotificationEvent.Type;
import com.smarthrms.repository.*;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.*;

final class InterviewConflictChecks {
    private static final LocalDateTime START = LocalDateTime.of(2099, 4, 10, 10, 0);
    private static final LocalDateTime END = START.plusHours(1);

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static void expectConflict(Runnable request, String contains) {
        try { request.run(); }
        catch (IllegalStateException ex) {
            check(ex.getMessage().contains(contains), "Wrong conflict: " + ex.getMessage());
            return;
        }
        throw new AssertionError("Expected conflict containing " + contains);
    }

    static void overlapBoundaries() {
        check(InterviewSchedulingRules.overlaps(START, END, START, END), "same time");
        check(InterviewSchedulingRules.overlaps(START, END, START.minusMinutes(30), START.plusMinutes(1)), "starts earlier");
        check(InterviewSchedulingRules.overlaps(START, END, START.plusMinutes(30), END.plusMinutes(30)), "ends later");
        check(InterviewSchedulingRules.overlaps(START, END, START.plusMinutes(15), START.plusMinutes(30)), "contained");
        check(InterviewSchedulingRules.overlaps(START, END, START.minusHours(1), END.plusHours(1)), "enclosing");
        check(!InterviewSchedulingRules.overlaps(START, END, END, END.plusHours(1)), "back to back");
        check(!InterviewSchedulingRules.overlaps(START, END, START.minusHours(1), START), "back to back earlier");
        check(!InterviewSchedulingRules.overlaps(START, END, END.plusMinutes(1), END.plusHours(1)), "disjoint");
    }

    static void participantAndSelfExclusion() {
        var window = new InterviewWindow(50L, 20L, 5L, START, 60);
        var list = List.of(window);
        expectConflict(() -> InterviewSchedulingRules.requireAvailable(list,20L,6L,null,START,END), "interviewer");
        expectConflict(() -> InterviewSchedulingRules.requireAvailable(list,21L,5L,null,START,END), "candidate");
        InterviewSchedulingRules.requireAvailable(list,20L,5L,50L,START,END);
        InterviewSchedulingRules.requireAvailable(list,21L,6L,null,START,END);
        InterviewSchedulingRules.requireAvailable(list,20L,5L,null,END,END.plusMinutes(30));
        expectConflict(() -> InterviewSchedulingRules.requireAvailable(
                List.of(new InterviewWindow(51L,20L,5L,START,null)),20L,5L,null,START,END), "invalid duration");
    }

    static void midnightAndMergedAvailability() {
        LocalDateTime midnight = START.toLocalDate().atStartOfDay();
        var blocks = InterviewSchedulingRules.busySlots(List.of(
                new InterviewWindow(1L,20L,5L,midnight.minusMinutes(30),60),
                new InterviewWindow(2L,20L,6L,midnight.plusMinutes(20),60),
                new InterviewWindow(3L,20L,7L,midnight.plusHours(23),120),
                new InterviewWindow(4L,20L,8L,midnight.minusDays(1),30)), midnight, midnight.plusDays(1));
        check(blocks.equals(List.of(new InterviewBusySlot(midnight, midnight.plusMinutes(80)),
                new InterviewBusySlot(midnight.plusHours(23), midnight.plusDays(1)))), "busy ranges");
    }

    // Repositories are stand-ins only: this checks the Java service path, not MySQL locks.
    static final class Fixture {
        final Application app = identified(new Application(), 100L);
        final Interview existing = identified(new Interview(), 50L);
        final User candidateUser = person(10L, Role.CANDIDATE);
        final User interviewer = person(20L, Role.INTERVIEWER);
        final User other = person(21L, Role.INTERVIEWER);
        final List<Long> lockOrder = new ArrayList<>();
        List<InterviewWindow> windows = List.of();
        int saves, events, reassignments;
        User oldInterviewer;
        final InterviewService service;

        Fixture() {
            Candidate candidate = identified(new Candidate(), 5L);
            candidate.setUser(candidateUser);
            app.setCandidate(candidate);
            app.setJob(new Job());
            app.setStatus(ApplicationStatus.SHORTLISTED);
            existing.setApplication(app);
            existing.setInterviewer(interviewer);
            existing.setScheduledAt(START);
            existing.setDurationMinutes(60);
            existing.setStatus(InterviewStatus.SCHEDULED);
            var users = proxy(UserRepository.class, (method, args) -> {
                Long id = (Long)args[0];
                if (method.equals("findForUpdate")) lockOrder.add(id);
                if (method.equals("findForUpdate") || method.equals("findById"))
                    return Optional.of(id.equals(10L) ? candidateUser : id.equals(20L) ? interviewer : other);
                throw new AssertionError(method);
            });
            var interviews = proxy(InterviewRepository.class, (method, args) -> switch(method) {
                case "findForUpdate" -> Optional.of(existing);
                case "findApplicationId" -> Optional.of(100L);
                case "findActiveWindowsBefore" -> {
                    check(((Collection<?>)args[2]).equals(EnumSet.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED)), "active statuses");
                    yield windows;
                }
                case "save" -> { saves++; yield args[0]; }
                default -> throw new AssertionError(method);
            });
            var applications = proxy(ApplicationRepository.class, (method, args) -> {
                if (method.equals("findById") || method.equals("findForUpdate")) return Optional.of(app);
                throw new AssertionError(method);
            });
            var notifications = new NotificationEvents(null, false) {
                @Override public void interview(Type type, Interview i) { events++; }
                @Override public void interviewerReassigned(Interview i, User old) {
                    reassignments++; oldInterviewer = old;
                }
            };
            var jdbc = new org.springframework.jdbc.core.JdbcTemplate() {
                @Override public int update(String sql, Object... args) { return 1; }
            };
            var recruitment = new com.smarthrms.recruitment.RecruitmentStore(jdbc, applications, interviews, users) {
                @Override public void checkPolicy(Application a,Long interviewer,Long excluding,LocalDateTime start,int duration) {}
                @Override public void audit(Long app,String entity,Long id,String actor,String action,String from,String to) {}
            };
            service = new InterviewService(interviews, applications, users, notifications, recruitment);
        }

        Interview schedule() { return service.scheduleInterview(100L, START, 60, "", 20L, "admin", true); }
        void noWrites() { check(saves == 0 && events == 0 && reassignments == 0, "failed booking wrote data or notifications"); }
    }

    static void rejectsScheduleForBothParticipants() {
        var f = new Fixture();
        f.windows = List.of(new InterviewWindow(99L,20L,6L,START.plusMinutes(30),60));
        expectConflict(f::schedule,"interviewer");
        f.noWrites();
        check(f.lockOrder.equals(List.of(10L,20L)), "participant lock ordering");
        var g = new Fixture();
        g.windows = List.of(new InterviewWindow(99L,21L,5L,START,60));
        expectConflict(g::schedule,"candidate");
        g.noWrites();
    }

    static void allowsFreeScheduleAndRejectsClosedApplication() {
        var f = new Fixture();
        f.windows = List.of(new InterviewWindow(99L,20L,6L,END,30));
        f.schedule();
        check(f.saves == 1 && f.events == 1, "free booking did not save and notify");
        var closed = new Fixture();
        closed.app.setStatus(ApplicationStatus.WITHDRAWN);
        expectConflict(closed::schedule,"closed application");
        closed.noWrites();
    }

    static void rescheduleRejectsConflictAndIgnoresOwnRecord() {
        var f = new Fixture();
        f.windows = List.of(new InterviewWindow(99L,21L,5L,END,60));
        expectConflict(() -> f.service.reschedule(50L,END,"admin",true),"candidate");
        f.noWrites();
        check(f.existing.getScheduledAt().equals(START), "failed reschedule changed time");
        var g = new Fixture();
        g.windows = List.of(new InterviewWindow(50L,20L,5L,START,60));
        g.service.reschedule(50L,START.plusMinutes(30),"admin",true);
        check(g.saves == 1 && g.events == 1 && g.existing.getStatus() == InterviewStatus.RESCHEDULED, "valid reschedule");
        var h = new Fixture();
        h.service.reschedule(50L,START,"admin",true);
        h.noWrites();
    }

    static void reassignRejectsConflictAndNotifiesCorrectly() {
        var f = new Fixture();
        f.windows = List.of(new InterviewWindow(99L,21L,6L,START,60));
        expectConflict(() -> f.service.assignInterviewer(50L,21L,"admin",true),"interviewer");
        f.noWrites();
        check(f.existing.getInterviewer().equals(f.interviewer), "failed reassignment changed interviewer");
        var g = new Fixture();
        g.windows = List.of(new InterviewWindow(50L,20L,5L,START,60));
        g.service.assignInterviewer(50L,21L,"admin",true);
        check(g.saves == 1 && g.reassignments == 1 && g.oldInterviewer == g.interviewer
                && g.existing.getInterviewer() == g.other, "reassignment");
        var h = new Fixture();
        h.service.assignInterviewer(50L,20L,"admin",true);
        h.noWrites();
    }

    static void closedInterviewsCannotBeRebooked() {
        var f = new Fixture();
        f.existing.setStatus(InterviewStatus.CANCELLED);
        expectConflict(() -> f.service.reschedule(50L,END,"admin",true),"closed");
        expectConflict(() -> f.service.assignInterviewer(50L,21L,"admin",true),"completed or cancelled");
        f.noWrites();
    }

    static <T> T identified(T entity, Long id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
            return entity;
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    static User person(Long id, Role role) {
        User u = identified(new User(), id);
        u.setRole(role);
        u.setName("Test");
        u.setEmail("test" + id + "@example.test");
        return u;
    }
    interface Call { Object invoke(String method, Object[] args); }
    static <T> T proxy(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> call.invoke(method.getName(), args)));
    }
    static void manualBookingValidation() {
        var applied = new Fixture();
        applied.app.setStatus(ApplicationStatus.APPLIED);
        expectConflict(applied::schedule,"Shortlist");
        applied.noWrites();
        InterviewService.validateMeetingLink("");
        InterviewService.validateMeetingLink("https://meet.example.test/meeting");
        for (String bad : java.util.List.of("javascript:alert(1)", "http://", "https://user@meet.example.test", "https://meet.example.test/"+"x".repeat(256))) {
            try {
                InterviewService.validateMeetingLink(bad);
                throw new AssertionError("Invalid meeting URL was accepted");
            } catch (IllegalArgumentException expected) {}
        }
    }
    public static void main(String[] args) {
        overlapBoundaries();
        participantAndSelfExclusion();
        midnightAndMergedAvailability();
        rejectsScheduleForBothParticipants();
        allowsFreeScheduleAndRejectsClosedApplication();
        rescheduleRejectsConflictAndIgnoresOwnRecord();
        reassignRejectsConflictAndNotifiesCorrectly();
        closedInterviewsCannotBeRebooked();
        manualBookingValidation();
        System.out.println("PASS: 9 interview conflict/validation test groups");
    }
}
