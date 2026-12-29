package com.smarthrms.recruitment;

import com.smarthrms.entity.Application;
import com.smarthrms.entity.Interview;
import com.smarthrms.repository.ApplicationRepository;
import com.smarthrms.repository.InterviewRepository;
import com.smarthrms.repository.UserRepository;
import com.smarthrms.enums.*;
import com.smarthrms.dto.InterviewWindow;
import com.smarthrms.service.InterviewSchedulingRules;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import jakarta.persistence.EntityNotFoundException;

@Service
@DependsOn("recruitmentSchemaReady")
public class RecruitmentStore {
    public static final Set<InterviewStatus> ACTIVE = EnumSet.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED);
    private final JdbcTemplate jdbc;
    private final ApplicationRepository applications;
    private final InterviewRepository interviews;
    private final UserRepository users;

    public RecruitmentStore(JdbcTemplate jdbc, ApplicationRepository applications,
                            InterviewRepository interviews, UserRepository users) {
        this.jdbc=jdbc; this.applications=applications; this.interviews=interviews; this.users=users;
    }
    public JdbcTemplate jdbc() { return jdbc; }
    public Application app(Long id, String email, boolean staff, boolean admin) {
        Application a=applications.findById(id).orElseThrow(()->new EntityNotFoundException("Application not found"));
        boolean owner=staff ? a.getJob().getRecruiter()!=null && email.equals(a.getJob().getRecruiter().getEmail())
                : email.equals(a.getCandidate().getUser().getEmail());
        if(!admin && !owner) throw new AccessDeniedException("Application access denied");
        return a;
    }
    public void requireOpen(Application a) {
        if(!EnumSet.of(ApplicationStatus.SHORTLISTED,ApplicationStatus.INTERVIEW).contains(a.getStatus()))
            throw new IllegalStateException("Only shortlisted or interviewing applications can receive booking invitations");
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void audit(Long app, String entity, Long id, String actor, String action, String from, String to) {
        jdbc.update("INSERT INTO hn_audit(application_id,entity_type,entity_id,actor,action_name,from_state,to_state,created_at) VALUES(?,?,?,?,?,?,?,?)",
                app,entity,id,actor,action,from,to,LocalDateTime.now());
    }
    public void requireNoActiveInterviews(Long appId) {
        Long n=jdbc.queryForObject("SELECT COUNT(*) FROM interviews WHERE application_id=? AND status IN ('SCHEDULED','RESCHEDULED')",Long.class,appId);
        if(n!=null && n>0) throw new IllegalStateException("Complete or cancel active interviews before closing this application");
    }
    public record Preferences(String days,String startTime,String endTime,String breakStart,String breakEnd,int bufferMinutes,String skills) {}
    public record Leave(long id,LocalDateTime start,LocalDateTime end) {}
    public record Slot(Long interviewerId,String interviewerName,LocalDateTime start,LocalDateTime end,int bookedMinutes) {}
    private static final Preferences DEFAULT = new Preferences("1,2,3,4,5","09:00","18:00","","",0,"");
    public Optional<Preferences> preference(Long id) {
        return jdbc.query("SELECT days,start_time,end_time,break_start,break_end,buffer_minutes,skills FROM hn_availability WHERE user_id=?",
                (r,i)->new Preferences(r.getString(1),r.getString(2),r.getString(3),r.getString(4)==null?"":r.getString(4),r.getString(5)==null?"":r.getString(5),r.getInt(6),r.getString(7)),id).stream().findFirst();
    }
    public List<Leave> leaves(Long id) {
        return jdbc.query("SELECT id,starts_at,ends_at FROM hn_leave WHERE user_id=? ORDER BY starts_at",
                (r,i)->new Leave(r.getLong(1),r.getTimestamp(2).toLocalDateTime(),r.getTimestamp(3).toLocalDateTime()),id);
    }
    private static void validate(Preferences p) {
        if(p==null || p.days()==null || !p.days().matches("[1-7](,[1-7])*") || p.days().length()>13 ||
                p.bufferMinutes()<0 || p.bufferMinutes()>120 || p.skills()==null || p.skills().length()>500)
            throw new IllegalArgumentException("Invalid availability preferences");
        try {
            LocalTime start=LocalTime.parse(p.startTime()), end=LocalTime.parse(p.endTime());
            if(!start.isBefore(end) || p.startTime().length()!=5 || p.endTime().length()!=5) throw new IllegalArgumentException("Working hours must be within one day");
            boolean bs=p.breakStart()!=null&&!p.breakStart().isBlank(), be=p.breakEnd()!=null&&!p.breakEnd().isBlank();
            if(bs!=be) throw new IllegalArgumentException("Both break times are required");
            if(bs) {
                LocalTime b=LocalTime.parse(p.breakStart()), e=LocalTime.parse(p.breakEnd());
                if(!b.isBefore(e)||b.isBefore(start)||e.isAfter(end)||p.breakStart().length()!=5||p.breakEnd().length()!=5) throw new IllegalArgumentException("Invalid break");
            }
        } catch(DateTimeException | NullPointerException ex) { throw new IllegalArgumentException("Invalid availability time"); }
    }

    private record Busy(LocalDateTime start,LocalDateTime end){}
    private List<Busy> futureBusy(Long user) {
        var now=LocalDateTime.now();
        return jdbc.query("""
            SELECT i.scheduled_at,i.duration_minutes FROM interviews i
            JOIN applications a ON a.id=i.application_id JOIN candidates c ON c.id=a.candidate_id
            WHERE (i.interviewer_id=? OR c.user_id=?) AND i.status IN ('SCHEDULED','RESCHEDULED')
            AND TIMESTAMPADD(MINUTE,COALESCE(i.duration_minutes,0),i.scheduled_at)>?
            ORDER BY i.scheduled_at
            """,(r,index)->{var start=r.getTimestamp(1).toLocalDateTime();int duration=r.getInt(2);return new Busy(start,start.plusMinutes(Math.max(1,duration)));},user,user,now);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void savePreferences(Long user,Preferences p) {
        validate(p); users.findForUpdate(user).orElseThrow(()->new EntityNotFoundException("User not found"));
        var busy=futureBusy(user);
        for(int i=0;i<busy.size();i++){
            var b=busy.get(i);
            if(!inHours(p,b.start(),b.end())||(i>0&&b.start().isBefore(busy.get(i-1).end().plusMinutes(p.bufferMinutes()))))
                throw new IllegalStateException("New preferences conflict with an existing interview; reschedule it first");
        }
        jdbc.update("INSERT INTO hn_availability(user_id,days,start_time,end_time,break_start,break_end,buffer_minutes,skills) VALUES(?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE days=VALUES(days),start_time=VALUES(start_time),end_time=VALUES(end_time),break_start=VALUES(break_start),break_end=VALUES(break_end),buffer_minutes=VALUES(buffer_minutes),skills=VALUES(skills)",
                user,p.days(),p.startTime(),p.endTime(),p.breakStart(),p.breakEnd(),p.bufferMinutes(),p.skills());
    }
    @Transactional
    public void addLeave(Long user,LocalDateTime start,LocalDateTime end) {
        if(start==null||end==null||!start.isBefore(end)||!end.isAfter(LocalDateTime.now())) throw new IllegalArgumentException("Invalid unavailable period");
        users.findForUpdate(user).orElseThrow(()->new EntityNotFoundException("User not found"));
        if(futureBusy(user).stream().anyMatch(b->InterviewSchedulingRules.overlaps(start,end,b.start(),b.end())))throw new IllegalStateException("Unavailable period overlaps an active interview; request rescheduling first");
        jdbc.update("INSERT INTO hn_leave(user_id,starts_at,ends_at) VALUES(?,?,?)",user,start,end);
    }
    @Transactional
    public void removeLeave(Long user,Long id) {
        users.findForUpdate(user).orElseThrow(()->new EntityNotFoundException("User not found"));
        if(jdbc.update("DELETE FROM hn_leave WHERE id=? AND user_id=?",id,user)==0) throw new EntityNotFoundException("Unavailable period not found");
    }
    private boolean inHours(Preferences p, LocalDateTime start,LocalDateTime end) {
        if(!start.toLocalDate().equals(end.toLocalDate()) || !Arrays.asList(p.days().split(",")).contains(""+start.getDayOfWeek().getValue())) return false;
        if(start.toLocalTime().isBefore(LocalTime.parse(p.startTime())) || end.toLocalTime().isAfter(LocalTime.parse(p.endTime()))) return false;
        return p.breakStart()==null||p.breakStart().isBlank()||!InterviewSchedulingRules.overlaps(start,end,start.toLocalDate().atTime(LocalTime.parse(p.breakStart())),start.toLocalDate().atTime(LocalTime.parse(p.breakEnd())));
    }
    private boolean noLeave(List<Leave> rows,LocalDateTime start,LocalDateTime end) {
        return rows.stream().noneMatch(l->InterviewSchedulingRules.overlaps(start,end,l.start(),l.end()));
    }
    private boolean matches(Preferences p,String skill) {
        return skill==null||skill.isBlank()||Arrays.stream(p.skills().split(",")).anyMatch(s->s.strip().equalsIgnoreCase(skill.strip()));
    }
    // Called after the existing booking participant locks are held. Existing data is not modified.
    public void checkPolicy(Application a,Long interviewer,Long excluding,LocalDateTime start,int duration) {
        LocalDateTime end=InterviewSchedulingRules.end(start,duration);
        Long candidateUser=a.getCandidate().getUser().getId(), candidate=a.getCandidate().getId();
        var ip=preference(interviewer); var cp=preference(candidateUser);
        if(ip.isPresent()&&!inHours(ip.get(),start,end)||cp.isPresent()&&!inHours(cp.get(),start,end)||
                !noLeave(leaves(interviewer),start,end)||!noLeave(leaves(candidateUser),start,end))
            throw new IllegalStateException("Interview falls outside configured availability or during leave");
        int ib=ip.map(Preferences::bufferMinutes).orElse(0), cb=cp.map(Preferences::bufferMinutes).orElse(0);
        if(ib>0||cb>0) {
            for(var w:interviews.findActiveWindowsBefore(interviewer,candidate,ACTIVE,end.plusMinutes(Math.max(ib,cb)))) {
                if(Objects.equals(excluding,w.id())) continue;
                int buffer=Math.max(Objects.equals(w.interviewerId(),interviewer)?ib:0,Objects.equals(w.candidateId(),candidate)?cb:0);
                if(buffer>0 && InterviewSchedulingRules.overlaps(start.minusMinutes(buffer),end.plusMinutes(buffer),w.start(),InterviewSchedulingRules.end(w.start(),w.durationMinutes())))
                    throw new IllegalStateException("Interview conflicts with a participant's configured break buffer");
            }
        }
    }
    @Transactional(readOnly=true,isolation=Isolation.READ_COMMITTED)
    public List<Slot> suggest(Long appId, String actor, boolean admin, LocalDate day,int duration,Long selected,String skill) {
        if(day==null||day.isBefore(LocalDate.now())||day.isAfter(LocalDate.now().plusDays(30))||duration<15||duration>240)
            throw new IllegalArgumentException("Choose a date in the next 30 days and duration of 15–240 minutes");
        Application a=app(appId,actor,true,admin); requireOpen(a);
        var people=users.findByRoleOrderByNameAsc(Role.INTERVIEWER);
        var candidate=a.getCandidate(); var cp=preference(candidate.getUser().getId()); var cl=leaves(candidate.getUser().getId());
        List<Slot> slots=new ArrayList<>(); LocalDateTime earliest=LocalDateTime.now().plusMinutes(5);
        for(var u:people) {
            if(selected!=null&&!selected.equals(u.getId())) continue;
            var p=preference(u.getId()).orElse(DEFAULT); if(!matches(p,skill)) continue;
            var leave=leaves(u.getId());
            int maxBuffer=Math.max(p.bufferMinutes(),cp.map(Preferences::bufferMinutes).orElse(0));
            var windows=interviews.findActiveWindowsBefore(u.getId(),candidate.getId(),ACTIVE,day.plusDays(1).atStartOfDay().plusMinutes(maxBuffer));
            int load=windows.stream().filter(w->Objects.equals(w.interviewerId(),u.getId())&&w.start().toLocalDate().equals(day)).mapToInt(w->w.durationMinutes()==null?0:w.durationMinutes()).sum();
            for(LocalDateTime start=day.atTime(LocalTime.parse(p.startTime())); start.toLocalDate().equals(day)&&start.toLocalTime().isBefore(LocalTime.parse(p.endTime())); start=start.plusMinutes(15)) {
                LocalDateTime end=start.plusMinutes(duration);
                if(start.isBefore(earliest)||!inHours(p,start,end)||cp.isPresent()&&!inHours(cp.get(),start,end)||!noLeave(leave,start,end)||!noLeave(cl,start,end)) continue;
                boolean free=true;
                for(var w:windows) {
                    int buffer=Math.max(Objects.equals(w.interviewerId(),u.getId())?p.bufferMinutes():0,Objects.equals(w.candidateId(),candidate.getId())?cp.map(Preferences::bufferMinutes).orElse(0):0);
                    if(w.durationMinutes()==null||w.durationMinutes()<=0||InterviewSchedulingRules.overlaps(start.minusMinutes(buffer),end.plusMinutes(buffer),w.start(),w.start().plusMinutes(w.durationMinutes()))) {free=false;break;}
                }
                if(free) slots.add(new Slot(u.getId(),u.getName(),start,end,load));
            }
        }
        return slots.stream().sorted(Comparator.comparing(Slot::start).thenComparingInt(Slot::bookedMinutes).thenComparing(Slot::interviewerId)).limit(24).toList();
    }
    @Transactional(readOnly=true)
    public Map<String,Object> timeline(Long appId,String email,boolean staff,boolean admin) {
        app(appId,email,staff,admin);
        String fields=staff?"entity_type,entity_id,actor,action_name,from_state,to_state,created_at":"entity_type,entity_id,action_name,from_state,to_state,created_at";
        return Map.of("events",jdbc.queryForList("SELECT "+fields+" FROM hn_audit WHERE application_id=? ORDER BY id DESC LIMIT 200",appId));
    }
}
