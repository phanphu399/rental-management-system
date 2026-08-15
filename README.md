# Rental Property Management System

Production-oriented rental management system for small landlords and property managers in Vietnam.

- **Backend**: Spring Boot 3 (Java 21), Spring Security, Spring Data JPA, PostgreSQL 16, Flyway, Bean Validation
- **Frontend**: Vue 3, TypeScript, Vite, Vue Router, Pinia, Axios, Tailwind CSS, Vitest
- **Database**: PostgreSQL 16 (Docker), Testcontainers for integration tests

> Phase 0 (foundation) is complete. Business features are not implemented yet.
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

Defaults: `http://localhost:8080`. Connection settings are read from environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SERVER_PORT`) with development defaults matching `docker/.env.example`, so a fresh clone can start Postgres and the backend without setting any variables. Copy [.env.example](.env.example) to `.env` and export the variables to override.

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
- [ADR-0001](docs/adr/0001-modular-monolith.md) .. [ADR-0007](docs/adr/0007-one-owner-per-building.md) — architecture decisions

## Roadmap

Phase 0 (foundation) is done. Development continues in phases: 1 Authentication, 2 Building & Room, 3 Tenant & Contract, 4 Metering, 5 Billing, 6 Payment & Deposit, 7 Maintenance & Notification, 8 Reporting, 9 AI, 10 Hardening. Each phase ships with tests.