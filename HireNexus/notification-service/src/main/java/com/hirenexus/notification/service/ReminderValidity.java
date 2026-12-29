package com.hirenexus.notification.service;
import com.hirenexus.notification.event.NotificationEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ReminderValidity {
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final String base,token;
    public ReminderValidity(JdbcTemplate jdbc,ObjectMapper mapper,
                            @Value("${HIRENEXUS_BACKEND_URL:http://localhost:9090}") String base,
                            @Value("${NOTIFICATION_INTERNAL_TOKEN:}") String token) {
        this.jdbc=jdbc;this.mapper=mapper;this.base=base.replaceAll("/+$","");this.token=token;
    }
    public boolean shouldSend(NotificationEvent e) {
        if(e.eventType()!=NotificationEvent.Type.INTERVIEW_REMINDER) return true;
        if(e.interviewId()==null&&e.scheduleRevision()==null)return true; // legacy/test event
        if(e.interviewId()==null||e.scheduleRevision()==null)throw new IllegalArgumentException("Incomplete reminder metadata");
        if(token.length()<32)throw new IllegalStateException("Internal reminder validation not configured");
        try {
            var req=HttpRequest.newBuilder(URI.create(base+"/api/internal/notification-validity?interviewId="+e.interviewId()+"&revision="+e.scheduleRevision())).timeout(Duration.ofSeconds(6)).header("X-HireNexus-Internal",token).GET().build();
            var res=http.send(req,HttpResponse.BodyHandlers.ofString());
            if(res.statusCode()!=200)throw new IllegalStateException("Reminder validation unavailable");
            var valid=mapper.readTree(res.body()).get("valid");
            if(valid==null||!valid.isBoolean())throw new IllegalStateException("Invalid validation response");
            if(valid.asBoolean())return true;
            jdbc.update("INSERT IGNORE INTO notification_skipped(event_id,event_type,skipped_at) VALUES(?,?,CURRENT_TIMESTAMP)",e.eventId().toString(),e.eventType().name());
            return false;
        } catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("Validation interrupted");}
        catch(Exception ex){throw new IllegalStateException("Reminder validation unavailable");}
    }
}

