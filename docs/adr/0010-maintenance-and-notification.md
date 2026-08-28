# ADR-0010: Maintenance Requests with In-App Notifications

Status: Accepted
Date: 2026-08-16

## Context

Phase 7 adds tenant maintenance requests (spec sections 13/19) and an in-app
notification inbox (spec section 31). Tenants must be able to report defects,
follow them through a strict lifecycle, and be informed when the landlord acts
or when money moves. Landlords must assign, start, complete, reject, or cancel
requests for rooms in buildings they own, and may charge the tenant for a
completed repair. A charge must land on an invoice exactly once, never be lost
across regeneration, and the tenant must be told (via an in-app notification)
that an invoice was issued or a payment recorded.

Two tensions drove the decisions below:

1. The spec's `PUT /maintenance/{id}/status` collapses every transition into a
   single generic endpoint, which the Phase 6 pattern (explicit, typed action
   endpoints like `record`, `reverse`, `terminate`) already argues against.
2. Notifications and invoice charges are side effects of business actions and
   must stay consistent with them — so they are emitted inside the same
   transaction, never asynchronously or post-hoc.

## Decision

### Maintenance request model

- `maintenance_request` carries `category` (ELECTRICAL, PLUMBING,
  AIR_CONDITIONING, APPLIANCE, STRUCTURAL, OTHER), `priority` (LOW, MEDIUM,
  HIGH) and a strict `status` (SUBMITTED, ASSIGNED, IN_PROGRESS, COMPLETED,
  REJECTED, CANCELLED). COMPLETED, REJECTED and CANCELLED are terminal.
- Transitions are enforced by `MaintenanceRules` (a domain rule table), with
  the workflow `SUBMITTED → ASSIGNED → IN_PROGRESS → COMPLETED`; REJECT and
  CANCEL are reachable from any non-terminal state. A tenant cancels only a
  request they submitted; the landlord can reject or cancel requests in their
  own buildings. Every transition is `SELECT FOR UPDATE`, re-validated after
  the lock, then mutated + audited + notified in one transaction.
- **Tenant attribution requires an ACTIVE contract covering today.** A tenant
  can only submit for their own room (`TENANT_NOT_IN_CONTRACT` for an unrelated
  tenant), and both tenant self-service and landlord-attributed
  (`submittedByTenantId`) requests are rejected with `NO_ACTIVE_CONTRACT` (409,
  `NoActiveContractException`) once the contract has ended — a former tenant
  cannot raise new work, and a landlord cannot charge a former tenant. Landlord-
  run maintenance (no tenant attribution) on the landlord's own building is
  always allowed, covering vacant and post-contract rooms (checked on write in
  `MaintenanceService.create` via `ContractTenantRepository.existsBy… ActiveOn`).
- The enum literals and charge rules are mirrored by DB CHECKs (V16) so the
  schema cannot drift from the domain.

### API deviation from the spec

Instead of `PUT /maintenance/{id}/status`, the API exposes typed transition
endpoints (`POST /maintenance/{id}/assign|start|complete|reject|cancel`).
Reasons:

- Each transition carries different payloads (assign: optional `assignedTo`;
  complete: optional `cost` + `chargeToTenant`; reject/cancel: mandatory
  `reason`). A single `PUT status` forces either an opaque optional-object
  body or a fragile union type.
- A generic status endpoint invites invalid transitions to be expressed at the
  edge; typed endpoints make the state machine explicit and let the service
  reject `MAINTENANCE_STATUS_TRANSITION_INVALID` (422) or
  `MAINTENANCE_REQUEST_ALREADY_RESOLVED` (409) before any mutation.
- This mirrors the existing, accepted convention in this codebase (typed
  actions such as `/invoices/{id}/payments`, `/payments/{id}/reverse`,
  `/contracts/{id}/terminate`) and is recorded here as the documented
  deviation from spec section 19.

### Billing integration (exactly-once tenant charge)

- Completing a request with `chargeToTenant=true` requires a positive whole-VND
  `cost` (422 `MAINTENANCE_CHARGE_INVALID` otherwise).
- `MaintenanceCostBiller` scans the first eligible period on or after the
  completion month (up to 24 months) whose DRAFT invoice for the room exists.
  It adds an OTHER `invoice_line_item` carrying `source_maintenance_request_id`;
  a DRAFT invoice already carrying that request id is reconciled instead
  (recomputed total), and an ISSUED/PAID invoice is skipped in favour of the
  next eligible period.
- `source_maintenance_request_id` is protected by a partial unique index
  (V18) so a given completed request is billed to the tenant at most once even
  under regeneration or re-issue; `InvoiceLineComposer` skips lines whose
  source request already exists on the target invoice.
- The charge lands on a DRAFT invoice in the same transaction as the COMPLETED
  transition; nothing is deferred.

### In-app notifications

- Notifications are delivered only to **users** (`recipient_user_id NOT NULL`);
  `recipient_tenant_id` is a nullable provenance column used to render
  maintenance/ref details. Offline tenants (no user account) get none, and
  there is no retroactive generation.
- Exactly four events create notifications, each inside the business
  transaction that caused it: tenant submits a request → owning landlord;
  any transition → the submitting tenant; invoice issued → tenant users of the
  contract; payment recorded → tenant users of the contract.
- The inbox is `GET /notifications` (the authenticated user's own), with
  `GET /notifications/unread-count` for a badge and idempotent
  `POST /notifications/{id}/read`. There is deliberately **no read-all**
  endpoint (decision 8). Notification create/read are never audited.

### Schema

- `V16__create_maintenance_request.sql` (table + CHECKs),
  `V17__create_notification.sql` (table + indexes),
  `V18__invoice_line_item_maintenance_source.sql` (column + partial unique
  index). V1–V15 are unchanged.

## Consequences

- The transition state machine is enforceable and testable (`MaintenanceRules`
  unit tests + integration tests covering the full lifecycle, invalid
  transitions, terminal-state guard, tenant/landlord authorization and the
  exact-once charge landing on the DRAFT invoice).
- Typed transition endpoints are a deliberate, documented deviation from the
  spec; they should be kept in mind when the API contract is finalized
  externally.
- A maintenance charge can never duplicate onto an invoice, and regeneration
  or re-issue preserves the binding between the completed request and its
  OTHER line.
- Users stay informed through the inbox without email/SMS; a later provider
  can read the same `notification` rows without schema churn.
- The full pipeline (submit → assign → start → complete + charge → invoice →
  payment → notification) is covered by integration tests, and the backend
  suite (Flyway V1–V18 validation included) plus the frontend suite/build are
  green.