# ADR-0012: Deposit Ledger Deferred

Status: Accepted
Date: 2026-08-17

## Context

The deposit ledger is part of the approved technical specification but is not
implemented in the current repository.

The specification specifies the deposit ledger in four places:

1. **§12 Deposit Rules** — a ledger per contract
   (`DepositTransaction(type, amount, reason, createdBy)`); `RECEIVED` at
   contract start; `REFUNDED` on termination after deduction; `DEDUCTED` for
   damages/arrears; balance derived from the ledger; deposit is a liability,
   not income, not a payment, and is invisible to invoice outstanding and
   revenue reports.
2. **§14 Endpoints** — `GET/POST /contracts/{id}/deposits`.
3. **§22 Database schema** — a `deposit_transaction` table
   (`id, contract_id FK, type CHECK('RECEIVED','REFUNDED','DEDUCTED'),
   amount NUMERIC CHECK(amount>0), reason, ref_entity, created_by, created_at`).
4. **§28 Roadmap, Phase 6** — "Payment & Deposit: allocation, idempotency,
   debt, deposit ledger, `PaymentProcessor` port".

The Phase 6 commit (`77f53e1`, "phase-6: payment and debt management")
implemented payments and debt but not the deposit ledger, and ADR-0009 (the
Phase 6 decision record) covers payments only.

## Current state

Deposit is currently **not implemented** in the repository:

- **No Flyway migration** — V1–V18 contain no `deposit_transaction` table.
- **No entity/service/controller** — the `com.rental.deposit` package contains
  only `package-info.java`; there is no deposit ledger domain logic and no
  `GET/POST /contracts/{id}/deposits` endpoint.
- **No frontend feature** — there is no `deposits` feature under
  `frontend/src/features/`.
- **Contract termination does not implement deposit settlement** —
  `ContractService.terminate` records the termination and audit entry but does
  not create `RECEIVED`/`REFUNDED`/`DEDUCTED` ledger entries or run any deposit
  settlement workflow.

## Decision

The deposit ledger is **explicitly deferred**. It is **NOT part of Phase 10
(Hardening)** and will not be silently implemented inside any hardening work.

## Reason

Deposit is a business-domain feature, not hardening. Implementing it requires
its own design and implementation covering:

- the deposit transaction lifecycle (`RECEIVED` / `REFUNDED` / `DEDUCTED`);
- refund and deduction semantics (reason required, deduction for damages and
  arrears, optional link to maintenance cost);
- contract termination interaction (termination triggers the refund/deduction
  workflow);
- billing and reporting interaction (deposit must stay invisible to invoice
  outstanding and revenue reports);
- authorization (ownership chain via the existing `AccessPolicy`);
- auditability (own audit entries plus `audit_log`);
- concurrency and idempotency (deposit balance is derived from an append-only
  ledger; concurrent mutations need the same locking/idempotency discipline as
  payments);
- tests (domain rules, integration flows, isolation, concurrency).

That scope belongs in a dedicated feature phase, not in hardening.

## Scope rule

Phase 10 must not silently implement deposit functionality. Any deposit work
that surfaces during hardening (for example, touching contract termination,
billing, or reporting) must stop and be routed back through a scoped plan
rather than being added ad hoc.

## Future work

Deposit should be scheduled as a dedicated scoped phase or work item after
hardening, or explicitly reintroduced into the roadmap. Deferral does not
remove the spec requirement; it records that the requirement is unbuilt and
must be tracked rather than silently dropped.

## Clarification

The existing `Contract.agreedDeposit` field remains authoritative contract
data and stays unchanged. The missing piece is the deposit **transaction
ledger and lifecycle** (`deposit_transaction`, deposit rules, endpoints), not
the agreed-deposit amount stored on the contract.

## Consequences

- The gap between the specification and the implementation is now documented
  and tracked instead of silent.
- Phase 10 scope stays confined to hardening concerns.
- Deposit continues to be absent from runtime behavior until a dedicated
  phase reintroduces it through the roadmap.
