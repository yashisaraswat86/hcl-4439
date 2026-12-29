package com.hirenexus.notification.service;

import com.hirenexus.notification.event.NotificationEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private final JdbcTemplate jdbc;
    private final JavaMailSender mail;
    private final EmailTemplate template;
    private final String from;
    private final MailDeliveryPolicy policy;

    public NotificationService(JdbcTemplate jdbc, JavaMailSender mail, EmailTemplate template,
                               @Value("${app.mail.from}") String from, MailDeliveryPolicy policy) {
        this.jdbc = jdbc;
        this.mail = mail;
        this.template = template;
        this.from = from;
        this.policy = policy;
    }

    // Single local instance; protects against concurrent duplicates within this process.
    public synchronized void deliver(NotificationEvent event) {
        policy.requireAllowed(event.recipientEmail());
        String id = event.eventId().toString();
        Integer count = jdbc.queryForObject(
                "select count(*) from notification_delivery where event_id=?", Integer.class, id);
        if (count != null && count > 0) return;

        var content = template.render(event);
        MimeMessage message = mail.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(event.recipientEmail());
            helper.setSubject(content.subject());
            helper.setText(content.body(), content.htmlBody());
        } catch (MessagingException ex) {
            throw new MailPreparationException("Could not prepare notification email", ex);
        }
        mail.send(message);
        jdbc.update("insert into notification_delivery(event_id,event_type,sent_at) values(?,?,CURRENT_TIMESTAMP)",
                id, event.eventType().name());
    }
}
