# ADR-0009: Contract-Scoped, Fully Allocated Payments with Idempotency

Status: Accepted
Date: 2026-08-16

## Context

Phase 6 adds payment and debt management on top of Phase 5 invoices. A
landlord needs to record money received from tenants, see which invoices are
settled, reverse mistakes, and track outstanding (overdue) debt. Key
constraints from the earlier design: payments travel through the banking /
e-wallet gateway layer later (Phase 7), so a recorded payment today must be
replay-safe; money must never be divided between co-tenants of one contract;
and `Money` is transported as strings with whole-VND arithmetic (spec §10).

## Decision

Payments are **contract-scoped** and **fully allocated**:

```
amount == Σ allocation.amount
```

- `Payment` belongs to a `Contract` (never to a single tenant). A recorded
  payment is either `RECORDED` or `REVERSED` (minimal status set; nothing
  else is needed because allocation/reversal is synchronous).
- `PaymentMethod ∈ {CASH, BANK_TRANSFER, E_WALLET}` — an extensible seed set;
  Phase 7 gateways can grow it without schema changes.
- `paymentAmount` and every `PaymentAllocation.amount` are whole VND
  (`> 0 AND amount = floor(amount)`), enforced by DB CHECKs.
- `paymentDate` must not be in the future relative to today (UTC);
  violation → 422 `PAYMENT_DATE_INVALID`.
- **Allocation strategies**:
  - no `invoiceIds`/`allocations` given → server waterfalls over all
    outstanding invoices of the contract, ordered `dueDate ASC,
    billingPeriod ASC, invoiceId ASC`;
  - subset `invoiceIds` given → waterfall restricted to those invoices, never
    spilling onto unlisted invoices;
  - explicit `allocations` given → exactly those invoice/amount pairs, and
    their sum must equal the payment amount.
  - Overpayment (payment larger than total outstanding) → 409
    `PAYMENT_EXCEEDS_OUTSTANDING`.
- **Idempotency**: a client may send an `Idempotency-Key` header. The key is
  stored with `UNIQUE(created_by, idempotency_key)` (partial unique index,
  only when the key is non-null). A replay returns the stored payment (200);
  the same key with different payload → 409 `PAYMENT_IDEMPOTENCY_CONFLICT`;
  two concurrent requests racing on the same key → the loser gets 409 and the
  client retries with the same key to replay.
- **Concurrency**: payment recording and invoice cancellation take pessimistic
  locks on invoice rows (in ascending id order, avoiding deadlock), and
  entities are re-loaded *inside* the lock query (`entityManager.clear()`
  before `FOR UPDATE`) so optimistic `@Version` numbers and `paid_amount`
  snapshots are fresh. This avoids both `ObjectOptimisticLockingFailureException`
  races and lost updates on the invoice ledger.
- **Append-only ledger**: reversal does not delete rows — it flips the payment
  to `REVERSED`, reverses each allocation (restoring invoice balances via
  `reverseAllocation`), and requires a reason (blank → bean-validation
  400 `VALIDATION_FAILED`; service-level 400 backstop also exists). A
  re-allocation is a *new* payment, never a mutation of the old one.
- **Cancellation guard**: an invoice with live allocations cannot be cancelled
  (409 `INVOICE_HAS_ALLOCATIONS`); a cancelled invoice cannot receive
  allocations (422 `INVOICE_CANCELLED`).
- **Debt is derived**: `outstanding = total − paid_amount` per invoice; debt
  endpoints aggregate per contract (`totalOutstanding`, `overdueAmount` where
  `overdue = dueDate < today && outstanding > 0`). Debt is computed at read
  time, not stored.
- **Authorization**: recording/reversing and reading payments is LANDLORD-only
  via the ownership chain payment → contract → room → building → owner.
  Tenants get read-only visibility of payments/debt for contracts they are a
  party to; a tenant can never record or reverse.
- **Schema**: `V14` adds `payment` and `payment_allocation`; `V15` widens
  `invoice` with `paid_amount` and a widened status CHECK that admits
  `PARTIALLY_PAID`/`PAID`, plus safe CHECKs (`paid_amount ≥ 0`,
  `paid_amount ≤ total`, `(status in {PARTIALLY_PAID, PAID}) = (paid_amount > 0)`,
  `status = PAID ⇒ paid_amount = total`). V1–V13 are unchanged.

## Consequences

- Tenant debt never splits between co-tenants, and double-charging on retries
  is impossible because a payment is fully allocated and idempotent.
- Invoice `PAID` is exact: a `PAID` invoice is always fully settled, and any
  partial/full settlement flips status via the payment status recompute
  (`PARTIALLY_PAID` when `0 < paid_amount < total`, `PAID` when equal).
- The strict biconditional `PAID ⇔ paid_amount = total` is *not* enforced in
  DB because Phase 5 already allows zero-total invoices that are legitimately
  `PAID`; only the one-way implication is a constraint.
- Reversals are auditable (reason + timestamp) and the original ledger rows
  are preserved; re-allocating means recording a new payment.
- Phase 7 gateways can attach to the same contract-scoped payment model
  without schema churn; only `PaymentMethod` needs extending.
- Backend regression now covers payment domain, full integration flows
  (waterfall/subset/explicit/sum-match/overpay/whole-VND/future-date/
  idempotency replay+conflict/cancel-guard/authz), and concurrency; full
  suite: 255 backend + 53 frontend tests green.