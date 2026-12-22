#!/usr/bin/env bash
set -euo pipefail
STACK="${STACK_NAME:-nexus}"
docker stack rm "$STACK"
sleep 15
docker secret ls --filter "name=nexus_" -q | xargs -r docker secret rm || true
