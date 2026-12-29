# Pre-test review and next-phase checklist

## Verified
- Uploaded archive CRC integrity passed and all three required project directories are present.
- Compared current source with the 49 files from the previous consolidated feature overlay: 30 byte-identical, 19 whitespace-only differences; none missing.
- Frontend duplicate ReleaseFeatures.jsx was unused and used invalid paths. Removed the duplicate, fixed lint errors, moved calendar download into a utility, and prevented a stale slot-search response replacing newer results.
- Source-level frontend parsing and relative import resolution passed (35 JS/JSX modules). ESLint passed on src.
- Backend: 118 of 119 current Java sources compiled against available archived dependencies; unchanged KafkaNotificationTransport.java omitted because Kafka libraries unavailable here. Four notification contract/template/validation classes compiled. This is not a clean Maven dependency-resolution/build result.
- Nine standalone interview conflict/validation test groups passed, including overlap boundaries, both participants, reschedule/reassign, closed application and malformed URLs. These use in-memory fixtures; real concurrent MySQL behavior remains unverified.
- Selected applications now close open invitations; older invitations for unusable applications display closed, exact expiry is handled consistently, and past slots cannot be confirmed from the UI. Server performs final conflict checks.
- Manual new bookings require SHORTLISTED/INTERVIEW status; duration bounded 1–240 minutes. Meeting URLs must be HTTP/HTTPS, valid, and at most 255 characters to fit existing database column; invitations use same validation. Smart suggestions remain 15–240 minutes.
- Scheduled SQL reminder selection now uses the JVM clock consistently with the job logic for the one-hour cutoff, offer date and exact invite expiration.
- Legacy full-flow PowerShell script no longer attempts immediate completion of a next-day interview: it schedules near-future and waits until start; it now demands explicit -AllowCloudTests because it writes a synthetic file to S3. Do not run on production.
- Added local-safe configuration examples; removed actual secrets and generated/build files. Restored read-only interview overlap audit SQL.

## Not verified yet
- Maven clean builds and JUnit suites: no Maven/dependency downloads or Kafka libraries available in review environment.
- Vite production build: bundled Windows node_modules cannot execute here on Linux; fresh npm ci on Windows required.
- MySQL schema update/initialization, transactions/locks, AWS S3, Gemini, browser workflows, SMTP and Kafka delivery/retry, production network and container integration. No AWS or Gmail remote operations executed.
- Notification delivery records are keyed by event ID, not topic. Use separate schemas per delivery environment; replay stays OFF until isolation and idempotency verified.
- A local placeholder needs replacement before use. A successful source compile or frontend lint is not evidence that deployed services start.
- No live application, cloud deployment or existing database changed.

## Formal testing phase (use disposable DB, test Kafka or test-specific topic, synthetic users/data, Mailpit)
- [ ] Build both Java services from clean Maven wrapper, run unit suites. Run npm ci, npm run lint and npm run build.
- [ ] Validate all new additive tables and nullable interview schedule_revision migration; run audit-existing-interviews.sql read-only. Resolve existing conflicts manually.
- [ ] Auth: registration/login, invalid passwords, role boundaries, JWT expiry, CORS from exact frontend origin, cross-recruiter ownership.
- [ ] Job lifecycle: create, publish, edit, close; candidate visibility; duplicate application rejection; pipeline stage transitions.
- [ ] Interview: same interviewer overlap, same candidate across different jobs, adjacent appointments, midnight, working days/break/leave/buffer, skill mismatch, stale suggestions, two parallel claims, reassignment, cancellation, invalid URL, no early completion.
- [ ] Candidate invitations: expiry, superseded/closed invitations, past slot, unauthorized claim, booking race, pending reschedule, approval/decline, calendar export.
- [ ] Feedback and offer: correct interviewer access, feedback rules, active-interview guard, offer validity, accept/reject/withdraw, concurrent accepts across jobs, onboarding idempotency.
- [ ] Notifications: producer/consumer topic match, broker offline then retry, Mailpit email for candidate/interviewer/recruiter, reminders after explicit enable, cancel/reschedule invalidation, missing/invalid service token, retry/DLT, duplicate event and guarded replay.
- [ ] Resume and AI (separate controlled step only after AWS remediation): allowed PDF, invalid MIME and oversized PDF, recruiter authorization, private storage, evidence exact excerpts, rubric fallback, synthetic inputs and graceful provider errors; do not use real applicant data.
- [ ] Analytics and history for authorized jobs, CSV formula escaping, timezone boundaries, errors and empty states, responsiveness.
- [ ] Run separate Gmail smoke with approved recipient only; confirm branded template, never send normal recruitment stream to real addresses.

## Deployment gates (later)
- Formal test phase completed, known defects resolved, schema migration/backups and rollback plan.
- Production compose images/builds and health checks, TLS reverse proxy, exact CORS, ports/firewall, private notification service networking and Docker-safe broker/SMTP configuration.
- Replace development credential settings with IAM role or approved least-privilege mechanism, secret injection, secured S3, DB backups, monitoring; finish AWS incident remediation before reuse.
- Production mail transport policy remains test-only; decide approved production sender and delivery configuration. No automatic broadening of Gmail recipient rules.
- Decide cross-time-zone scheduling migration (currently LocalDateTime); data retention and access controls for resumes, AI evidence, failure payloads and audit data. Evidence cleanup requires enabled jobs or a separate manual retention routine.
- Use one notification consumer instance until multi-instance locking and SMTP recovery tested. SMTP accept + DB commit cannot provide exactly-once inbox delivery; duplicates can occur after a crash.
- Historical analytics start when audit collection began; no invented historic transitions. Calendar export is manual .ics, not calendar OAuth.
