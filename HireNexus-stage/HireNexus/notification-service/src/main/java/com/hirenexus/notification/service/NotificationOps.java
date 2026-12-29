package com.hirenexus.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirenexus.notification.event.NotificationEvent;
import jakarta.validation.Validator;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationOps {
    private final JdbcTemplate jdbc; private final ObjectMapper mapper; private final Validator validator;
    private final KafkaTemplate<String,String> kafka; private final String topic; private final boolean replayEnabled;
    public NotificationOps(JdbcTemplate jdbc,ObjectMapper mapper,Validator validator,KafkaTemplate<String,String> kafka,
                           @Value("${app.kafka.topic}") String topic,@Value("${NOTIFICATION_REPLAY_ENABLED:false}") boolean replayEnabled){
        this.jdbc=jdbc;this.mapper=mapper;this.validator=validator;this.kafka=kafka;this.topic=topic;this.replayEnabled=replayEnabled;
    }
    @KafkaListener(topics="${app.kafka.topic}.DLT",groupId="${spring.kafka.consumer.group-id}-ops")
    public void deadLetter(String json) {
        NotificationEvent event;
        try {event=mapper.readValue(json,NotificationEvent.class);}
        catch(Exception ex){return;} // malformed events remain in Kafka DLT, not replayable
        if(event==null||!validator.validate(event).isEmpty())return;
        jdbc.update("INSERT INTO notification_failure(event_id,event_type,payload,state,failed_at) VALUES(?,?,?,'FAILED',CURRENT_TIMESTAMP) ON DUPLICATE KEY UPDATE payload=VALUES(payload),state='FAILED',failed_at=CURRENT_TIMESTAMP",event.eventId().toString(),event.eventType().name(),json);
    }
    public Map<String,Object> summary(){
        jdbc.update("UPDATE notification_failure f SET payload=NULL,state='SMTP_ACCEPTED' WHERE EXISTS(SELECT 1 FROM notification_delivery d WHERE d.event_id=f.event_id)");
        jdbc.update("UPDATE notification_failure f SET payload=NULL,state='SKIPPED' WHERE f.state<>'SMTP_ACCEPTED' AND EXISTS(SELECT 1 FROM notification_skipped s WHERE s.event_id=f.event_id)");
        return Map.of("smtpAccepted",jdbc.queryForObject("SELECT COUNT(*) FROM notification_delivery",Long.class),
                "skipped",jdbc.queryForObject("SELECT COUNT(*) FROM notification_skipped",Long.class),
                "failed",jdbc.queryForObject("SELECT COUNT(*) FROM notification_failure WHERE state='FAILED'",Long.class),
                "replayEnabled",replayEnabled,"events",jdbc.queryForList("SELECT event_id,event_type,state,failed_at,replayed_at FROM notification_failure ORDER BY failed_at DESC LIMIT 100"));
    }
    @Transactional
    public void replay(UUID id){
        if(!replayEnabled)throw new IllegalStateException("Replay not enabled");
        String key=id.toString();
        var rows=jdbc.queryForList("SELECT payload,state FROM notification_failure WHERE event_id=? FOR UPDATE",key);
        if(rows.isEmpty()||!"FAILED".equals(rows.get(0).get("state"))||rows.get(0).get("payload")==null)throw new IllegalStateException("Event not replayable");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM notification_delivery WHERE event_id=?",Long.class,key)>0||
                jdbc.queryForObject("SELECT COUNT(*) FROM notification_skipped WHERE event_id=?",Long.class,key)>0)throw new IllegalStateException("Event already processed");
        try{kafka.send(topic,key,(String)rows.get(0).get("payload")).get(10,TimeUnit.SECONDS);}
        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("Replay interrupted");}
        catch(Exception ex){throw new IllegalStateException("Broker did not acknowledge replay");}
        jdbc.update("UPDATE notification_failure SET state='REQUEUED',replayed_at=CURRENT_TIMESTAMP WHERE event_id=?",key);
    }
}

