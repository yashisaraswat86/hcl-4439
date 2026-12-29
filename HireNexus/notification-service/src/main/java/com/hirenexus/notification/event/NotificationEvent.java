package com.hirenexus.notification.event;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record NotificationEvent(
        @NotNull UUID eventId,
        @NotNull Type eventType,
        @NotBlank @Email @Size(max=254) String recipientEmail,
        @NotBlank @Size(max=200) String recipientName,
        @NotBlank @Size(max=200) String jobTitle,
        @Size(max=100) String scheduledAt,
        @Size(max=1000) String meetingLink,
        Long interviewId, Long scheduleRevision
) {
    public NotificationEvent(UUID eventId, Type eventType, String recipientEmail, String recipientName, String jobTitle, String scheduledAt, String meetingLink) {
        this(eventId,eventType,recipientEmail,recipientName,jobTitle,scheduledAt,meetingLink,null,null);
    }
    public enum Type { APPLICATION_SUBMITTED, APPLICATION_SHORTLISTED, APPLICATION_REJECTED,
        INTERVIEW_SCHEDULED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_REMINDER,
        OFFER_RELEASED, OFFER_ACCEPTED, OFFER_REJECTED, EMPLOYEE_ONBOARDED, INTERVIEW_INVITATION, INTERVIEW_RESCHEDULE_REQUEST, OFFER_EXPIRING, OFFER_EXPIRED }
}
