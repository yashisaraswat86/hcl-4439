package com.smarthrms.notification;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class OutboxRelay {
    private final NotificationOutboxRepository outbox;
    private final OutboxPublisher publisher;

    public OutboxRelay(NotificationOutboxRepository outbox, OutboxPublisher publisher) {
        this.outbox = outbox;
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${app.notifications.poll-ms:3000}",
               initialDelayString = "${app.notifications.poll-ms:3000}")
    public void relay() {
        for (Long id : outbox.dueIds(Instant.now(), PageRequest.of(0, 20))) {
            if (!publisher.publishOne(id)) break; // avoid hammering an unavailable broker
        }
    }
}
