package com.smarthrms.recruitment;

import com.smarthrms.repository.*;
import com.smarthrms.entity.Interview;
import com.smarthrms.enums.Role;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.persistence.EntityNotFoundException;

@RestController
@RequestMapping("/api/recruitment")
public class RecruitmentController {
    private final RecruitmentStore store;private final BookingService bookings;private final UserRepository users;private final InterviewRepository interviews;
    public RecruitmentController(RecruitmentStore store, BookingService bookings,UserRepository users,InterviewRepository interviews) {this.store=store;this.bookings=bookings;this.users=users;this.interviews=interviews;}
    private static boolean role(Authentication a,String r){return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals("ROLE_"+r));}
    private static boolean staff(Authentication a){return role(a,"ADMIN")||role(a,"RECRUITER");}
    private Long me(Authentication a){return users.findByEmail(a.getName()).orElseThrow(()->new EntityNotFoundException("User not found")).getId();}
    @GetMapping("/preferences") @PreAuthorize("hasAnyRole('INTERVIEWER','CANDIDATE')")
    public Map<String,Object> preferences(Authentication a){Long id=me(a);var result=new HashMap<String,Object>();result.put("preferences",store.preference(id).orElse(null));result.put("leave",store.leaves(id));return result;}
    @PutMapping("/preferences") @PreAuthorize("hasAnyRole('INTERVIEWER','CANDIDATE')")
    public void savePrefs(Authentication a,@RequestBody RecruitmentStore.Preferences p){store.savePreferences(me(a),p);}
    public record LeaveRequest(LocalDateTime start,LocalDateTime end){}
    @PostMapping("/leave") @PreAuthorize("hasAnyRole('INTERVIEWER','CANDIDATE')")
    public void leave(Authentication a,@RequestBody LeaveRequest r){store.addLeave(me(a),r.start(),r.end());}
    @DeleteMapping("/leave/{id}") @PreAuthorize("hasAnyRole('INTERVIEWER','CANDIDATE')")
    public void deleteLeave(Authentication a,@PathVariable Long id){store.removeLeave(me(a),id);}
    @GetMapping("/slots/{applicationId}") @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    public List<RecruitmentStore.Slot> slots(Authentication a,@PathVariable Long applicationId,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date,@RequestParam int durationMinutes,
            @RequestParam(required=false) Long interviewerId,@RequestParam(required=false) String skill) {
        return store.suggest(applicationId,a.getName(),role(a,"ADMIN"),date,durationMinutes,interviewerId,skill);
    }
    @PostMapping("/invites/{applicationId}") @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    public Map<String,Object> invite(Authentication a,@PathVariable Long applicationId,@RequestBody BookingService.InviteRequest r){return bookings.invite(applicationId,a.getName(),role(a,"ADMIN"),r);}
    @GetMapping("/invites/me") @PreAuthorize("hasRole('CANDIDATE')")
    public List<Map<String,Object>> invites(Authentication a){return bookings.list(a.getName());}
    @PostMapping("/invites/{inviteId}/claim") @PreAuthorize("hasRole('CANDIDATE')")
    public Map<String,Object> claim(Authentication a,@PathVariable Long inviteId,@RequestBody BookingService.Claim r){return bookings.claim(inviteId,r.slotId(),a.getName());}
    public record RescheduleRequest(String reason){}
    @PostMapping("/reschedule/{interviewId}") @PreAuthorize("hasRole('CANDIDATE')")
    public void request(Authentication a,@PathVariable Long interviewId,@RequestBody RescheduleRequest r){bookings.requestReschedule(interviewId,a.getName(),r.reason());}
    @GetMapping("/reschedule/application/{applicationId}") @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','CANDIDATE')")
    public List<Map<String,Object>> requests(Authentication a,@PathVariable Long applicationId){return bookings.requests(applicationId,a.getName(),staff(a),role(a,"ADMIN"));}
    @PostMapping("/reschedule/{applicationId}/{requestId}/decline") @PreAuthorize("hasAnyRole('ADMIN','RECRUITER')")
    public void decline(Authentication a,@PathVariable Long applicationId,@PathVariable Long requestId){bookings.decline(applicationId,requestId,a.getName(),role(a,"ADMIN"));}
    @GetMapping("/timeline/{applicationId}") @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','CANDIDATE')")
    public Map<String,Object> timeline(Authentication a,@PathVariable Long applicationId){return store.timeline(applicationId,a.getName(),staff(a),role(a,"ADMIN"));}
    private static String icsText(String s){return s==null?"":s.replace("\\","\\\\").replace("\r","").replace("\n","\\n").replace(";","\\;").replace(",","\\,");}
    private static String utc(LocalDateTime t){return t.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"));}
    @GetMapping(value="/calendar/{id}",produces="text/calendar") @Transactional(readOnly=true)
    @PreAuthorize("hasAnyRole('ADMIN','RECRUITER','CANDIDATE','INTERVIEWER')")
    public ResponseEntity<String> calendar(Authentication a,@PathVariable Long id){
        Interview i=interviews.findById(id).orElseThrow(()->new EntityNotFoundException("Interview not found"));
        if(role(a,"INTERVIEWER")) {
            if(i.getInterviewer()==null||!a.getName().equals(i.getInterviewer().getEmail())) throw new AccessDeniedException("Interview access denied");
        } else store.app(i.getApplication().getId(),a.getName(),staff(a),role(a,"ADMIN"));
        if(!RecruitmentStore.ACTIVE.contains(i.getStatus())) throw new IllegalStateException("Only active interviews can be exported");
        String value="BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//HireNexus//Interview//EN\r\nBEGIN:VEVENT\r\nUID:hirenexus-interview-"+i.getId()+"@hirenexus.local\r\nSEQUENCE:"+i.getScheduleRevision()+"\r\nDTSTAMP:"+utc(LocalDateTime.now())+"\r\nDTSTART:"+utc(i.getScheduledAt())+"\r\nDTEND:"+utc(i.getScheduledAt().plusMinutes(i.getDurationMinutes()))+"\r\nSUMMARY:"+icsText("HireNexus interview: "+i.getApplication().getJob().getTitle())+"\r\nDESCRIPTION:"+icsText(i.getMeetingLink())+"\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=interview-"+id+".ics").body(value);
    }
}
