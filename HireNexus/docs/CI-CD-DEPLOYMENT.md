# Controlled EC2 delivery and same-host load balancing

**Do not run the deployment workflow until the local load-balancing and CI checks are green.** This setup assumes the already deployed single-backend stack in /home/ubuntu/hirenexus-production/HireNexus, Compose project hirenexus-prod, existing private .env and volumes. It does not replace AWS credentials, DNS, existing instance profile, S3 resume storage or the old application. Check the exact paths and instance first. If the original stack has already been modified to multi-backend, adapt the baseline rollback logic before proceeding.

## Data, security and reliability gates
- Test using synthetic data only. Complete the original DEPLOYMENT.md gates, especially concurrent bookings/duplicate applications across replicas, outbox retries/duplicate events, TLS/security review, backups/restore and performance. AWS public HTTPS needs to be allowed if you want the demo accessible, but SSH stays restricted. Rotate any previously exposed credentials before increasing public traffic.
- Validate available memory/CPU/disk on the actual host; one additional JVM and source builds increase load. The m7i-flex.large showed 8 GiB RAM, but that is not a capacity test. Use a maintenance window.
- The production overlay sets Hibernate ddl-auto=validate for both nodes. Existing database must already have the appropriate schema. Never deploy incompatible migrations through this pipeline. Recruitment's idempotent schema initialization still runs. Use controlled migrations and restore rehearsal for future changes.
- The deployment script retains releases, image revisions and local SQL backups. Review storage regularly and keep encrypted off-host verified backups. Never upload DB dumps to GitHub or the release bucket.
- The current project uses instance-local AI rate limits; all AI and evidence routes are therefore pinned to primary. The replica has no Gemini key. Normal notifications remain enabled on both nodes; the transactional outbox row lock reduces duplicate publishes; Kafka and SMTP are not exactly-once. Recruitment scheduler runs only on primary. No automatic promotion of these functions occurs.
- Caddy's production matcher distributes normal GET/HEAD requests; writes remain on primary, since multi-replica mutating concurrency has not been fully tested. No proxy retries are enabled to replay writes. Swapping containers can produce downtime. This is not an ALB and not multi-host HA.
- The workflow uses official GitHub/AWS action major tags for readability. Before authorizing production, pin each to a reviewed full commit SHA, protect main, restrict collaborator access, require deployment review (where available) and verify the exact commit. Never permit untrusted workflow code to assume the role.

## A. Create ONE dedicated private release-artifact bucket
Choose an available name in ap-southeast-2. General purpose, block public access, SSE-S3. Use lifecycle expiry for the releases/ prefix (for example 14 days; keep enough history for recovery). This is distinct from candidate resumes. An account-regional bucket is fine; use the full name. S3 storage/requests, existing EC2 and Actions usage may incur charges. Check AWS billing and GitHub plan usage before enabling.

## B. Verify the existing EC2 instance is SSM managed
In AWS Systems Manager, Fleet Manager / Managed nodes, verify that this exact instance is online. On the instance check the SSM Agent and AWS CLI. If not installed or running, choose the official Ubuntu instructions for the installed OS and confirm the current status; don't change the app until it is managed.
Add AmazonSSMManagedInstanceCore permissions to the EXISTING EC2 instance profile role if required; do not replace its existing resume policy. Add the scoped deploy/ec2-artifacts-read-policy.example.json after replacing ARTIFACT_BUCKET. Verify CLI S3 access. Do not create static AWS access keys for this.

## C. Install the deployment script and configuration
Transfer three files from the project's deploy/ folder with your existing restricted SSH key (use the current EC2 public IPv4):
```powershell
$ip = Read-Host "Current HireNexus EC2 public IPv4"
$key = "$HOME\Downloads\hirenexus-key.pem"
scp -i "$key" deploy/hirenexus-deploy.sh deploy/hirenexus-deploy.conf.example "ubuntu@${ip}:~/"
ssh -i "$key" "ubuntu@$ip"
```
On EC2:
```bash
sudo install -o root -g root -m 755 ~/hirenexus-deploy.sh /usr/local/sbin/hirenexus-deploy
sudo install -o root -g root -m 600 ~/hirenexus-deploy.conf.example /etc/hirenexus-deploy.conf
sudo nano /etc/hirenexus-deploy.conf
sudo bash -n /usr/local/sbin/hirenexus-deploy
command -v aws
sudo docker compose ls
```
Set DEPLOY_BUCKET to your actual bucket, keep region Sydney. Do not enter any access key or password. Verify original production Compose project and services. The production .env stays on EC2. After a successful versioned deployment, its private active config is under /var/lib/hirenexus-deploy/current/.env; only edit active config with deliberate review.

## D. Create the fixed SSM Command document
AWS Systems Manager → Documents → Create command document. Name HireNexus-Deploy, format JSON; use deploy/HireNexus-Deploy.ssm.json. It only accepts a 40-character commit and 64-character checksum and invokes the installed script. Check content before granting permission. Don't give GitHub access to AWS-RunShellScript or arbitrary SSM documents.

## E. Set up GitHub OIDC deploy role
AWS IAM → Identity providers. If no token.actions.githubusercontent.com OpenID Connect provider exists, create it with audience sts.amazonaws.com. Create a dedicated role trusted by the exact repository and GitHub production environment; use deploy/github-oidc-trust.example.json, replacing ACCOUNT_ID, OWNER and REPOSITORY with real values. Attach deploy/github-deployer-policy.example.json after substituting ARTIFACT_BUCKET, REGION, ACCOUNT_ID, INSTANCE_ID. Scope to the custom document, target instance and releases/ prefix, not administrator access. Review effective permissions. No AWS user keys are needed. Short-lived access is exchanged only in the approved deployment job.

GitHub repository → Settings → Environments → production:
- Restrict deployment branches to main. Require reviewer approval (and prevent self-review where supported), or do not enable CD until equivalent branch/environment controls are in place.
- Environment variables AWS_REGION (ap-southeast-2), HIRENEXUS_DEPLOY_BUCKET (full artifact bucket name), HIRENEXUS_INSTANCE_ID (the production instance ID), HIRENEXUS_DEPLOY_ROLE_ARN (the IAM role ARN). These are identifiers, not AWS keys.
- Never store the database/JWT/Gemini/SMTP secrets or PEM in the workflow.

## F. Dispatch, monitor and recover
Use GitHub Actions Run workflow on main; check deploy_to_ec2. Review and approve the exact commit. CI runs again, then uploads the source bundle and uses SSM. The EC2 script builds images tagged by Git SHA (not the exact CI image digest, since it builds from the verified source). Do not run multiple deployments or manually alter containers during rollout.

Check SSM command history and application status. Successful deploy points /var/lib/hirenexus-deploy/current to its source revision and keeps the prior source and images. Visit the unchanged public HTTPS URL. The script verifies only read-only health/access checks; it does not create production test records. If failure occurs, it attempts to restore prior application containers and retains a private SQL backup. If the status is still Pending/Unknown or the SSM process is interrupted, inspect the actual server before retrying. No automatic DB restore is attempted. For later deployments requiring migrations, use a separate approved plan. If the server fails mid-rollout, use the previous source and image revision and rehearse restore; don't run docker compose down -v.
 
## Official references
- GitHub AWS OIDC: https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws
- Caddy load balancing: https://caddyserver.com/docs/caddyfile/directives/reverse_proxy
- Compose extend: https://docs.docker.com/compose/how-tos/multiple-compose-files/extends/
- AWS Systems Manager: https://docs.aws.amazon.com/systems-manager/latest/userguide/run-command.html
