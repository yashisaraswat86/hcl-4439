package com.smarthrms.recruitment;

import com.smarthrms.entity.*;
import com.smarthrms.enums.*;
import com.smarthrms.notification.NotificationEvents;
import com.smarthrms.notification.NotificationEvent.Type;
import com.smarthrms.repository.*;
import com.smarthrms.service.InterviewService;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import jakarta.persistence.EntityNotFoundException;

@Service
public class BookingService {
    private final RecruitmentStore store;
    private final ApplicationRepository apps;
    private final InterviewRepository interviews;
    private final InterviewService booking;
    private final NotificationEvents notifications;
    public BookingService(RecruitmentStore store,ApplicationRepository apps,InterviewRepository interviews,InterviewService booking,NotificationEvents notifications) {
        this.store=store;this.apps=apps;this.interviews=interviews;this.booking=booking;this.notifications=notifications;
    }
    public record Choice(Long interviewerId,LocalDateTime start) {}
    public record InviteRequest(Integer durationMinutes,String meetingLink,List<Choice> choices) {}
    public record Claim(Long slotId) {}
    private static LocalDateTime date(Object o) { return o instanceof java.sql.Timestamp t?t.toLocalDateTime():o instanceof LocalDateTime l?l:LocalDateTime.parse(o.toString().replace(" ","T")); }
    private static long id(Object value) { return ((Number)value).longValue(); }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Map<String,Object> invite(Long appId,String actor,boolean admin,InviteRequest req) {
        if(req==null||req.durationMinutes()==null||req.durationMinutes()<15||req.durationMinutes()>240||req.choices()==null||req.choices().isEmpty()||req.choices().size()>3)
            throw new IllegalArgumentException("Choose one to three possible slots of 15–240 minutes");
        var app=apps.findForUpdate(appId).orElseThrow(()->new EntityNotFoundException("Application not found"));
        store.app(appId,actor,true,admin); store.requireOpen(app);
        InterviewService.validateMeetingLink(req.meetingLink());
        var unique=new HashSet<Choice>();
        for(Choice c:req.choices()) {
            if(c==null||c.interviewerId()==null||c.start()==null||!unique.add(c)) throw new IllegalArgumentException("Invalid or duplicate option");
            // Validate against the same deterministic suggestions; a choice is advisory until claimed.
            boolean offered=store.suggest(appId,actor,admin,c.start().toLocalDate(),req.durationMinutes(),c.interviewerId(),null)
                    .stream().anyMatch(s->s.start().equals(c.start()));
            if(!offered) throw new IllegalStateException("A selected slot is no longer available; refresh suggestions");
        }
        LocalDateTime expiry=LocalDateTime.now().plusHours(48);
        var j=store.jdbc();
        j.update("UPDATE hn_booking_invite SET state='SUPERSEDED' WHERE application_id=? AND state='OPEN'",appId);
        var key=new org.springframework.jdbc.support.GeneratedKeyHolder();
        j.update(con->{var ps=con.prepareStatement("INSERT INTO hn_booking_invite(application_id,created_by,duration_minutes,meeting_link,expires_at,state,created_at) VALUES(?,?,?,?,?,'OPEN',?)",java.sql.Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,appId);ps.setString(2,actor);ps.setInt(3,req.durationMinutes());ps.setString(4,req.meetingLink());ps.setObject(5,expiry);ps.setObject(6,LocalDateTime.now());return ps;},key);
        long invite=Objects.requireNonNull(key.getKey()).longValue();
        for(Choice c:req.choices()) j.update("INSERT INTO hn_booking_slot(invite_id,interviewer_id,starts_at) VALUES(?,?,?)",invite,c.interviewerId(),c.start());
        store.audit(appId,"INVITATION",invite,actor,"SLOTS_PROPOSED",null,"OPEN");
        notifications.candidate(Type.INTERVIEW_INVITATION,app);
        return Map.of("id",invite,"expiresAt",expiry);
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> list(String actor) {
        var rows=store.jdbc().queryForList("""
            SELECT b.id,b.application_id,b.duration_minutes,b.expires_at,b.state,b.interview_id,j.title,a.status AS application_status
            FROM hn_booking_invite b JOIN applications a ON a.id=b.application_id
            JOIN candidates c ON c.id=a.candidate_id JOIN users u ON u.id=c.user_id JOIN jobs j ON j.id=a.job_id
            WHERE u.email=? ORDER BY b.id DESC LIMIT 100
            """,actor);
        return rows.stream().map(row->{var m=new LinkedHashMap<String,Object>(row);
            if("OPEN".equals(m.get("state"))) {
                if(!Set.of("SHORTLISTED","INTERVIEW").contains(m.get("application_status")))m.put("state","CLOSED");
                else if(!date(m.get("expires_at")).isAfter(LocalDateTime.now()))m.put("state","EXPIRED");
            }
            m.remove("application_status");
            m.put("slots",store.jdbc().queryForList("SELECT s.id,s.starts_at,s.interviewer_id,u.name AS interviewer_name FROM hn_booking_slot s JOIN users u ON u.id=s.interviewer_id WHERE s.invite_id=? ORDER BY s.starts_at",row.get("id")));
            return m;}).map(m->(Map<String,Object>)m).toList();
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Map<String,Object> claim(Long invite,Long slotId,String actor) {
        var j=store.jdbc();
        Long appId=j.query("SELECT application_id FROM hn_booking_invite WHERE id=?",(r,i)->r.getLong(1),invite).stream().findFirst().orElseThrow(()->new EntityNotFoundException("Invitation not found"));
        var app=apps.findForUpdate(appId).orElseThrow(()->new EntityNotFoundException("Application not found"));
        store.app(appId,actor,false,false); store.requireOpen(app);
        var row=j.queryForList("SELECT * FROM hn_booking_invite WHERE id=? FOR UPDATE",invite).stream().findFirst().orElseThrow();
        if(!"OPEN".equals(row.get("state"))||!date(row.get("expires_at")).isAfter(LocalDateTime.now())) throw new IllegalStateException("Invitation is no longer open");
        var slot=j.queryForList("SELECT * FROM hn_booking_slot WHERE invite_id=? AND id=?",invite,slotId).stream().findFirst().orElseThrow(()->new IllegalArgumentException("Slot does not belong to this invitation"));
        if(app.getJob().getRecruiter()==null) throw new IllegalStateException("Job has no recruiter");
        // Candidate was authenticated and authorized above. The saved application owner is used for the existing booking service.
        var saved=booking.scheduleInterview(appId,date(slot.get("starts_at")),((Number)row.get("duration_minutes")).intValue(),(String)row.get("meeting_link"),id(slot.get("interviewer_id")),app.getJob().getRecruiter().getEmail(),false);
        j.update("UPDATE hn_booking_invite SET state='CLAIMED',interview_id=? WHERE id=?",saved.getId(),invite);
        store.audit(appId,"INVITATION",invite,actor,"SLOT_CLAIMED","OPEN","CLAIMED");
        return Map.of("interviewId",saved.getId(),"scheduledAt",saved.getScheduledAt());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void requestReschedule(Long interviewId,String actor,String reason) {
        if(reason==null||reason.isBlank()||reason.length()>500) throw new IllegalArgumentException("Provide a reason of up to 500 characters");
        Long appId=interviews.findApplicationId(interviewId).orElseThrow(()->new EntityNotFoundException("Interview not found"));
        apps.findForUpdate(appId).orElseThrow(); store.app(appId,actor,false,false);
        var i=interviews.findForUpdate(interviewId).orElseThrow();
        if(!RecruitmentStore.ACTIVE.contains(i.getStatus())||!i.getScheduledAt().isAfter(LocalDateTime.now())) throw new IllegalStateException("Only upcoming interviews may be rescheduled");
        long n=store.jdbc().queryForObject("SELECT COUNT(*) FROM hn_reschedule_request WHERE interview_id=? AND state='PENDING'",Long.class,interviewId);
        if(n>0) throw new IllegalStateException("A reschedule request is already pending");
        store.jdbc().update("INSERT INTO hn_reschedule_request(interview_id,application_id,reason,state,created_at) VALUES(?,?,?,'PENDING',?)",interviewId,appId,reason.strip(),LocalDateTime.now());
        store.audit(appId,"INTERVIEW",interviewId,actor,"RESCHEDULE_REQUESTED",null,"PENDING");
        notifications.recruiter(Type.INTERVIEW_RESCHEDULE_REQUEST, i.getApplication());
    }
    @Transactional(readOnly=true)
    public List<Map<String,Object>> requests(Long appId,String actor,boolean staff,boolean admin) {
        store.app(appId,actor,staff,admin);
        return store.jdbc().queryForList("SELECT id,interview_id,reason,state,created_at FROM hn_reschedule_request WHERE application_id=? ORDER BY id DESC LIMIT 100",appId);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void decline(Long appId,Long requestId,String actor,boolean admin) {
        apps.findForUpdate(appId).orElseThrow(); store.app(appId,actor,true,admin);
        if(store.jdbc().update("UPDATE hn_reschedule_request SET state='DECLINED' WHERE id=? AND application_id=? AND state='PENDING'",requestId,appId)==0) throw new IllegalStateException("Request no longer pending");
        store.audit(appId,"RESCHEDULE_REQUEST",requestId,actor,"DECLINED","PENDING","DECLINED");
    }
}
