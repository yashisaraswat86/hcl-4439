package com.hirenexus.notification.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MailDeliveryPolicyTest {
    private MailDeliveryPolicy gmail(String topic, String group, String from,
                                     boolean auth, boolean tls, String recipient) {
        return new MailDeliveryPolicy("smtp.gmail.com", 587, topic, group,
                "demo@gmail.com", from, auth, tls, recipient);
    }

    @Test void mailpitAllowsLocalTestRecipients() {
        var policy = new MailDeliveryPolicy("localhost", 1025, "hirenexus.notifications.v1",
                "hirenexus-notifications-v1", "", "notifications@hirenexus.test", false, false, "");
        assertDoesNotThrow(() -> policy.requireAllowed("candidate@example.test"));
    }

    @Test void gmailOnlyAllowsApprovedAddress() {
        var policy = gmail("hirenexus.notifications.smtp-test.v1", "hirenexus-notifications-smtp-test-v1",
                "demo@gmail.com", true, true, "demo@gmail.com");
        assertDoesNotThrow(() -> policy.requireAllowed("demo@gmail.com"));
        assertThrows(IllegalArgumentException.class, () -> policy.requireAllowed("someone@gmail.com"));
        assertThrows(IllegalArgumentException.class, () -> policy.requireAllowed("demo@gmail.com,other@gmail.com"));
    }

    @Test void normalTopicOrGroupIsRejected() {
        assertThrows(IllegalStateException.class, () -> gmail("hirenexus.notifications.v1",
                "hirenexus-notifications-smtp-test-v1", "demo@gmail.com", true, true, "demo@gmail.com"));
        assertThrows(IllegalStateException.class, () -> gmail("hirenexus.notifications.smtp-test.v1",
                "hirenexus-notifications-v1", "demo@gmail.com", true, true, "demo@gmail.com"));
    }

    @Test void missingAllowlistOrMismatchedSenderIsRejected() {
        assertThrows(IllegalStateException.class, () -> gmail("hirenexus.notifications.smtp-test.v1",
                "hirenexus-notifications-smtp-test-v1", "demo@gmail.com", true, true, ""));
        assertThrows(IllegalStateException.class, () -> gmail("hirenexus.notifications.smtp-test.v1",
                "hirenexus-notifications-smtp-test-v1", "other@gmail.com", true, true, "demo@gmail.com"));
    }

    @Test void gmailWithoutAuthenticationOrTlsIsRejected() {
        assertThrows(IllegalStateException.class, () -> gmail("hirenexus.notifications.smtp-test.v1",
                "hirenexus-notifications-smtp-test-v1", "demo@gmail.com", false, true, "demo@gmail.com"));
        assertThrows(IllegalStateException.class, () -> gmail("hirenexus.notifications.smtp-test.v1",
                "hirenexus-notifications-smtp-test-v1", "demo@gmail.com", true, false, "demo@gmail.com"));
    }
}
