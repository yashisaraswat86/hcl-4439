# HireNexus Notification Service
Standalone Java 21 / Spring Boot 3.5.8 Maven service. The existing HRMS may use a different Boot version: communication is JSON over Kafka, not shared Java classes.

## Quick start (Windows / IntelliJ)
1. Install JDK 21 and start Docker Desktop (Linux containers). Extract this folder next to smarthrms.
2. Open notification-service/pom.xml as a project in IntelliJ. Select JDK 21 and allow Maven dependencies to download.
3. In the project terminal run `docker compose up -d`. Check `docker compose ps` and `docker compose logs kafka` until the broker is ready.
4. Run `NotificationApplication.java` in IntelliJ with working directory notification-service. Default local profile listens on 127.0.0.1:9091. No SMTP account or MySQL needed. H2 creates ./data automatically.
5. In PowerShell run `powershell -ExecutionPolicy Bypass -File .\test-notification.ps1` (or import postman_collection.json). HTTP 202 QUEUED means Kafka acknowledged the event, not that email was delivered.
6. Open http://localhost:8025 (Mailpit) to inspect the captured email. Mailpit does not deliver real email.
7. Run `.\mvnw.cmd test` or IntelliJ Maven test. Internet required on first import. Stop dependencies with `docker compose down` (preserves Kafka volume).

## Real SMTP (optional)
Set IntelliJ run configuration environment variables SMTP_HOST, SMTP_PORT (e.g. 587), SMTP_USERNAME, SMTP_PASSWORD, SMTP_FROM, SMTP_AUTH=true, SMTP_STARTTLS=true. Set SPRING_PROFILES_ACTIVE=prod to disable the test endpoint. For Gmail use an app password if supported by your account. Never commit credentials. Production broker authentication/TLS, shared database, retention, monitoring and network configuration are not included. Local Kafka and Mailpit are intentionally bound to loopback.

## Event contract / integration
Topic: hirenexus.notifications.v1. Key: eventId. Value: UTF-8 JSON (StringSerializer). One event per recipient; use a distinct UUID per logical delivery, reuse the same UUID on retries. For an interview send two events, one per recipient. Event types are in NotificationEvent.Type. scheduledAt is a display string including timezone; meetingLink optional. No real emails or candidate data in local tests.

HRMS -> transactional outbox -> Kafka -> NotificationConsumer -> NotificationService -> SMTP. See integration/HRMS-INTEGRATION.md. This ZIP does not modify the existing HRMS. Until the producer is wired, the service only receives test events or externally published compatible events. Reminder scheduling is also a future HRMS responsibility; this service handles INTERVIEW_REMINDER events when received.

## Reliability
Consumer acknowledges after processing. Two retries (3 seconds apart) for transient failures, then .DLT; invalid events go directly to DLT. H2 notification_delivery stores successful event IDs, not email addresses. Replayed successful IDs are skipped. SMTP and database writes are not atomic: a crash after SMTP acceptance and before database insert can duplicate delivery. Single service instance only; no exactly-once guarantee. DLT replay is manual. Kafka retention also retains event payloads; protect broker access and configure retention before production. No production security or load tests performed.

## Verification
Source and archive prepared; Maven execution requires network/dependencies and Docker runtime. Run local tests and the Mailpit smoke test before integrating.
