# HireNexus branded email upgrade

This patch is based on notification-service(2).zip. It replaces only the two email-related
Java classes and their unit test. It does not change your Kafka event contract, database,
consumer configuration, Docker Compose, MySQL credentials, or SMTP settings.

## Installation

1. Stop NotificationApplication in IntelliJ (do not stop Docker Desktop, Kafka, Mailpit,
   HireNexus backend or unrelated deployed applications).
2. Back up the three files listed in the ZIP. Extract the ZIP directly into the existing
   notification-service directory, merging src and replacing those three Java files.
   Do not create a second nested notification-service directory.
3. Optional: add these lines to the notification-service private .env (not the main backend):
   NOTIFICATION_PORTAL_URL=http://localhost:5174
   NOTIFICATION_TIME_ZONE_LABEL=IST

   Set the portal URL to the actual frontend address; leave blank to omit the button.
   IST is a display label ONLY. Set it only if the entire app schedules in Indian local
   time. No time zone conversion is performed because events carry LocalDateTime strings.
   Leave the label blank for uncertain time zones. HTTPS links are accepted; HTTP portal
   links are allowed only for localhost or 127.0.0.1. HTTPS meeting links are accepted.
4. Reload Maven if needed. In notification-service PowerShell:
   .\mvnw.cmd clean test "-Dtest=NotificationServiceTest"
5. Restart NotificationApplication. Existing Mailpit messages will remain unchanged.
   New messages will have both HTML and plain-text MIME alternatives.
6. Optional: to inspect a sample without generating an event, open
   interview-preview.html in a browser. It contains synthetic data only.
   To verify actual delivery, perform a fresh recruitment action or call the existing
   local test endpoint with a fresh synthetic event ID; then open Mailpit at
   http://localhost:8025 and inspect the HTML and text views.

The test suite includes seven tests for new and duplicate deliveries, multipart MIME,
safe HTML, cancellation link omission, SMTP failure, and coverage of the event enum.
The standalone rendering probe passed 19 checks using Java 21 and the existing event
record. The full Maven/service MIME tests were not run in the preparation workspace:
the required Spring Boot 3.5.8 mail dependencies were unavailable. Please compile and
verify on your machine. No real email delivery is enabled.

The remaining offer-decline E2E test and Kafka outage recovery test are deferred.
The existing send-then-record approach still has an at-least-once duplicate risk if
SMTP succeeds but the process fails before the delivery row is recorded.
