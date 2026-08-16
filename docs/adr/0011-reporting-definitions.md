# ADR-0011: Reporting Definitions (Revenue, Occupancy, Debt)

Status: Accepted
Date: 2026-08-16

## Context

Phase 8 adds reporting (spec section 28 roadmap; endpoints in section 18;
LANDLORD capability in section 4). The specification defines the three
endpoints and their names but not the metric definitions: it does not state
which invoices count as revenue, how occupancy is measured, or how the debt
report aggregates. These definitions must be locked before implementation so
that (a) the Phase 8 "data-correctness" tests have an authoritative golden
target, and (b) the Phase 9 AI read-only intents (`BUILDING_REVENUE`,
`OCCUPANCY`, `ROOM_DEBTORS`) reuse the exact same read services and semantics
(spec section 25/26).

Reporting is read-only: figures are derived at request time from the
authoritative stored data, never written back, never stored as mutable totals
(consistency review, spec section 24/29).

## Decision

### 1. Revenue (accrual, invoice-based)

Revenue is **accrual-based and derived from invoices**:

```
Revenue(period) = SUM(invoice.total)
  for invoices whose billingPeriod is within [from, to]
  and status IN (ISSUED, PARTIALLY_PAID, PAID)
```

- `CANCELLED` invoices are **excluded** (consistent with spec section 10: "Cancelled/replaced invoices are excluded from debt and reports").
- `DRAFT` invoices are **excluded**.
- `payment_date` is **never** used as the revenue time bucket. Deposits never
  appear in revenue (spec section 12: deposit "invisible to ... revenue
  reports").
- If the UI wants "collected" insight, it is a **separate KPI** (`totalCollected`
  derived from recorded payments), never labeled or summed as revenue.

### 2. Revenue time bucket

Revenue buckets by `invoice.billingPeriod` (YearMonth semantics; stored as a
first-of-month `DATE` per V12 `ck_invoice_period_first_day`). It does not bucket
by `issue_date` or `payment_date`.

### 3. Occupancy (monthly snapshot)

Occupancy uses **monthly snapshot** semantics. A room is **occupied** for month
M if at least one valid contract overlaps the month:

```
contract.startDate <= monthEnd
AND effectiveEndDate >= monthStart
```

where `effectiveEndDate = COALESCE(terminatedDate, endDate)`
(`Contract.effectiveEndDate()`, and the same predicate as
`ContractRepository.findBillableForPeriod`). Each room is counted **at most
once per month** (the non-overlap EXCLUDE invariant in V7 guarantees at most
one occupying contract, and the count is distinct per room regardless).

```
Occupancy rate = occupiedRooms / totalActiveRooms
```

- `RETIRED` rooms are **excluded** from the denominator.
- Soft-deleted rooms are excluded.
- **Documented limitation:** the current schema does not store historical
  room-status changes (room status is a current-value column, V6). Historical
  room lifecycle precision is therefore limited to available current room data;
  the denominator is the set of non-retired, non-deleted rooms known today, and
  occupancy history for rooms since retired/deleted is not reconstructable.

### 4. Debt

Debt business logic is **not duplicated**: the report reuses the authoritative
`DebtService` derivation (outstanding = `invoice.total - invoice.paidAmount`,
CANCELLED excluded).

```
outstanding = total - paidAmount
  for status IN (ISSUED, PARTIALLY_PAID, PAID)
  with CANCELLED excluded
overdue = dueDate < current UTC date AND outstanding > 0
```

`PAID` invoices are in the set for consistency but contribute zero outstanding.
Overdue uses the current UTC date, matching `DebtService` and `Invoice.outstanding()`.

### 5. API

Keep exactly the three spec endpoints:

```
GET /api/v1/reports/revenue
GET /api/v1/reports/occupancy
GET /api/v1/reports/debt
```

Filters:

| Endpoint | Filters |
|---|---|
| revenue | `buildingId`, `from` (yyyy-MM), `to` (yyyy-MM), `page`, `size` |
| occupancy | `buildingId`, `from` (yyyy-MM), `to` (yyyy-MM), `page`, `size` |
| debt | `buildingId`, `overdueOnly`, `page`, `size` |

No `tenantId` filter in Phase 8. Tenant-facing reporting is out of scope
(spec section 4 grants reports only to LANDLORD).

### 6. Response read-model DTOs

Simple read-model DTOs; no charts, exports, dashboards, or tenant PII:

- Revenue: `billingPeriod`, `totalInvoiced`, and optionally `totalCollected`
  as a **separate** KPI (never presented as revenue).
- Occupancy: `billingPeriod`, `occupiedRooms`, `totalRooms`, `occupancyRate`.
- Debt: `buildingId`, `totalOutstanding`, `overdueAmount`, `invoiceCount`,
  `overdueInvoiceCount`.

### 7. Database

- **No new migration expected** (no V19).
- No materialized tables or views.
- No mutable reporting totals; every figure is derived at read time.

### 8. Frontend

Landlord-only reports pages for revenue, occupancy, and debt. Simple tables
plus summary values, reusing the existing `formatVnd` money formatter
(`frontend/src/core/money.ts`). No chart dependency is added.

### 9. Tests

Golden-number (data-correctness) tests must explicitly verify:

- cancelled invoices excluded from revenue;
- draft invoices excluded from revenue;
- partial/paid invoices included in revenue;
- billing-period bucketing (not issue/payment date);
- occupancy period overlap boundaries;
- a room counted at most once per month;
- retired rooms excluded from the occupancy denominator;
- debt = `total - paidAmount`;
- overdue semantics (dueDate < current UTC date, outstanding > 0);
- landlord isolation (a landlord only sees own buildings);
- tenant `403` on all report endpoints.

## Consequences

- Revenue, occupancy, and debt now have single, testable definitions shared by
  Phase 8 implementation and Phase 9 AI read-only intents.
- Accrual-based revenue can diverge from cash collected; `totalCollected` is an
  explicit, separately-labeled KPI to avoid conflating the two.
- Occupancy history is bounded by current room data; the limitation is
  documented rather than hidden.
- Debt report behavior stays consistent with the existing `DebtService`, so no
  duplicated derivation logic can drift.
- Reporting remains purely read-only with zero schema impact.