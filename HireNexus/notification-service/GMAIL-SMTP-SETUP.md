# HireNexus Gmail SMTP — local demonstration
This patch is for the notification-service that already has branded HTML email.
It changes five source/config/test files, not the main HRMS, React, Docker,
database, credentials or your existing .env. Back up the directory before merging.

## 1. Install the patch
Stop the NotificationApplication Java process in IntelliJ (only this service).
Extract this archive into the existing notification-service project root (where
pom.xml lives), merging src and replacing the matching files.

## 2. Configure an account you own
Use a dedicated test Gmail mailbox. Enable 2-Step Verification, if not already on,
and create an app password at https://myaccount.google.com/apppasswords.
App passwords are not available for all Google accounts. Do not use your regular
Google password, turn off two-step verification, or share the app password.
If app passwords are unavailable, stop and choose another test mail provider.

## 3. Edit notification-service/.env
Keep the existing MySQL/Kafka/portal settings. Replace existing entries for each
of the keys below; don't add conflicting duplicates. Use your own Gmail account
in place of the example, and the 16-character app password without display spaces.

    SMTP_HOST=smtp.gmail.com
    SMTP_PORT=587
    SMTP_USERNAME=your-test-account@gmail.com
    SMTP_PASSWORD=
    SMTP_FROM=your-test-account@gmail.com
    SMTP_AUTH=true
    SMTP_STARTTLS=true
    SMTP_TEST_RECIPIENT=your-test-account@gmail.com
    NOTIFICATION_TOPIC=hirenexus.notifications.smtp-test.v1
    NOTIFICATION_CONSUMER_GROUP=hirenexus-notifications-smtp-test-v1

Ensure your IntelliJ run configuration does not override these values with old
environment variables. Working directory must be the notification-service folder.
Keep .env private, excluded from Git and from any archive you share.

## 4. Run
Keep Docker Desktop/Kafka running: from notification-service:
docker compose ps
Start NotificationApplication as before, with local profile. The setup requires
your existing notification database configuration and working MySQL connection.
The service creates its isolated topic and dead-letter topic automatically.
The previous main backend remains on the original topic during the Gmail smoke
test. This deliberately prevents queued old recruitment messages from being sent.

## 5. Send one synthetic email
Run these commands in a separate Windows PowerShell terminal:
$recipient = Read-Host "Enter your approved test Gmail address"
$body = @{
eventId = [guid]::NewGuid().ToString()
eventType = "APPLICATION_SUBMITTED"
recipientEmail = $recipient
recipientName = "Demo Candidate"
jobTitle = "Java Full Stack"
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri "http://localhost:9091/api/notifications/test" -ContentType "application/json" -Body $body

A response status QUEUED means Kafka accepted the event, not that Gmail delivered
it. Check your test Gmail inbox and spam folder. Check notification-service logs
for SMTP failures. The Mailpit mailbox is not used in Gmail mode.
Never put real applicant data in this smoke test.

## 6. Return to Mailpit when needed
Stop just NotificationApplication. Replace the SMTP and topic settings in .env
with:

    SMTP_HOST=localhost
    SMTP_PORT=1025
    SMTP_USERNAME=
    SMTP_PASSWORD=
    SMTP_FROM=notifications@hirenexus.test
    SMTP_AUTH=false
    SMTP_STARTTLS=false
    SMTP_TEST_RECIPIENT=
    NOTIFICATION_TOPIC=hirenexus.notifications.v1
    NOTIFICATION_CONSUMER_GROUP=hirenexus-notifications-v1

Restart the notification service. The normal topic and consumer offsets are
preserved. Do not delete Kafka volumes or the notification database.

## Limits
Only loopback Mailpit (port 1025) and isolated Gmail SMTP (port 587 with required
STARTTLS/authentication) are permitted by this patch. The external transport is
intended for a local demo, not production delivery.
For Gmail, a single approved address is required. Other recipients are rejected
before any SMTP operation; the existing Kafka error handler sends these invalid
events to the dead-letter topic, not to recipients. This does not redirect or
rewrite the email. Real workflow delivery should be configured only after the
smoke test, using synthetic data and a separately approved integration plan.
There is no guarantee of exactly-once delivery or Gmail inbox placement.

The Java delivery-policy logic has been tested locally in isolation; a full
Maven/Spring Boot run and real Gmail delivery require your own environment and
credentials. Existing tests are updated and additional unit tests are included.

## Isolation reminder
Use a separate notification MySQL schema for Gmail smoke tests. Delivery, skipped and failure records are stored by event ID, not Kafka topic. Do not enable replay against a shared schema. Never commit literal app passwords.
