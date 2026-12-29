package com.smarthrms.recruitment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class InternalNotificationController {
    private final RecruitmentStore store;
    private final String token;
    public InternalNotificationController(RecruitmentStore store,@Value("${NOTIFICATION_INTERNAL_TOKEN:}") String token) {
        this.store=store; this.token=token;
    }
    @GetMapping("/api/internal/notification-validity")
    public Map<String,Boolean> validity(@RequestHeader(value="X-HireNexus-Internal",defaultValue="") String provided,
            @RequestParam Long interviewId,@RequestParam Long revision) {
        if(token.length()<32||!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),provided.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Internal access denied");
        Long n=store.jdbc().queryForObject("SELECT COUNT(*) FROM interviews WHERE id=? AND COALESCE(schedule_revision,0)=? AND status IN ('SCHEDULED','RESCHEDULED') AND scheduled_at>?",Long.class,interviewId,revision,LocalDateTime.now());
        return Map.of("valid",n!=null&&n>0);
    }
}
