#!/usr/bin/env bash
# Phase 10: pg_dump backup of the rental Postgres database (custom format).
# Runs from the docker/ directory. Usage: ./backup.sh [output-dir]
# The dump is streamed out of the container to the host. On Windows run under
# Git Bash / WSL, or use the equivalent PowerShell commands in docs/backup-restore.md.
set -euo pipefail
cd "$(dirname "$0")"

set -a
[ -f .env ] && . ./.env
set +a
: "${POSTGRES_DB:?Set POSTGRES_DB in docker/.env}"
: "${POSTGRES_USER:?Set POSTGRES_USER in docker/.env}"
PGPASSWORD="${POSTGRES_PASSWORD:-}" export PGPASSWORD

OUT_DIR="${1:-backups}"
mkdir -p "$OUT_DIR"
STAMP="$(date +%Y%m%d-%H%M%S)"
OUT_FILE="$OUT_DIR/rental_${POSTGRES_DB}_${STAMP}.dump"

docker compose exec -T postgres pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc > "$OUT_FILE"
echo "Backup written to $OUT_FILE"