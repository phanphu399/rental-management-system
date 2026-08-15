# ADR-0005: Tenant Login Is Optional

Status: Accepted
Date: 2026-08-15

## Context

Small landlords often manage tenants who do not (or will not) use a login. Tenants are fundamentally business records, not necessarily users of the system. But some tenants will want to view invoices, pay, and submit maintenance requests online.

## Decision

Keep `Tenant` and `User` as separate concepts. A `Tenant` is an identity/business record managed by the landlord. Login is optional: a `Tenant` may be linked to a `User` account (nullable `tenant.user_id`). Offline tenants have no `User` and cannot authenticate; the landlord manages all their data. `role=TENANT` applies to `User` records only.

## Consequences

- Landlord can fully manage offline tenants: contracts, invoices, payments, maintenance.
- Tenants with accounts get self-service: view own data, submit requests, see notifications.
- Later adding self-registration or invitations only touches the link/creation path, not the core tenant domain.
- In-app notifications only reach tenants who have a `User`; offline-tenant communication is out of V1 scope.