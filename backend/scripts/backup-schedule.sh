#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

KEEP_DAYS="${BACKUP_KEEP_DAYS:-14}"
TARGET="${BACKUP_DIR:-../database-backups}"
STAMP="$(date +%Y%m%d-%H%M%S)"

./scripts/dump-databases.sh
mkdir -p "$TARGET/$STAMP"
cp ../database-dumps/*.sql "$TARGET/$STAMP/"
find "$TARGET" -mindepth 1 -maxdepth 1 -type d -mtime +"$KEEP_DAYS" -exec rm -rf {} +
echo "Backup stored in $TARGET/$STAMP"
