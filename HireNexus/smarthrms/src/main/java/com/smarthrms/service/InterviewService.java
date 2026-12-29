package com.smarthrms.service;

import com.smarthrms.dto.InterviewBusySlot;
import com.smarthrms.recruitment.RecruitmentStore;
import com.smarthrms.entity.Application;
import com.smarthrms.enums.ApplicationStatus;
import com.smarthrms.entity.Interview;
import com.smarthrms.entity.User;
import com.smarthrms.enums.InterviewStatus;
import com.smarthrms.enums.Role;
import com.smarthrms.repository.ApplicationRepository;
import com.smarthrms.repository.InterviewRepository;
import com.smarthrms.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.smarthrms.notification.NotificationEvents;
import com.smarthrms.notification.NotificationEvent.Type;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.TreeSet;
import java.util.List;
import java.util.Objects;

@Service
public class InterviewService {

    private static final EnumSet<InterviewStatus> ACTIVE =
            EnumSet.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED);

    private final NotificationEvents notifications;
    private final RecruitmentStore recruitment;

    private final InterviewRepository interviewRepository;
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;

    public InterviewService(
            InterviewRepository interviewRepository,
            ApplicationRepository applicationRepository,
            UserRepository userRepository,
            NotificationEvents notifications, RecruitmentStore recruitment) {

        this.interviewRepository = interviewRepository;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.notifications = notifications;
        this.recruitment = recruitment;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Interview scheduleInterview(
            Long applicationId,
            LocalDateTime scheduledAt,
            Integer durationMinutes,
            String meetingLink,
            Long interviewerId,
            String email,
            boolean isAdmin) {

        Application application = applicationRepository
                .findForUpdate(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Application not found"));

        if (!isAdmin &&
                (application.getJob().getRecruiter() == null ||
                        !Objects.equals(
                                application.getJob()
                                        .getRecruiter().getEmail(),
                                email))) {

            throw new AccessDeniedException(
                    "You are not authorized to schedule an interview for this application");
        }

        if (scheduledAt == null ||
                !scheduledAt.isAfter(LocalDateTime.now())) {

            throw new IllegalArgumentException(
                    "Interview must be scheduled for a future date and time");
        }

        if (durationMinutes == null || durationMinutes <= 0 || durationMinutes > 240) {

            throw new IllegalArgumentException(
                    "Interview duration must be between 1 and 240 minutes");
        }

        if (interviewerId == null || interviewerId <= 0) {

            throw new IllegalArgumentException(
                    "Valid interviewer ID is required");
        }

        validateMeetingLink(meetingLink);
        ensureOpenApplication(application);
        if (!EnumSet.of(ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW).contains(application.getStatus()))
            throw new IllegalStateException("Shortlist the application before scheduling an interview");
        User interviewer = lockParticipants(application, interviewerId);
        if (!scheduledAt.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Interview must still be in the future");
        }
        checkAvailable(application, interviewerId, null, scheduledAt, durationMinutes);

        Interview interview = new Interview();

        interview.setApplication(application);
        interview.setInterviewer(interviewer);
        interview.setScheduledAt(scheduledAt);
        interview.setDurationMinutes(durationMinutes);
        interview.setMeetingLink(meetingLink);
        interview.setStatus(InterviewStatus.SCHEDULED);
        interview.bumpScheduleRevision();

        Interview saved = interviewRepository.save(interview);
        notifications.interview(Type.INTERVIEW_SCHEDULED, saved);
        recruitment.audit(applicationId,"INTERVIEW",saved.getId(),email,"SCHEDULED",null,"SCHEDULED");
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Interview> getInterviewsByApplication(
            Long applicationId,
            String email,
            boolean isAdmin,
            boolean isRecruiter) {

        Application application = applicationRepository
                .findById(applicationId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Application not found"));

        if (!isAdmin) {

            boolean hasAccess;

            if (isRecruiter) {

                hasAccess =
                        application.getJob().getRecruiter() != null &&
                                Objects.equals(
                                        application.getJob()
                                                .getRecruiter().getEmail(),
                                        email);

            } else {

                hasAccess =
                        application.getCandidate() != null &&
                                application.getCandidate().getUser() != null &&
                                Objects.equals(
                                        application.getCandidate()
                                                .getUser().getEmail(),
                                        email);
            }

            if (!hasAccess) {

                throw new AccessDeniedException(
                        "You are not authorized to view these interviews");
            }
        }

        return interviewRepository
                .findByApplication_Id(applicationId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Interview updateInterviewStatus(
            Long interviewId,
            InterviewStatus newStatus,
            String email,
            boolean isAdmin) {

        if (newStatus == null) {

            throw new IllegalArgumentException(
                    "Interview status cannot be null");
        }

        Long applicationId = interviewRepository.findApplicationId(interviewId).orElseThrow(() -> new EntityNotFoundException("Interview not found"));
        applicationRepository.findForUpdate(applicationId).orElseThrow(() -> new EntityNotFoundException("Application not found"));
        Interview interview = interviewRepository
                .findForUpdate(interviewId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Interview not found"));

        if (!isAdmin &&
                (interview.getApplication()
                        .getJob().getRecruiter() == null ||
                        !Objects.equals(
                                interview.getApplication().getJob()
                                        .getRecruiter().getEmail(),
                                email))) {

            throw new AccessDeniedException(
                    "You are not authorized to update this interview");
        }

        if (newStatus == InterviewStatus.RESCHEDULED) {
            throw new IllegalArgumentException("Use the reschedule endpoint to change interview time");
        }
        InterviewStatus currentStatus = interview.getStatus();

        if (currentStatus == newStatus) {
            return interview;
        }

        if (currentStatus == InterviewStatus.COMPLETED ||
                currentStatus == InterviewStatus.CANCELLED) {

            throw new IllegalArgumentException(
                    "Cannot update a completed or cancelled interview");
        }

        boolean validTransition =
                (currentStatus == InterviewStatus.SCHEDULED &&
                        (newStatus == InterviewStatus.RESCHEDULED ||
                                newStatus == InterviewStatus.COMPLETED ||
                                newStatus == InterviewStatus.CANCELLED))
                        ||
                        (currentStatus == InterviewStatus.RESCHEDULED &&
                                (newStatus == InterviewStatus.COMPLETED ||
                                        newStatus == InterviewStatus.CANCELLED));

        if (!validTransition) {

            throw new IllegalArgumentException(
                    "Invalid interview status transition");
        }

        if(newStatus == InterviewStatus.COMPLETED && interview.getScheduledAt().isAfter(LocalDateTime.now()))
            throw new IllegalStateException("An interview cannot be completed before its scheduled start");
        interview.setStatus(newStatus);
        interview.bumpScheduleRevision();
        Interview saved = interviewRepository.save(interview);
        if (newStatus == InterviewStatus.CANCELLED) notifications.interview(Type.INTERVIEW_CANCELLED, saved);
        recruitment.audit(applicationId,"INTERVIEW",saved.getId(),email,"STATUS_CHANGED",currentStatus.name(),newStatus.name());
        recruitment.jdbc().update("UPDATE hn_reschedule_request SET state='CLOSED' WHERE interview_id=? AND state='PENDING'", interviewId);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Interview> getAssignedInterviews(String email) {
        return interviewRepository.findByInterviewer_EmailOrderByScheduledAtAsc(email);
    }

    private Interview ownedInterview(Long id, String email, boolean admin) {
        Long applicationId = interviewRepository.findApplicationId(id).orElseThrow(() -> new EntityNotFoundException("Interview not found"));
        applicationRepository.findForUpdate(applicationId).orElseThrow(() -> new EntityNotFoundException("Application not found"));
        Interview interview = interviewRepository.findForUpdate(id).orElseThrow(() -> new EntityNotFoundException("Interview not found"));
        if (!admin && (interview.getApplication().getJob().getRecruiter() == null || !Objects.equals(interview.getApplication().getJob().getRecruiter().getEmail(), email))) {
            throw new AccessDeniedException("You do not own this interview");
        }
        return interview;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Interview assignInterviewer(Long id, Long interviewerId, String email, boolean admin) {
        Interview interview = ownedInterview(id, email, admin);
        if (!ACTIVE.contains(interview.getStatus())) {
            throw new IllegalStateException("Cannot change interviewer for a completed or cancelled interview");
        }
        ensureOpenApplication(interview.getApplication());
        if (interviewerId == null || interviewerId <= 0) {
            throw new IllegalArgumentException("Valid interviewer ID is required");
        }
        User previous = interview.getInterviewer();
        if (previous != null && Objects.equals(previous.getId(), interviewerId)) return interview;
        User user = lockParticipants(interview.getApplication(), interviewerId);
        checkAvailable(interview.getApplication(), interviewerId, id,
                interview.getScheduledAt(), interview.getDurationMinutes());
        interview.setInterviewer(user);
        interview.bumpScheduleRevision();
        Interview saved = interviewRepository.save(interview);
        notifications.interviewerReassigned(saved, previous);
        recruitment.audit(saved.getApplication().getId(),"INTERVIEW",saved.getId(),email,"INTERVIEWER_CHANGED",previous==null?null:previous.getId().toString(),user.getId().toString());
        return saved;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Interview reschedule(Long id, LocalDateTime time, String email, boolean admin) {
        Interview interview = ownedInterview(id, email, admin);
        if (!ACTIVE.contains(interview.getStatus())) throw new IllegalStateException("Interview is closed");
        ensureOpenApplication(interview.getApplication());
        if (time == null || !time.isAfter(LocalDateTime.now())) throw new IllegalArgumentException("New time must be in the future");
        if (time.equals(interview.getScheduledAt())) return interview;
        if (interview.getInterviewer() == null) {
            throw new IllegalStateException("Assign an interviewer before rescheduling");
        }
        Long interviewerId = interview.getInterviewer().getId();
        lockParticipants(interview.getApplication(), interviewerId);
        if (!time.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("New time must still be in the future");
        }
        checkAvailable(interview.getApplication(), interviewerId, id, time, interview.getDurationMinutes());
        interview.setScheduledAt(time);
        interview.bumpScheduleRevision();
        interview.setStatus(InterviewStatus.RESCHEDULED);
        Interview saved = interviewRepository.save(interview);
        notifications.interview(Type.INTERVIEW_RESCHEDULED, saved);
        recruitment.audit(saved.getApplication().getId(),"INTERVIEW",saved.getId(),email,"RESCHEDULED",null,"RESCHEDULED");
        recruitment.jdbc().update("UPDATE hn_reschedule_request SET state='RESOLVED' WHERE interview_id=? AND state='PENDING'", id);
        return saved;
    }

    public static void validateMeetingLink(String link) {
        if (link == null || link.isBlank()) return;
        if (link.length() > 255)
            throw new IllegalArgumentException("Meeting URL must be at most 255 characters");
        try {
            var uri = java.net.URI.create(link);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null)
                throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Meeting link must be a valid HTTP or HTTPS URL");
        }
    }

    private void ensureOpenApplication(Application application) {
        if (EnumSet.of(ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN, ApplicationStatus.HIRED, ApplicationStatus.SELECTED)
                .contains(application.getStatus())) {
            throw new IllegalStateException("Cannot book an interview for a closed application");
        }
    }

    // Stable database locks on both participant user rows, even when no interviews exist yet.
    // Taking them in ID order avoids two booking transactions acquiring them in opposite order.
    private User lockParticipants(Application application, Long interviewerId) {
        Long candidateUserId = application.getCandidate().getUser().getId();
        var ids = new TreeSet<Long>();
        ids.add(candidateUserId);
        ids.add(interviewerId);
        User interviewer = null;
        for (Long id : ids) {
            User locked = userRepository.findForUpdate(id)
                    .orElseThrow(() -> new EntityNotFoundException("Interview participant not found"));
            if (id.equals(interviewerId)) interviewer = locked;
        }
        if (interviewer == null || interviewer.getRole() != Role.INTERVIEWER) {
            throw new IllegalArgumentException("Selected user is not an interviewer");
        }
        return interviewer;
    }

    private void checkAvailable(Application application, Long interviewerId, Long excludeId,
                                LocalDateTime start, Integer duration) {
        LocalDateTime end = InterviewSchedulingRules.end(start, duration);
        Long candidateId = application.getCandidate().getId();
        var windows = interviewRepository.findActiveWindowsBefore(interviewerId, candidateId, ACTIVE, end);
        InterviewSchedulingRules.requireAvailable(windows, interviewerId, candidateId, excludeId, start, end);
        recruitment.checkPolicy(application,interviewerId,excludeId,start,duration);
    }

    @Transactional(readOnly = true)
    public List<InterviewBusySlot> getInterviewerAvailability(Long interviewerId, LocalDate date) {
        if (date == null) throw new IllegalArgumentException("Date is required");
        User user = userRepository.findById(interviewerId)
                .orElseThrow(() -> new EntityNotFoundException("Interviewer not found"));
        if (user.getRole() != Role.INTERVIEWER) {
            throw new IllegalArgumentException("Selected user is not an interviewer");
        }
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        var windows = interviewRepository.findActiveWindowsBefore(interviewerId, null, ACTIVE, end);
        return InterviewSchedulingRules.busySlots(windows, start, end);
    }
}
