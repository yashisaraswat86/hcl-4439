# HireNexus – Deployment candidate

Three modules: Java 21 Spring Boot recruitment backend, notification service (Kafka, transactional outbox, MySQL), React/Vite frontend.

**Do not replace the working deployment.** Extract to a NEW folder. This archive contains source and Docker configuration, no real credentials or database backup. Run staging on Windows Docker Desktop or another Docker Compose host first.

1. Install/start Docker Desktop, Python 3 and ensure sufficient free disk/RAM.
2. At this folder root: `python scripts/init-env.py`. Edit the resulting private `.env` locally; set a unique bootstrap admin email/password and dedicated private S3 bucket. For non-cloud smoke checks, placeholder bucket is acceptable; resume upload will not work. Do not paste your previous .env or use leaked keys.
3. `powershell -ExecutionPolicy Bypass -File .\scripts\test-release.ps1 -Start`
4. Open http://localhost:8087 and http://localhost:18025. The old application or Docker projects on port 5173 are not touched.
5. Use a separate test S3 bucket and synthetic data, then run the opt-in full workflow script in smarthrms:
   `powershell -ExecutionPolicy Bypass -File .\run-e2e.ps1 -BaseUrl http://localhost:8087/api -AllowCloudTests -SkipAI`.
6. Do not expose the public deployment until the remaining gates in docs/DEPLOYMENT.md and docs/RELEASE-AUDIT.md pass.

Mailpit captures, not delivers, mail. Gmail remains restricted to an explicitly approved test recipient. Do not send external mail until separately validated. No production database contents were included.
