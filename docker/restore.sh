#!/usr/bin/env bash
# Phase 10: restore a custom-format dump into the rental Postgres database.
# WARNING: existing objects are dropped first (--clean --if-exists). This
# overwrites current data. Run from the docker/ directory.
# Usage: ./restore.sh path/to/dump.dump
set -euo pipefail
cd "$(dirname "$0")"

set -a
[ -f .env ] && . ./.env
set +a
: "${POSTGRES_DB:?Set POSTGRES_DB in docker/.env}"
: "${POSTGRES_USER:?Set POSTGRES_USER in docker/.env}"
PGPASSWORD="${POSTGRES_PASSWORD:-}" export PGPASSWORD

DUMP_FILE="${1:?Usage: restore.sh <dump.dump>}"
[ -f "$DUMP_FILE" ] || { echo "Dump not found: $DUMP_FILE" >&2; exit 1; }

# pg_restore reads an archive file, so copy the dump into the container first.
docker compose cp "$DUMP_FILE" postgres:/tmp/restore.dump
docker compose exec -T postgres pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --no-owner /tmp/restore.dump
docker compose exec -T postgres rm -f /tmp/restore.dump
echo "Restore completed from $DUMP_FILE"