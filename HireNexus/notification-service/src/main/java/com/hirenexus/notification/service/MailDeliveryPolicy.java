package com.hirenexus.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Keep external Gmail delivery isolated from the normal recruitment stream.
 * A test recipient must be explicitly configured; never rewrite recipients.
 */
@Component
public class MailDeliveryPolicy {
    private static final String TEST_TOPIC = "hirenexus.notifications.smtp-test.v1";
    private static final String TEST_GROUP = "hirenexus-notifications-smtp-test-v1";
    private static final Pattern SINGLE_ADDRESS =
            Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");
    private final boolean mailpit;
    private final String approvedRecipient;

    public MailDeliveryPolicy(@Value("${spring.mail.host}") String host,
                              @Value("${spring.mail.port}") int port,
                              @Value("${app.kafka.topic}") String topic,
                              @Value("${spring.kafka.consumer.group-id}") String group,
                              @Value("${spring.mail.username:}") String username,
                              @Value("${app.mail.from}") String from,
                              @Value("${spring.mail.properties.mail.smtp.auth:false}") boolean auth,
                              @Value("${spring.mail.properties.mail.smtp.starttls.required:false}") boolean tls,
                              @Value("${SMTP_TEST_RECIPIENT:}") String recipient) {
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        this.mailpit = port == 1025 && (normalizedHost.equals("mailpit") || normalizedHost.equals("localhost")
                || normalizedHost.equals("127.0.0.1") || normalizedHost.equals("::1"));
        if (mailpit) {
            this.approvedRecipient = "";
            return;
        }
        if (!"smtp.gmail.com".equals(normalizedHost) || port != 587 || !auth || !tls) {
            throw new IllegalStateException("External SMTP requires Gmail on port 587 with authentication and required STARTTLS");
        }
        if (!TEST_TOPIC.equals(topic) || !TEST_GROUP.equals(group)) {
            throw new IllegalStateException("Gmail requires the isolated SMTP test Kafka topic and consumer group");
        }
        if (!validAddress(username) || !username.equalsIgnoreCase(from)) {
            throw new IllegalStateException("Gmail SMTP_FROM must match SMTP_USERNAME");
        }
        if (!validAddress(recipient)) {
            throw new IllegalStateException("Gmail requires exactly one approved SMTP_TEST_RECIPIENT");
        }
        this.approvedRecipient = recipient;
    }

    private static boolean validAddress(String email) {
        return email != null && email.length() <= 254 && SINGLE_ADDRESS.matcher(email).matches();
    }

    public void requireAllowed(String recipient) {
        if (!mailpit && (!validAddress(recipient) || !approvedRecipient.equalsIgnoreCase(recipient))) {
            throw new IllegalArgumentException("Recipient is not approved for Gmail SMTP testing");
        }
    }
}
