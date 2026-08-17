#!/usr/bin/env bash
# Phase 10: backup/restore smoke test. Writes a marker row, backs up, restores
# into a scratch database, verifies the marker survives, then cleans up.
# Run from the docker/ directory. Requires the postgres service to be up.
set -euo pipefail
cd "$(dirname "$0")"

set -a
[ -f .env ] && . ./.env
set +a
: "${POSTGRES_DB:?Set POSTGRES_DB in docker/.env}"
: "${POSTGRES_USER:?Set POSTGRES_USER in docker/.env}"
PGPASSWORD="${POSTGRES_PASSWORD:-}" export PGPASSWORD

TMP_DB="${POSTGRES_DB}_smoke"
TMP_DUMP="backups/smoke_$(date +%Y%m%d-%H%M%S).dump"
mkdir -p backups

echo "== 1. seed marker =="
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 \
    -c "DROP TABLE IF EXISTS _backup_smoke;" \
    -c "CREATE TABLE _backup_smoke (v text);" \
    -c "INSERT INTO _backup_smoke VALUES ('smoke-ok');"

echo "== 2. backup =="
docker compose exec -T postgres pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc > "$TMP_DUMP"

echo "== 3. scratch database =="
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d postgres -v ON_ERROR_STOP=1 \
    -c "DROP DATABASE IF EXISTS \"$TMP_DB\";" \
    -c "CREATE DATABASE \"$TMP_DB\" OWNER \"$POSTGRES_USER\";"

echo "== 4. restore =="
docker compose cp "$TMP_DUMP" postgres:/tmp/smoke.dump
docker compose exec -T postgres pg_restore -U "$POSTGRES_USER" -d "$TMP_DB" --no-owner /tmp/smoke.dump

echo "== 5. verify marker =="
RESULT="$(docker compose exec -T postgres psql -U "$POSTGRES_USER" -d "$TMP_DB" -tA -c "SELECT v FROM _backup_smoke;")"

echo "== 6. cleanup =="
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d postgres -c "DROP DATABASE IF EXISTS \"$TMP_DB\";"
docker compose exec -T postgres rm -f /tmp/smoke.dump
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "DROP TABLE IF EXISTS _backup_smoke;"
rm -f "$TMP_DUMP"

if [ "$RESULT" = "smoke-ok" ]; then
    echo "BACKUP/RESTORE SMOKE TEST: OK"
else
    echo "SMOKE TEST FAILED (marker='$RESULT')" >&2
    exit 1
fi