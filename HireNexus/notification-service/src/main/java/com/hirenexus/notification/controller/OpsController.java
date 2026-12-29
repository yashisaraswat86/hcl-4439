package com.hirenexus.notification.controller;
import com.hirenexus.notification.service.NotificationOps;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/internal/ops")
public class OpsController{
    private final NotificationOps ops;private final String token;
    public OpsController(NotificationOps ops,@Value("${NOTIFICATION_INTERNAL_TOKEN:}") String token){this.ops=ops;this.token=token;}
    private void check(String provided){if(token.length()<32||!MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),provided.getBytes(StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Internal access denied");}
    @GetMapping public Map<String,Object> summary(@RequestHeader(value="X-HireNexus-Internal",defaultValue="") String t){check(t);return ops.summary();}
    @PostMapping("/replay/{id}") public void replay(@RequestHeader(value="X-HireNexus-Internal",defaultValue="") String t,@PathVariable UUID id){check(t);try{ops.replay(id);}catch(IllegalStateException ex){throw new ResponseStatusException(HttpStatus.CONFLICT,ex.getMessage());}}
}

