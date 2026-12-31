#!/usr/bin/env bash
# Disposable GitHub Actions runner ONLY. Never use this script on EC2 or your local existing stack.
set -Eeuo pipefail
cd "$(dirname "$0")/.."
if [[ "${GITHUB_ACTIONS:-}" != true || "${RUNNER_ENVIRONMENT:-}" != github-hosted ]]; then
  echo "Refusing: this script is for a disposable GitHub-hosted runner"; exit 1
fi
[[ ! -e .env ]] || { echo "Refusing: private .env found in checkout"; exit 1; }
python3 scripts/secret-check.py
python3 scripts/init-env.py
compose=(docker compose -p hirenexus-ci -f compose.yaml -f compose.local.yaml -f compose.lb.yaml -f compose.lb.local.yaml)
cleanup() {
  # Delete ONLY the ephemeral runner test volumes.
  "${compose[@]}" down -v --remove-orphans || true
}
trap cleanup EXIT
"${compose[@]}" config --quiet
PUBLIC_DOMAIN=ci.example.test RELEASE_SHA=ci docker compose -p hirenexus-ci -f compose.yaml -f compose.prod.yaml -f compose.lb.yaml -f compose.lb.prod.yaml -f compose.release.yaml config --quiet
# The existing Dockerfiles execute Maven verify and npm lint/build.
"${compose[@]}" build backend notification frontend
"${compose[@]}" up -d --no-build --wait --wait-timeout 420
"${compose[@]}" exec -T frontend caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile
PUBLIC_DOMAIN=ci.example.test docker compose -p hirenexus-ci -f compose.yaml -f compose.prod.yaml -f compose.lb.yaml -f compose.lb.prod.yaml run --rm --no-deps --entrypoint caddy frontend validate --config /etc/caddy/Caddyfile --adapter caddyfile
"${compose[@]}" -f compose.test.yaml run --rm --no-deps --build backend-context-test
python3 scripts/smoke-test.py
python3 scripts/check-lb.py --expect 2
"${compose[@]}" stop backend-replica
python3 scripts/check-lb.py --expect 1
"${compose[@]}" up -d --no-build --wait --wait-timeout 180 backend-replica
python3 scripts/check-lb.py --expect 2
# Verify ordinary read traffic survives loss of the primary; no writes here.
"${compose[@]}" stop backend
python3 scripts/check-lb.py --expect 1
"${compose[@]}" up -d --no-build --wait --wait-timeout 180 backend
python3 scripts/check-lb.py --expect 2
echo "CI smoke, two-node traffic distribution and read failover passed"
