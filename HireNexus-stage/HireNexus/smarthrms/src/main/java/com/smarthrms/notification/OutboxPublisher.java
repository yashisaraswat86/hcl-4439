package com.smarthrms.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service
@ConditionalOnProperty(name = "app.notifications.enabled", havingValue = "true")
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private final NotificationOutboxRepository outbox;
    private final NotificationTransport transport;

    public OutboxPublisher(NotificationOutboxRepository outbox, NotificationTransport transport) {
        this.outbox = outbox;
        this.transport = transport;
    }

    // A separate transaction per row; row lock prevents concurrent publishers sending it
    // while the transaction is open. Broker ack and DB commit are not atomic.
    @Transactional
    public boolean publishOne(Long id) {
        var row = outbox.findForPublish(id).orElse(null);
        if (row == null || !row.isDue(Instant.now())) return true;
        try {
            transport.send(row.getEventId(), row.getPayload());
            row.markPublished(Instant.now());
            log.info("Notification broker acknowledged event {}", row.getEventId());
            return true;
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            String safeError = ex.getClass().getSimpleName();
            if (ex.getCause() != null) safeError = ex.getCause().getClass().getSimpleName();
            row.markFailed(Instant.now(), safeError.length() > 120 ? safeError.substring(0, 120) : safeError);
            log.warn("Notification publication failed for event {} ({}); will retry", row.getEventId(), safeError);
            return false;
        }
    }
}
