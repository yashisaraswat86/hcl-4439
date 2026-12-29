package com.hirenexus.notification.service;

import com.hirenexus.notification.event.NotificationEvent;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class NotificationServiceTest {
    private final MailDeliveryPolicy mailpit = new MailDeliveryPolicy(
            "localhost", 1025, "hirenexus.notifications.v1", "hirenexus-notifications-v1",
            "", "notifications@hirenexus.test", false, false, "");
    private final EmailTemplate template = new EmailTemplate("http://localhost:5174", "IST");
    private final NotificationEvent event = event(NotificationEvent.Type.INTERVIEW_SCHEDULED,
            "Demo", "Java Developer", "2026-12-17T17:34", "https://meet.google.com/example");

    private NotificationEvent event(NotificationEvent.Type type, String name, String job, String time, String link) {
        return new NotificationEvent(UUID.randomUUID(), type, "demo@example.test", name, job, time, link);
    }

    @Test void templateIncludesMeetingAndFormattedTime() {
        var rendered = template.render(event);
        assertTrue(rendered.body().contains(event.meetingLink()));
        assertTrue(rendered.htmlBody().contains("Join interview"));
        assertTrue(rendered.htmlBody().contains("17 December 2026, 5:34 PM (IST)"));
    }

    @Test void untrustedTextIsEscapedAndUnsafeLinkOmitted() {
        var rendered = template.render(event(NotificationEvent.Type.INTERVIEW_SCHEDULED,
                "<script>alert(1)</script>", "R&D <Java>", "2026-12-17T17:34", "javascript:alert(1)"));
        assertFalse(rendered.htmlBody().contains("<script>"));
        assertTrue(rendered.htmlBody().contains("&lt;script&gt;"));
        assertTrue(rendered.htmlBody().contains("R&amp;D &lt;Java&gt;"));
        assertFalse(rendered.htmlBody().contains("javascript:"));
        assertFalse(rendered.body().contains("javascript:"));
    }

    @Test void cancelledInterviewDoesNotIncludeMeetingLink() {
        var rendered = template.render(event(NotificationEvent.Type.INTERVIEW_CANCELLED,
                "Demo", "Java Developer", event.scheduledAt(), event.meetingLink()));
        assertFalse(rendered.htmlBody().contains(event.meetingLink()));
        assertFalse(rendered.body().contains(event.meetingLink()));
    }

    @Test void rendersEveryExistingEvent() {
        for (var type : NotificationEvent.Type.values()) {
            var rendered = template.render(event(type, "Demo", "Java Developer", null, null));
            assertTrue(rendered.subject().startsWith("HireNexus | "));
            assertTrue(rendered.body().contains("Java Developer"));
            assertTrue(rendered.htmlBody().contains("Java Developer"));
        }
    }

    @Test void duplicateIsSkipped() {
        var jdbc = mock(JdbcTemplate.class);
        var mail = mock(JavaMailSender.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(event.eventId().toString()))).thenReturn(1);
        new NotificationService(jdbc, mail, template, "test@example.test", mailpit).deliver(event);
        verifyNoInteractions(mail);
    }

    @Test void sendsNewEventWithPlainTextAndHtml() throws Exception {
        var jdbc = mock(JdbcTemplate.class);
        var mail = mock(JavaMailSender.class);
        var mime = new MimeMessage(Session.getInstance(new Properties()));
        when(mail.createMimeMessage()).thenReturn(mime);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(event.eventId().toString()))).thenReturn(0);
        new NotificationService(jdbc, mail, template, "test@example.test", mailpit).deliver(event);
        mime.saveChanges();
        assertEquals("HireNexus | Interview scheduled", mime.getSubject());
        assertTrue(hasPart(mime, "text/plain"));
        assertTrue(hasPart(mime, "text/html"));
        verify(mail).send(same(mime));
        verify(jdbc).update(anyString(), eq(event.eventId().toString()), eq(event.eventType().name()));
    }

    @Test void failedSmtpSendDoesNotRecordDelivery() {
        var jdbc = mock(JdbcTemplate.class);
        var mail = mock(JavaMailSender.class);
        var mime = new MimeMessage(Session.getInstance(new Properties()));
        when(mail.createMimeMessage()).thenReturn(mime);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(event.eventId().toString()))).thenReturn(0);
        doThrow(new MailSendException("simulated")).when(mail).send(same(mime));
        assertThrows(MailSendException.class, () ->
                new NotificationService(jdbc, mail, template, "test@example.test", mailpit).deliver(event));
        verify(jdbc, never()).update(anyString(), eq(event.eventId().toString()), eq(event.eventType().name()));
    }

    @Test void gmailDoesNotPrepareOrSendAnEmailToAnUnapprovedRecipient() {
        var jdbc = mock(JdbcTemplate.class);
        var mail = mock(JavaMailSender.class);
        var policy = new MailDeliveryPolicy("smtp.gmail.com", 587,
                "hirenexus.notifications.smtp-test.v1", "hirenexus-notifications-smtp-test-v1",
                "demo@gmail.com", "demo@gmail.com", true, true, "demo@gmail.com");
        var service = new NotificationService(jdbc, mail, template, "demo@gmail.com", policy);
        assertThrows(IllegalArgumentException.class, () -> service.deliver(event));
        verifyNoInteractions(mail, jdbc);
    }

    private static boolean hasPart(Part part, String mimeType) throws Exception {
        if (part.isMimeType(mimeType)) return true;
        if (part.isMimeType("multipart/*") && part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++)
                if (hasPart(multipart.getBodyPart(i), mimeType)) return true;
        }
        return false;
    }
}
