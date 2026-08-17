# Backup & Restore

Phase 10 adds minimal backup/restore tooling for the Postgres container. The
database is a single Docker named volume (`postgres_data`); the dumps are
Postgres custom-format archives created with `pg_dump`.

## Requirements

- `docker compose` (the `postgres` service must be up, see `docker/README` for
  starting it).
- The scripts run from the `docker/` directory and read `docker/.env`
  (`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT`).
- The shell scripts require `bash` (Git Bash or WSL on Windows). PowerShell
  equivalents are shown below.

## Backup

```bash
cd docker
./backup.sh                 # writes docker/backups/rental_<db>_<timestamp>.dump
./backup.sh /some/dir       # custom output directory
```

PowerShell equivalent:

```powershell
docker compose exec -T postgres pg_dump -U rental -d rental_management -Fc > backups\rental_$(Get-Date -Format yyyyMMdd-HHmmss).dump
```

## Restore

> **Warning:** restore drops existing objects first (`--clean --if-exists`) and
> overwrites current data.

```bash
cd docker
./restore.sh backups/rental_rental_management_20260817-120000.dump
```

PowerShell equivalent:

```powershell
docker compose cp backups\rental_rental_management_20260817-120000.dump postgres:/tmp/restore.dump
docker compose exec -T postgres pg_restore -U rental -d rental_management --clean --if-exists --no-owner /tmp/restore.dump
docker compose exec -T postgres rm -f /tmp/restore.dump
```

## Smoke test

Verifies the pipeline end to end: seeds a marker row, backs up, restores into a
scratch database, checks the marker survived, then cleans up.

```bash
cd docker
./backup-restore-smoke.sh   # prints "BACKUP/RESTORE SMOKE TEST: OK"
```

## Notes

- Backups do not include the `postgres_data` volume contents other than the DB
  (no other data lives there).
- For a scheduled/offsite backup story, pipe the dump to an external store
  (e.g. object storage). The dump is a single file, so this is a small
  addition later; Phase 10 keeps to the manual scripts plus the smoke test.