# ADR-0013: Scheduled Jobs Deferred

Status: Accepted
Date: 2026-08-17

## Context

The approved technical specification mentions scheduled jobs in two places:

1. **§16 Backend Architecture** — "Scheduled jobs: contract status reconcile,
   invoice generation, overdue reconciliation."
2. **§29 Risks** — contract status drift is mitigated by "Derived status +
   lazy reconcile + nightly job".

The current implementation deliberately keeps the state these jobs would
reconcile as **derived, not stored**:

- Contract status is derived from dates on every read via
  `Contract.effectiveStatus(LocalDate)` (`Contract.java:128`) — there is no
  stored status column to drift out of sync.
- Invoice generation is manual and idempotent per contract/period
  (`POST /invoices/generate`, backstopped by the DB partial unique index
  `uq_invoice_contract_period`) — no nightly generation job is required.
- Debt/overdue is computed at read time by `DebtService`
  (outstanding = `invoice.total - invoice.paidAmount`, overdue derived from
  `dueDate`), not stored — there is no stored overdue state to reconcile.

Because the reconciliable state is lazy and derived, the drift each job would
prevent cannot occur in the current schema.

## Current state

No scheduling infrastructure exists: there are no `@Scheduled` methods and no
`@EnableScheduling` anywhere in the backend.

## Decision

Scheduled jobs are **explicitly deferred**. They are **NOT part of Phase 10
(Hardening)** and will not be added inside any hardening work.

## Reason

A scheduled-job subsystem (scheduling infrastructure, job definitions, lock
guards, retry/backoff, observability) is new runtime functionality, not
hardening of existing code. It would only add value once there is stored,
mutable state that can drift — which the current derived-state design
deliberately avoids.

## Scope rule

Phase 10 must not silently introduce scheduling. If a hardening task needs a
time-based operation, it must be implemented without a job scheduler (for
example, lazy cleanup on an existing write path) or routed back through a
scoped plan.

## Future work

Reintroduce scheduled jobs explicitly in the roadmap when there is
time-based automation to run: nightly contract-status reconciliation if
status becomes stored, overdue notifications, login/audit retention
cleanup at scale, or invoice-generation automation. Deferral does not
remove the §16/§29 mentions; it records that derived state is currently the
active mitigation.

## Clarification

Deferral does not change the derived-state behavior. Contract status, debt,
and overdue remain computed at read time exactly as today.

## Consequences

- No scheduling dependency, lock-guard logic, or job infrastructure is added
  in Phase 10.
- The gap between the specification's scheduled-jobs mention and the
  implementation is documented and tracked instead of silent.
- Time-based concerns that do surface (for example, retaining the
  `login_attempt` table) use lazy cleanup on existing write paths, not a job
  scheduler.