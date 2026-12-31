#!/usr/bin/env bash
# Install root-owned as /usr/local/sbin/hirenexus-deploy. Run on EC2, never in CI.
# Requires the existing hirenexus-prod stack, AWS CLI, SSM managed instance,
# disk space for backups and images, and /etc/hirenexus-deploy.conf.
set -Eeuo pipefail
umask 077
[[ $EUID -eq 0 ]] || { echo "Run through the approved SSM document"; exit 1; }
[[ $# -eq 2 && "$1" =~ ^[0-9a-f]{40}$ && "$2" =~ ^[0-9a-f]{64}$ ]] || exit 2
commit=$1 checksum=$2
base=/home/ubuntu/hirenexus-production/HireNexus
state=/var/lib/hirenexus-deploy
mkdir -p "$state/releases" "$state/backups"
chmod 700 "$state" "$state/releases" "$state/backups"
exec 9>"$state/deploy.lock"
flock -n 9 || { echo "Another deployment is running"; exit 1; }
[[ -f /etc/hirenexus-deploy.conf ]] || { echo "Missing root-owned deployment configuration"; exit 1; }
# shellcheck source=/dev/null
source /etc/hirenexus-deploy.conf
[[ "${DEPLOY_BUCKET:-}" =~ ^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$ ]] || exit 2
[[ "${AWS_REGION:-}" =~ ^[a-z0-9-]+$ ]] || exit 2
export AWS_REGION
old=$base
if [[ -L "$state/current" ]]; then
  old=$(readlink -f "$state/current")
  [[ "$old" =~ ^$state/releases/[0-9a-f]{40}/HireNexus$ ]] || exit 2
fi
[[ -f "$old/.env" && -f "$old/compose.yaml" ]] || exit 2
target="$state/releases/$commit"
[[ ! -e "$target" ]] || { echo "Revision directory already exists; review previous attempt before retry"; exit 1; }
work=$(mktemp -d "$state/.incoming.XXXXXXXX")
cleanup() { rm -rf -- "$work"; }
trap cleanup EXIT
aws s3 cp "s3://$DEPLOY_BUCKET/releases/$commit.zip" "$work/release.zip" --only-show-errors
printf '%s  %s\n' "$checksum" "$work/release.zip" | sha256sum -c -
# Reject path traversal, duplicate entries and symlinks in the zip.
python3 - "$work/release.zip" <<'PY'
import pathlib, stat, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
    seen=set()
    for i in z.infolist():
        p=pathlib.PurePosixPath(i.filename)
        if (p.is_absolute() or not p.parts or p.parts[0] != "HireNexus"
            or ".." in p.parts or "\\" in i.filename
            or str(p) in seen or stat.S_ISLNK(i.external_attr >> 16)):
            raise SystemExit("Unsafe release archive")
        seen.add(str(p))
    if z.testzip():
        raise SystemExit("Invalid release archive")
PY
unzip -q "$work/release.zip" -d "$work"
python3 "$work/HireNexus/scripts/secret-check.py" "$work/release.zip"
mkdir -m 700 "$target"
mv "$work/HireNexus" "$target/HireNexus"
new="$target/HireNexus"
# Keep existing configuration private; never put credentials in the release artifact.
install -m 600 "$old/.env" "$new/.env"
# Compose project name stays identical, preserving database/Kafka/Caddy volumes.
dc() {
  local dir=$1; shift
  local files=(-f "$dir/compose.yaml" -f "$dir/compose.prod.yaml")
  local rev=baseline
  if [[ "$dir" != "$base" ]]; then
    rev=$(basename "$(dirname "$dir")")
    files+=(-f "$dir/compose.lb.yaml" -f "$dir/compose.lb.prod.yaml" -f "$dir/compose.release.yaml")
  fi
  RELEASE_SHA="$rev" docker compose --project-directory "$dir" --env-file "$dir/.env" -p hirenexus-prod "${files[@]}" "$@"
}
dc "$new" config --quiet
# Backup existing DBs before modifying running application containers.
backup="$state/backups/$(date -u +%Y%m%dT%H%M%SZ)-$commit.sql"
dc "$old" exec -T mysql sh -c 'export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"; exec mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --databases smarthrms notification_db' > "$backup"
[[ -s "$backup" ]] || { echo "Database backup failed"; exit 1; }
# Build versioned application images while the old deployment still serves.
# Base image versions may move; this is a tested source revision, not a byte-identical CI image.
dc "$new" build backend notification frontend
# Validate both Caddy configs using the built frontend image without publishing ports.
dc "$new" run --rm --no-deps --entrypoint caddy frontend validate --config /etc/caddy/Caddyfile --adapter caddyfile
domain=$(python3 - "$new/.env" <<'PY'
import pathlib,re,sys
matches=[line.split("=",1)[1].strip().strip("'\x22") for line in pathlib.Path(sys.argv[1]).read_text().splitlines() if line.startswith("PUBLIC_DOMAIN=")]
if len(matches)!=1 or not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9.-]*\.[a-zA-Z]{2,}",matches[0]):
    raise SystemExit("Invalid PUBLIC_DOMAIN")
print(matches[0])
PY
)
# Apply application services only; do not restart MySQL/Kafka or remove volumes.
rollout() {
  local dir=$1
  dc "$dir" up -d --no-build --no-deps --wait --wait-timeout 240 backend || return 1
  if [[ "$dir" != "$base" ]]; then
    dc "$dir" up -d --no-build --no-deps --wait --wait-timeout 180 backend-replica || return 1
  fi
  dc "$dir" up -d --no-build --no-deps --wait --wait-timeout 180 notification || return 1
  dc "$dir" up -d --no-build --no-deps --wait --wait-timeout 120 frontend || return 1
}
health() {
  local url="https://$domain" i
  local opts=(--silent --show-error --max-time 15 --resolve "$domain:443:127.0.0.1")
  for i in $(seq 1 20); do
    if curl "${opts[@]}" --fail "$url/api/jobs/published" -o /dev/null &&
       curl "${opts[@]}" --fail "$url/login" -o /dev/null &&
       [[ $(curl "${opts[@]}" -o /dev/null -w '%{http_code}' "$url/api/users/me") == 401 ]] &&
       [[ $(curl "${opts[@]}" -o /dev/null -w '%{http_code}' "$url/api/internal/notification-validity") == 404 ]] &&
       [[ $(curl "${opts[@]}" -o /dev/null -w '%{http_code}' "$url/v3/api-docs") == 404 ]]; then
      return 0
    fi
    sleep 5
  done
  return 1
}
if rollout "$new" && health; then
  ln -s "$new" "$state/current.next"
  mv -Tf "$state/current.next" "$state/current"
  echo "Release $commit passed read-only HTTPS and access-control smoke tests."
else
  echo "Release failed. Attempting previous application revision; database restore is not automatic."
  if rollout "$old" && health; then
    if [[ "$old" == "$base" ]]; then
      dc "$new" stop backend-replica || true
      dc "$new" rm -f backend-replica || true
    fi
    echo "Previous revision restored; inspect the failed release and backup locally."
  else
    echo "Rollback did not pass health checks. Manual recovery required; database backup retained."
  fi
  exit 1
fi
