#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || cp .env.example .env
set -a
. ./.env
set +a

STACK="${STACK_NAME:-ems}"

if [ "$(docker info --format '{{.Swarm.LocalNodeState}}')" != "active" ]; then
  docker swarm init ${SWARM_ADVERTISE_ADDR:+--advertise-addr "$SWARM_ADVERTISE_ADDR"}
fi

docker compose -f stack.yaml build
docker stack deploy --resolve-image never -c stack.yaml "$STACK"
docker stack services "$STACK"
