package com.smarthrms.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class KafkaNotificationTransport implements NotificationTransport {
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public KafkaNotificationTransport(KafkaTemplate<String, String> kafka,
                                      @Value("${app.notifications.topic}") String topic) {
        this.kafka = kafka;
        this.topic = topic;
    }

    @Override
    public void send(String eventId, String payload) throws Exception {
        kafka.send(topic, eventId, payload).get(20, TimeUnit.SECONDS);
    }
}
