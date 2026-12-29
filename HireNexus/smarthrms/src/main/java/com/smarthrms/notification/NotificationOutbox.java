package com.smarthrms.notification;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notification_outbox", indexes = {
    @Index(name = "idx_notification_outbox_due", columnList = "published_at,next_attempt_at,id")
})
public class NotificationOutbox {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private NotificationEvent.Type eventType;

    // Contains recipient details until the broker acknowledges the event.
    @Column(columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 120)
    private String lastError;

    protected NotificationOutbox() {}

    public NotificationOutbox(NotificationEvent event, String payload, Instant now) {
        this.eventId = event.eventId().toString();
        this.eventType = event.eventType();
        this.payload = payload;
        this.createdAt = now;
        this.nextAttemptAt = now;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public NotificationEvent.Type getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }

    public boolean isDue(Instant now) {
        return publishedAt == null && !nextAttemptAt.isAfter(now);
    }

    public void markPublished(Instant now) {
        attempts++;
        publishedAt = now;
        lastError = null;
        payload = null; // minimize retention of recipient information in the outbox
    }

    public void markFailed(Instant now, String safeError) {
        attempts++;
        lastError = safeError;
        long seconds = Math.min(300L, 5L * (1L << Math.min(attempts - 1, 6)));
        nextAttemptAt = now.plusSeconds(seconds);
    }
}
