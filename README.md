# Rental Property Management System

Production-oriented rental management system for small landlords and property managers in Vietnam.

- **Backend**: Spring Boot 3 (Java 21), Spring Security, Spring Data JPA, PostgreSQL 16, Flyway, Bean Validation
- **Frontend**: Vue 3, TypeScript, Vite, Vue Router, Pinia, Axios, Tailwind CSS, Vitest
- **Database**: PostgreSQL 16 (Docker), Testcontainers for integration tests

> Phases 0-9 are complete (foundation through AI). Phase 10 (hardening) is in
> progress. The deposit ledger and scheduled jobs are explicitly deferred
> (see [ADR-0012](docs/adr/0012-deposit-ledger-deferred.md) and
> [ADR-0013](docs/adr/0013-scheduled-jobs-deferred.md)).
> The approved technical specification is the source of truth: [docs/technical-design.md](docs/technical-design.md).

## Prerequisites

- JDK 21 (required by spec)
- Node.js 20+ and npm
- Docker (Docker Desktop on Windows) for PostgreSQL and integration tests
- Maven is optional — the backend includes the [Maven Wrapper](backend/mvnw)

## Project layout

```
backend/    Spring Boot modular monolith (package-by-feature)
frontend/   Vue 3 + TypeScript single-page app
docker/     Docker Compose for PostgreSQL 16
docs/       Technical specification and ADRs
```

## Quick start

### 1. Start PostgreSQL

```bash
cd docker
copy .env.example .env     # then edit real credentials (never commit .env)
docker compose up -d
```

The Compose file requires the variables in `docker/.env`. Postgres listens on `localhost:5432` and stores data in a persistent Docker volume (`postgres_data`).

### 2. Run the backend

```bash
cd backend
mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

Defaults: `http://localhost:8080`. Connection settings are read from environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SERVER_PORT`) with development defaults matching `docker/.env.example`, so a fresh clone can start Postgres and the backend without setting any variables. Copy [.env.example](.env.example) to `.env` and the backend loads it automatically on startup (`spring.config.import`, resolved from the repo root or `backend/`); shell-exported variables still take precedence.

Health check:

```bash
curl http://localhost:8080/api/v1/health
# {"status":"UP","service":"rental-management-backend","time":"..."}
```

### 3. Run the frontend

```bash
cd frontend
npm install
npm run dev                 # http://localhost:5173
```

The Vite dev server proxies `/api` to the backend at `http://localhost:8080`. Open `http://localhost:5173` to see the health-check page (it calls `GET /api/v1/health`).

## Optional integration: transactional email & VietQR payments

Both are configured through environment variables (see [.env.example](.env.example)); the app works without either.

- **Email (SMTP)** — `MAIL_ENABLED=true` plus `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`. Notifications about maintenance and landlord-sent emails go out asynchronously; failures are logged, never rolled back. Without `spring.mail.host` the app still starts and emails are skipped. Manual sends from `POST /api/v1/emails/send` (landlord-only) are throttled (`APP_MAIL_RATE_LIMIT` per `APP_MAIL_RATE_WINDOW`).
- **VietQR / bank transfer** — `VIETQR_BANK_ID`, `VIETQR_BANK_NAME`, `VIETQR_ACCOUNT_NO`, `VIETQR_ACCOUNT_NAME`. The payment account is served to the frontend via `GET /api/v1/config/vietqr` and embedded in exported invoices. When left empty, the QR code is hidden.

## Optional demo dataset

Set `APP_BOOTSTRAP_EMAIL` and `APP_BOOTSTRAP_PASSWORD` to create the initial LANDLORD account on first boot, then
`APP_SEED_DEMO=true` to seed a realistic, idempotent dataset under that landlord (relative to "today", so it stays
alive on future dates):

- one building ("Chung cư mini Hòa Bình", Hà Nội) with 10 rooms → 7 occupied, 3 vacant
- 8 tenants and 8 contracts — 7 **ACTIVE**, one that **EXPIRED** last month (a freshly vacant room)
- electricity + water meters per rented room with ~10 months of monthly **FINAL** readings (recent 6 months)
- utility rates + generated invoices for the last 3 billing periods
- one submitted maintenance request

Useful for reviewing occupancy (`building.roomCount` / `occupiedCount`, `room.occupied` / `currentTenantName`),
the bulk monthly reading grid (`GET /api/v1/metering/bulk-readings`) and billing. Seeding is safe to repeat: if the
landlord already owns a building, the seeder skips.

## Tests

```bash
# Backend (integration tests use Testcontainers PostgreSQL — Docker must be running)
cd backend
.\mvnw.cmd test

# Frontend
cd frontend
npm test
```

## Environment files

| File | Purpose |
|---|---|
| `docker/.env` | Compose variables for PostgreSQL (copy from `docker/.env.example`) |
| `.env` (root) | Documentation + backend variables (copy from `.env.example`) |

Never commit real secrets. Both `.env` files are git-ignored; the `.env.example` files are committed.

## Documentation

- [Technical specification](docs/technical-design.md) — the approved V1 design and consistency review
- [ADR-0001](docs/adr/0001-modular-monolith.md) .. [ADR-0013](docs/adr/0013-scheduled-jobs-deferred.md) — architecture decisions

## Roadmap

Phases 0-9 are complete:

1. Authentication — 2. Building & Room — 3. Tenant & Contract — 4. Metering —
5. Billing — 6. Payment & Debt (deposit ledger deferred, ADR-0012) —
7. Maintenance & Notification — 8. Reporting — 9. AI.

Phase 10 (Hardening: audit polish, rate-limit tuning, backup/restore, perf,
Playwright e2e, load + security review) is in progress. Each phase ships with
tests. Scheduled jobs are deferred (ADR-0013).