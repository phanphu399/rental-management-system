# ADR-0007: One Landlord Owner per Building in V1

Status: Accepted
Date: 2026-08-15

## Context

In V1 a building is owned by exactly one LANDLORD. Property managers (multiple users managing one building) are a likely future requirement. We want to avoid a refactor of the core domain and of every ownership-scoped query when that happens.

## Decision

Store ownership in a `building_access` join table `(building_id, user_id, role_in_building)` with `role_in_building ∈ {OWNER}` in V1. A partial unique index enforces at most one `OWNER` per building at the database level. All ownership checks flow through a single `AccessPolicy` component. `PROPERTY_MANAGER` is not implemented in V1.

## Consequences

- Exactly one owner per building is guaranteed by the database, not just the application.
- Adding managers later = adding a `MANAGER` role value + one branch in `AccessPolicy`; no schema or query refactor.
- Ownership-scoped queries join `building_access`, which is the single source of truth for access decisions.
- Authorization design stays extensible without over-engineering the current implementation.