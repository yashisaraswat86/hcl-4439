package com.smarthrms.recruitment;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/admin/notification-ops")
@PreAuthorize("hasRole('ADMIN')")
public class NotificationOpsController {
    private final RecruitmentStore store;private final String base,token;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final JsonMapper mapper=JsonMapper.builder().build();
    public NotificationOpsController(RecruitmentStore store,@Value("${NOTIFICATION_SERVICE_URL:http://localhost:9091}") String base,
        @Value("${NOTIFICATION_INTERNAL_TOKEN:}") String token){this.store=store;this.base=base.replaceAll("/+$","");this.token=token;}
    private HttpResponse<String> call(String path,boolean post) throws Exception{
        if(token.length()<32)throw new IllegalStateException("Internal access not configured");
        var b=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(15)).header("X-HireNexus-Internal",token);
        return http.send((post?b.POST(HttpRequest.BodyPublishers.noBody()):b.GET()).build(),HttpResponse.BodyHandlers.ofString());
    }
    @GetMapping public Map<String,Object> summary(){
        var j=store.jdbc();var m=new LinkedHashMap<String,Object>();
        m.put("published",j.queryForObject("SELECT COUNT(*) FROM notification_outbox WHERE published_at IS NOT NULL",Long.class));
        m.put("pending",j.queryForObject("SELECT COUNT(*) FROM notification_outbox WHERE published_at IS NULL AND attempts=0",Long.class));
        m.put("retrying",j.queryForObject("SELECT COUNT(*) FROM notification_outbox WHERE published_at IS NULL AND attempts>0",Long.class));
        m.put("outbox",j.queryForList("SELECT event_id,event_type,created_at,published_at,attempts,next_attempt_at FROM notification_outbox ORDER BY id DESC LIMIT 100"));
        try{var r=call("/internal/ops",false);if(r.statusCode()!=200)throw new IllegalStateException();m.put("consumer",mapper.readTree(r.body()));m.put("consumerAvailable",true);}
        catch(Exception ex){if(ex instanceof InterruptedException)Thread.currentThread().interrupt();m.put("consumerAvailable",false);}
        return m;
    }
    @PostMapping("/replay/{id}") public void replay(@PathVariable UUID id){
        try{var r=call("/internal/ops/replay/"+id,true);if(r.statusCode()!=200&&r.statusCode()!=204)throw new ResponseStatusException(HttpStatus.CONFLICT,"Replay was not accepted; check consumer state and settings");}
        catch(ResponseStatusException ex){throw ex;}catch(Exception ex){if(ex instanceof InterruptedException)Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Notification service unavailable");}
    }
}
