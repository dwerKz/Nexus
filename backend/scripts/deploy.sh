#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || cp .env.example .env
set -a
. ./.env
set +a

required_vars=(USER_DB_PASSWORD CREDENTIAL_DB_PASSWORD MONITORING_DB_PASSWORD SUPPORT_DB_PASSWORD JWT_SECRET INTERNAL_API_KEY ADMIN_PASSWORD SYNC_BROKER_PASSWORD DATA_BROKER_PASSWORD WS_ALLOWED_ORIGINS)
for name in "${required_vars[@]}"; do
  value="${!name:-}"
  if [[ -z "$value" || "$value" == *CHANGE_ME* ]]; then
    echo "ERROR: $name is empty or still contains CHANGE_ME. Configure backend/.env before deployment." >&2
    exit 1
  fi
done
if [[ ${#JWT_SECRET} -lt 32 ]]; then
  echo "ERROR: JWT_SECRET must contain at least 32 characters." >&2
  exit 1
fi
if [[ "$WS_ALLOWED_ORIGINS" == *"*"* ]]; then
  echo "ERROR: WS_ALLOWED_ORIGINS must contain explicit trusted origins; wildcard is not allowed." >&2
  exit 1
fi

STACK="${STACK_NAME:-nexus}"

if [ "$(docker info --format '{{.Swarm.LocalNodeState}}')" != "active" ]; then
  docker swarm init ${SWARM_ADVERTISE_ADDR:+--advertise-addr "$SWARM_ADVERTISE_ADDR"}
fi

. ./scripts/secrets.sh
prepare_secrets

export IMAGE_TAG="${IMAGE_TAG:-$(git rev-parse --short HEAD 2>/dev/null || echo 1.0.0)}"
built_services=(authorization-service user-service load-balancer monitoring-service websocket-service support-service frontend)

stack_files=(-c stack.yaml)
if [[ "${NEXUS_TLS:-false}" == "true" ]]; then
  stack_files+=(-c stack.tls.yaml)
fi

docker compose -f stack.yaml build
deploy_args=(--resolve-image never)
if [[ -n "${IMAGE_PREFIX:-}" ]]; then
  docker compose -f stack.yaml push "${built_services[@]}"
  deploy_args=(--with-registry-auth)
fi

docker stack deploy "${deploy_args[@]}" "${stack_files[@]}" "$STACK"
docker stack services "$STACK"
