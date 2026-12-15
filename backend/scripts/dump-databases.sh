#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

STACK="${STACK_NAME:-ems}"
DB_USER="${DB_USER:-postgres}"
mkdir -p ../database-dumps

dump() {
  local service="$1" database="$2" container
  container="$(docker ps -q --filter "label=com.docker.swarm.service.name=${STACK}_${service}" | head -n 1)"
  if [ -z "$container" ]; then
    echo "No running container for ${STACK}_${service}" >&2
    return 1
  fi
  docker exec "$container" pg_dump -U "$DB_USER" "$database" > "../database-dumps/${database}.sql"
}

dump user-db userdb
dump device-db devicedb
dump credential-db credentialdb
dump monitoring-db monitoringdb
dump support-db supportdb
echo "Dumps written to ../database-dumps/"
