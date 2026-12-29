from pathlib import Path
import secrets
import os
root = Path(__file__).resolve().parents[1]
target = root / ".env"
if target.exists():
    raise SystemExit("Refusing to overwrite existing .env")
generated = {"MYSQL_ROOT_PASSWORD", "DB_PASSWORD", "NOTIFICATION_DB_PASSWORD",
             "JWT_SECRET", "NOTIFICATION_INTERNAL_TOKEN"}
lines = []
for line in (root / ".env.deploy.example").read_text().splitlines():
    key = line.split("=", 1)[0]
    if key in generated:
        line = key + "=" + secrets.token_hex(32)
    if key == "AWS_S3_BUCKET":
        line = key + "=hirenexus-staging-placeholder"
    lines.append(line)
fd = os.open(target, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
with os.fdopen(fd, "w") as f: f.write("\n".join(lines)+"\n")
print("Created private .env. Set bootstrap admin email/password and a dedicated private S3 bucket before cloud tests.")
