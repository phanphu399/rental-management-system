# ADR-0003: PostgreSQL

Status: Accepted
Date: 2026-08-15

## Context

We need a relational database with strong integrity guarantees for money and contract data: transactions, unique constraints, exclusion constraints (to prevent overlapping contracts), CHECK constraints, and JSONB for audit snapshots. The team also needs to run real databases in tests.

## Decision

Use PostgreSQL 16 in production and development (Docker), and Testcontainers PostgreSQL for integration tests.

## Consequences

- `EXCLUDE USING gist` with the `btree_gist` extension gives database-level protection against overlapping rental contracts.
- Partial unique indexes support "one active contract per room", "one owner per building", and "one reading per room/meter/period".
- `NUMERIC` for money avoids floating-point errors.
- JSONB supports before/after audit snapshots.
- Postgres is a well-known, reliable choice for this domain.