package com.smarthrms.notification;

import com.smarthrms.entity.Application;
import com.smarthrms.entity.Candidate;
import com.smarthrms.entity.Interview;
import com.smarthrms.entity.Job;
import com.smarthrms.entity.User;
import com.smarthrms.notification.NotificationEvent.Type;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationOutboxTest {
    private final NotificationOutboxRepository repo = mock(NotificationOutboxRepository.class);
    private final JsonMapper mapper = JsonMapper.builder().build();

    private static User user(String email) {
        User user = new User();
        user.setName("Synthetic user");
        user.setEmail(email);
        return user;
    }

    private static Application application() {
        var candidate = new Candidate();
        candidate.setUser(user("candidate@example.test"));
        var job = new Job();
        job.setTitle("SDET");
        job.setRecruiter(user("recruiter@example.test"));
        var application = new Application();
        application.setJob(job);
        application.setCandidate(candidate);
        return application;
    }

    @Test void applicationEventUsesConsumerContractAndRealRecordRecipient() {
        new NotificationEvents(repo, true).candidate(Type.APPLICATION_SUBMITTED, application());
        var capture = ArgumentCaptor.forClass(NotificationOutbox.class);
        verify(repo).save(capture.capture());
        var row = capture.getValue();
        var event = mapper.readValue(row.getPayload(), NotificationEvent.class);
        assertEquals(row.getEventId(), event.eventId().toString());
        assertEquals(Type.APPLICATION_SUBMITTED, event.eventType());
        assertEquals("candidate@example.test", event.recipientEmail());
        assertEquals("SDET", event.jobTitle());
        assertNull(row.getPublishedAt());
    }

    @Test void interviewSendsSeparateDeliveriesToCandidateAndInterviewer() {
        var interview = new Interview();
        interview.setApplication(application());
        interview.setInterviewer(user("interviewer@example.test"));
        interview.setScheduledAt(LocalDateTime.of(2030, 1, 5, 10, 0));
        interview.setMeetingLink("https://meet.google.com/example");
        new NotificationEvents(repo, true).interview(Type.INTERVIEW_SCHEDULED, interview);
        var capture = ArgumentCaptor.forClass(NotificationOutbox.class);
        verify(repo, times(2)).save(capture.capture());
        var first = mapper.readValue(capture.getAllValues().get(0).getPayload(), NotificationEvent.class);
        var second = mapper.readValue(capture.getAllValues().get(1).getPayload(), NotificationEvent.class);
        assertNotEquals(first.eventId(), second.eventId());
        assertEquals("candidate@example.test", first.recipientEmail());
        assertEquals("interviewer@example.test", second.recipientEmail());
        assertEquals(interview.getScheduledAt().toString(), second.scheduledAt());
        assertEquals(interview.getMeetingLink(), second.meetingLink());
    }

    @Test void offerResponseGoesToRecruiter() {
        new NotificationEvents(repo, true).recruiter(Type.OFFER_ACCEPTED, application());
        var capture = ArgumentCaptor.forClass(NotificationOutbox.class);
        verify(repo).save(capture.capture());
        assertEquals("recruiter@example.test",
                mapper.readValue(capture.getValue().getPayload(), NotificationEvent.class).recipientEmail());
    }

    @Test void disabledIntegrationDoesNotQueue() {
        new NotificationEvents(repo, false).candidate(Type.APPLICATION_SUBMITTED, application());
        verifyNoInteractions(repo);
    }

    @Test void failureKeepsPayloadAndStableIdAndSchedulesRetry() {
        var row = row();
        String id = row.getEventId();
        String payload = row.getPayload();
        when(repo.findForPublish(1L)).thenReturn(Optional.of(row));
        var publisher = new OutboxPublisher(repo, (key, json) -> { throw new IllegalStateException(); });
        assertFalse(publisher.publishOne(1L));
        assertEquals(id, row.getEventId());
        assertEquals(payload, row.getPayload());
        assertNull(row.getPublishedAt());
        assertEquals(1, row.getAttempts());
        assertTrue(row.getNextAttemptAt().isAfter(row.getCreatedAt()));
    }

    @Test void acknowledgedEventIsNotPublishedAgain() {
        var row = row();
        when(repo.findForPublish(1L)).thenReturn(Optional.of(row));
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> key = new AtomicReference<>();
        var publisher = new OutboxPublisher(repo, (eventId, json) -> {
            calls.incrementAndGet();
            key.set(eventId);
        });
        assertTrue(publisher.publishOne(1L));
        assertTrue(publisher.publishOne(1L));
        assertEquals(1, calls.get());
        assertEquals(row.getEventId(), key.get());
        assertNotNull(row.getPublishedAt());
        assertNull(row.getPayload());
    }

    private NotificationOutbox row() {
        var event = new NotificationEvent(UUID.randomUUID(), Type.APPLICATION_SUBMITTED,
                "candidate@example.test", "Synthetic user", "SDET", null, null);
        return new NotificationOutbox(event, mapper.writeValueAsString(event), Instant.now().minusSeconds(1));
    }
}
