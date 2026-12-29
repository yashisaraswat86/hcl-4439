package com.hirenexus.notification.event;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirenexus.notification.service.NotificationService;
import jakarta.validation.Validator;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class NotificationConsumer {
    private final ObjectMapper mapper; private final Validator validator; private final NotificationService service; private final com.hirenexus.notification.service.ReminderValidity validity;
    public NotificationConsumer(ObjectMapper mapper, Validator validator, NotificationService service, com.hirenexus.notification.service.ReminderValidity validity) {
        this.mapper=mapper; this.validator=validator; this.service=service; this.validity=validity;
    }
    @KafkaListener(topics="${app.kafka.topic}")
    public void consume(String json) {
        NotificationEvent event;
        try { event=mapper.readValue(json,NotificationEvent.class); }
        catch(Exception ex) { throw new IllegalArgumentException("Invalid notification JSON"); }
        if(event==null || !validator.validate(event).isEmpty()) throw new IllegalArgumentException("Invalid notification fields");
        if(validity.shouldSend(event)) service.deliver(event);
    }
}
