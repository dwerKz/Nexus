#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

STACK="${STACK_NAME:-nexus}"
DB_USER="${DB_USER:-postgres}"
DUMP_DIR="${1:-../database-dumps}"

restore() {
  local service="$1" database="$2" container file="$DUMP_DIR/$2.sql"
  if [ ! -f "$file" ]; then
    echo "Missing dump $file" >&2
    return 1
  fi
  container="$(docker ps -q --filter "label=com.docker.swarm.service.name=${STACK}_${service}" | head -n 1)"
  if [ -z "$container" ]; then
    echo "No running container for ${STACK}_${service}" >&2
    return 1
  fi
  docker exec "$container" psql -U "$DB_USER" -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS ${database} WITH (FORCE)" -c "CREATE DATABASE ${database}"
  docker exec -i "$container" psql -U "$DB_USER" -d "$database" -v ON_ERROR_STOP=1 < "$file"
  echo "Restored $database"
}

restore user-db userdb
restore credential-db credentialdb
restore monitoring-db monitoringdb
restore support-db supportdb
