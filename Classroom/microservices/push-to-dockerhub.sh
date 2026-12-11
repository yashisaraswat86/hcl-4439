#!/usr/bin/env bash
set -euo pipefail

# Build and push microservice Docker images to Docker Hub.
# Usage:
#   ./push-to-dockerhub.sh -u <dockerhub_username> [-t <tag>] [-s <service>] [--no-cache]
#
# Environment variables (also loaded from .env if present):
#   DOCKERHUB_USERNAME  Docker Hub username/namespace (required if -u not passed)
#   IMAGE_TAG           Image tag (default: latest)
#   DOCKERHUB_TOKEN     Optional Docker Hub access token for non-interactive login

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

if [[ -f ".env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source ".env"
  set +a
fi

DOCKERHUB_USERNAME="${DOCKERHUB_USERNAME:-}"
IMAGE_TAG="${IMAGE_TAG:-latest}"
TARGET_SERVICE=""
NO_CACHE_FLAG=""
PLATFORM=""

# Map service directory -> Docker Hub image repository name (matches docker-compose.prod.yml)
declare -A SERVICE_IMAGES=(
  ["hrmseurekaserver"]="hrms-eureka-server"
  ["hrmsapigateway"]="hrms-api-gateway"
  ["hcldatabase"]="hrms-attendance-service"
  ["payroll"]="hrms-payroll-service"
  ["microservices-frontend"]="hrms-frontend"
)

SERVICE_ORDER=(
  "hrmseurekaserver"
  "hrmsapigateway"
  "hcldatabase"
  "payroll"
  "microservices-frontend"
)

usage() {
  cat <<EOF
Usage: $(basename "$0") [OPTIONS]

Build and push Dockerfiles in this workspace to Docker Hub.

Options:
  -u, --username <user>    Docker Hub username (or set DOCKERHUB_USERNAME)
  -t, --tag <tag>          Image tag (default: latest, or set IMAGE_TAG)
  -s, --service <dir>      Push only one service directory:
                           hrmseurekaserver | hrmsapigateway | hcldatabase | payroll | microservices-frontend
  -p, --platform <plat>    Target platform (e.g., linux/amd64)
      --no-cache           Build without Docker layer cache
  -h, --help               Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    -u|--username)
      DOCKERHUB_USERNAME="${2:?Missing value for $1}"
      shift 2
      ;;
    -t|--tag)
      IMAGE_TAG="${2:?Missing value for $1}"
      shift 2
      ;;
    -s|--service)
      TARGET_SERVICE="${2:?Missing value for $1}"
      shift 2
      ;;
    -p|--platform)
      PLATFORM="${2:?Missing value for $1}"
      shift 2
      ;;
    --no-cache)
      NO_CACHE_FLAG="--no-cache"
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Error: Unknown option '$1'" >&2
      usage
      exit 1
      ;;
  esac
done

if ! command -v docker >/dev/null 2>&1; then
  echo "Error: docker CLI is not installed or not on PATH." >&2
  exit 1
fi

if [[ -z "$DOCKERHUB_USERNAME" || "$DOCKERHUB_USERNAME" == "your-dockerhub-username" ]]; then
  echo "Error: DOCKERHUB_USERNAME is required (pass -u <username> or set it in .env)." >&2
  exit 1
fi

if [[ -n "$TARGET_SERVICE" && -z "${SERVICE_IMAGES[$TARGET_SERVICE]:-}" ]]; then
  echo "Error: Unknown service '$TARGET_SERVICE'." >&2
  echo "Valid services: ${SERVICE_ORDER[*]}" >&2
  exit 1
fi

# Authenticate to Docker Hub
if [[ -n "${DOCKERHUB_TOKEN:-}" ]]; then
  echo "Logging into Docker Hub as '$DOCKERHUB_USERNAME' using DOCKERHUB_TOKEN..."
  printf '%s' "$DOCKERHUB_TOKEN" | docker login -u "$DOCKERHUB_USERNAME" --password-stdin
else
  echo "Verifying Docker Hub login (will prompt if not already logged in)..."
  docker login -u "$DOCKERHUB_USERNAME"
fi

build_and_push() {
  local service_dir="$1"
  local image_name="${SERVICE_IMAGES[$service_dir]}"
  local full_image="${DOCKERHUB_USERNAME}/${image_name}:${IMAGE_TAG}"
  local dockerfile_path="${SCRIPT_DIR}/${service_dir}/Dockerfile"

  if [[ ! -f "$dockerfile_path" ]]; then
    echo "Error: Dockerfile not found at '$dockerfile_path'" >&2
    exit 1
  fi

  echo ""
  echo "============================================================"
  echo "Building $full_image from ./$service_dir/Dockerfile"
  echo "============================================================"

  local build_args=()
  if [[ -n "$NO_CACHE_FLAG" ]]; then
    build_args+=("$NO_CACHE_FLAG")
  fi
  if [[ -n "$PLATFORM" ]]; then
    build_args+=("--platform" "$PLATFORM")
  fi

  docker build ${build_args[@]+"${build_args[@]}"} -t "$full_image" -f "$dockerfile_path" "${SCRIPT_DIR}/${service_dir}"

  echo "Pushing $full_image to Docker Hub..."
  docker push "$full_image"
}

if [[ -n "$TARGET_SERVICE" ]]; then
  build_and_push "$TARGET_SERVICE"
else
  for service in "${SERVICE_ORDER[@]}"; do
    build_and_push "$service"
  done
fi

echo ""
echo "Done! All requested images have been pushed to Docker Hub under '${DOCKERHUB_USERNAME}' with tag '${IMAGE_TAG}'."
