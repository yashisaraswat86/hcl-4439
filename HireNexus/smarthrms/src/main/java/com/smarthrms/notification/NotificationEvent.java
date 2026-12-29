package com.smarthrms.notification;

import java.util.UUID;

// Plain JSON contract shared with notification-service, not shared Java classes.
public record NotificationEvent(UUID eventId, Type eventType, String recipientEmail,
                                String recipientName, String jobTitle,
                                String scheduledAt, String meetingLink, Long interviewId, Long scheduleRevision) {
    public NotificationEvent(UUID eventId, Type eventType, String recipientEmail, String recipientName, String jobTitle, String scheduledAt, String meetingLink) {
        this(eventId,eventType,recipientEmail,recipientName,jobTitle,scheduledAt,meetingLink,null,null);
    }
    public enum Type {
        APPLICATION_SUBMITTED, APPLICATION_SHORTLISTED, APPLICATION_REJECTED,
        INTERVIEW_SCHEDULED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_REMINDER,
        INTERVIEW_INVITATION, INTERVIEW_RESCHEDULE_REQUEST, OFFER_EXPIRING, OFFER_EXPIRED,
        OFFER_RELEASED, OFFER_ACCEPTED, OFFER_REJECTED, EMPLOYEE_ONBOARDED
    }
}
