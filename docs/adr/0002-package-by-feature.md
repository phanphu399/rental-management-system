# ADR-0002: Package-by-Feature Architecture

Status: Accepted
Date: 2026-08-15

## Context

We need maintainable, understandable code for a small team. Business rules (contracts, billing, payments, deposits) are the most valuable part of the system and must be easy to find, reason about, and test.

## Decision

Organize the backend by feature (`building`, `room`, `contract`, `metering`, `billing`, `payment`, `deposit`, ...). Within each feature use the layering `api → application → domain → infrastructure`. No full hexagonal/DDD ceremony.

## Consequences

- A feature's files live together: controllers, use cases, domain rules, and repositories for "payment" are all under one package.
- Domain rules are centralized and unit-testable without web/DB concerns.
- Cross-feature dependencies are explicit (a feature imports another feature's application/domain API).
- New developers can locate code by feature rather than by technical layer.