package com.hirenexus.notification.controller;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirenexus.notification.event.NotificationEvent;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.concurrent.TimeUnit;
@RestController
@Profile("local")
@RequestMapping("/api/notifications")
public class TestController {
    private final KafkaTemplate<String,String> kafka; private final ObjectMapper mapper; private final String topic;
    public TestController(KafkaTemplate<String,String> kafka,ObjectMapper mapper,@Value("${app.kafka.topic}") String topic) {
        this.kafka=kafka; this.mapper=mapper; this.topic=topic;
    }
    @PostMapping("/test")
    public ResponseEntity<Map<String,String>> publish(@Valid @RequestBody NotificationEvent event) throws Exception {
        kafka.send(topic,event.eventId().toString(),mapper.writeValueAsString(event)).get(10,TimeUnit.SECONDS);
        return ResponseEntity.accepted().body(Map.of("eventId",event.eventId().toString(),"status","QUEUED"));
    }
}
