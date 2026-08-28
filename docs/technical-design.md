# Rental Property Management System — Final V1 Technical Specification

Status: **Approved** (v1.1 — incorporates locked decisions on tenant accounts, property managers, and payment methods).
This document is the single source of truth for the V1 implementation.

---

## 0. Locked Scope Decisions (V1)

| Area | Decision |
|---|---|
| Tenant accounts | Tenant is an identity/business record managed by the landlord. Login is optional; a Tenant may optionally be linked to a `User` account. V1 supports both tenants with and without login accounts. |
| Property managers | V1 supports **exactly one LANDLORD owner per building**. No multi-manager delegation. Authorization is designed so `PROPERTY_MANAGER` can be added later without rewriting the core domain. |
| Payment methods | V1 supports `CASH`, `BANK_TRANSFER`, `E_WALLET`. No payment gateways. E-wallet payments are recorded manually with an optional transaction/reference code. The payment domain is designed so a real gateway can be added later. |
| Metering | `Room → Meter → MeterReading`. A physical meter is a first-class entity; readings attach to a meter, never to a room or contract directly. Replacement retires the old meter and installs a new one; history is never destroyed. Contract used only to determine billing eligibility per period. |
| Deposit | Separate `DepositTransaction` ledger (`RECEIVED / REFUNDED / DEDUCTED`). Never negative payments. |
| AI | Inside the monolith behind ports. Read-only. Fallback path required. Never executes SQL. |
| Money | `NUMERIC`/`BigDecimal`, string transport, no JS floats. |
| Architecture | Modular monolith, package-by-feature, `api → application → domain → infrastructure`. |
| Scope exclusions | No chat/social/complex accounting/gateways/microservices/K8s/event-driven-everywhere/complex perms/mobile. |

---

## 1. System Overview

A single **Spring Boot 3 (Java 21)** modular monolith + **PostgreSQL 16**, with a **Vue 3 + TypeScript** frontend. One deployable backend; domain rules centralized in a domain layer. AI is an in-process optional capability behind port interfaces; the core system runs fully without it.

Why modular monolith: one team, one deployable, local transactions, no operational complexity. Package-by-feature provides the module boundaries needed for future extraction without the cost of microservices.

## 2. Functional Requirements

**LANDLORD**
- Manage buildings and rooms.
- Manage tenants, including **offline tenants** (no login required). Optionally create a login for a tenant (creates a linked `User`).
- Create, view, terminate contracts; track occupancy.
- Record electricity/water meter readings (per room, per period).
- Generate monthly invoices (rent, electricity, water, internet, other, late fee) with proration; idempotent.
- Record payments (cash / bank transfer / e-wallet) with allocation to oldest debt; idempotency keys. E-wallet payments are recorded manually with an optional transaction/reference code.
- View deposits per contract; record receive/refund/deduct.
- Manage maintenance requests (assign → in progress → complete/reject/cancel), optional cost charged to tenant.
- View notifications; send simple notifications to tenants with accounts.
- View reporting: revenue, occupancy, debt.
- Use read-only AI features (consumption analysis, anomaly detection, natural-language queries) with fallback behavior.

**TENANT (only if they have a linked `User` account)**
- View own room, active contract, invoices, payment history, outstanding balance.
- Submit maintenance requests for their own room.
- View notifications.
- Use AI read-only queries scoped to their own data (subset of intents).

**Offline tenants**: no login; all interaction is handled by the landlord on their behalf.

## 3. Non-Functional Requirements

| Attribute | Target |
|---|---|
| Availability | Core features fully work when AI is unavailable (fallback providers). |
| Maintainability | Package-by-feature; rules in one domain layer; DTOs never leak entities. |
| Security | OWASP-aligned; landlord ownership isolation; tenant data isolation; IDOR/BOLA protection. |
| Testability | Unit + integration (Testcontainers) + security + concurrency tests as part of development. |
| Performance | Paginated lists; <300ms p95 reads; proper indexes. |
| Consistency | Money and contract operations transactionally safe with concurrency protection. |
| Observability | Structured logs, request IDs, audit log for important operations. |

## 4. Roles and Permissions

| Role | Capabilities |
|---|---|
| `LANDLORD` | Full CRUD over **own** buildings/rooms/tenants/contracts/readings/invoices/payments/deposits/maintenance; reports; AI read-only. |
| `TENANT` | Read-only on own room/contract/invoices/payments/debt; create maintenance for own room; own notifications; AI read-only on own scope. |

**Ownership model (future-proofed for `PROPERTY_MANAGER`):**
- Building ownership is stored in a **`building_access`** table `(building_id, user_id, role_in_building)`.
- **V1 allows exactly one owner per building**: `role_in_building ∈ {OWNER}` and a **partial unique index** guarantees at most one `OWNER` row per building (DB-enforced).
- **Every** ownership/scope decision flows through a single `AccessPolicy` component (`AccessPolicy.assertBuildingAccess(user, buildingId)`, `assertTenantAccess(...)`).
- Adding `PROPERTY_MANAGER` later = add the role value + one branch in `AccessPolicy`. No schema/query refactor of the core domain.

Why `building_access` now instead of a plain `building.landlord_id`: it is a small, ordinary join table that makes the future manager role a data change instead of a refactor, while the partial unique index keeps the V1 "exactly one owner" invariant simple and DB-safe. Authorization stays a single seam.

## 5. Domain Model

```
User ── role (LANDLORD|TENANT), email, passwordHash, status
Tenant ── identity record, optional link to User (nullable user_id)
Building ── address, status; owners via building_access (exactly one OWNER in V1)
Room ── Building, code/floor/type/area, base price, utility flags, status
Contract ── Room + [Tenant]s, period, rent, agreedDeposit, paymentDay, status
ContractTenant ── join, isLead
Meter ── Room, meterType (ELECTRICITY|WATER), serialNumber, installedAt, removedAt, status (ACTIVE|RETIRED)
MeterReading ── Meter, readingDate, billingPeriod, value, previousValue, source, status (DRAFT|FINAL)
MeterReadingCorrection ── MeterReading, originalValue, correctedValue, reason, correctedBy
UtilityRate ── Building, meterType, rate, effectiveFrom
Invoice ── Contract, period, totals, status; computed from line items
InvoiceLineItem ── type (RENT|ELECTRICITY|WATER|INTERNET|OTHER|LATE_FEE), amount
InvoiceAdjustment ── original ↔ replacement (reversal/correction)
Payment ── Contract, amount, method (CASH|BANK_TRANSFER|E_WALLET), reference, status, idempotencyKey
PaymentAllocation ── Payment ↔ Invoice, amount
DepositTransaction ── Contract, type (RECEIVED|REFUNDED|DEDUCTED), amount, reason
MaintenanceRequest ── Room, submitter, category, priority, status, cost
Notification ── recipient (User and/or Tenant), type, payload ref, read
AuditLog ── actor, action, entity ref, before/after, requestId
```

## 6. Entity Relationships

```
User 1─N building_access N─1 Building   (exactly one OWNER per building in V1)
Building 1─N Room
User N─M Tenant  (optional, nullable user_id on tenant)     [landlord-created accounts]
Room 1─N Contract (non-overlapping, EXCLUDE constraint)
Contract N─M Tenant (via ContractTenant)
Room 1─N Meter           (at most one ACTIVE meter per type, DB partial unique index)
Meter 1─N MeterReading   (UNIQUE meter+billingPeriod)
MeterReading 1─N MeterReadingCorrection   (append-only correction ledger)
Building 1─N UtilityRate
Contract 1─N Invoice       (UNIQUE contract+period)
Invoice 1─N InvoiceLineItem
Invoice 1─N PaymentAllocation N─1 Payment
Contract 1─N Payment
Contract 1─N DepositTransaction
Room 1─N MaintenanceRequest
User/Tenant 1─N Notification
```

## 7. Complete Business Rules

**Contracts & occupancy**
1. A room has **at most one ACTIVE contract** at any time.
2. A room has **no overlapping contracts** (any status that occupies the room): `EXCLUDE` constraint over `daterange(start_date, end_date)` + application check.
3. **Contract status is consistent with dates**: `DRAFT` (start in future) → `ACTIVE` (start ≤ today ≤ end) → `EXPIRED` (today > end); `TERMINATED` only by explicit action with reason and `terminated_at ≤ end_date`. Status reconciled lazily on read + nightly job.
4. A tenant may not hold **two contracts with overlapping periods** (default policy). Application-level check under lock (per-tenant across rooms).
5. Occupancy **is derived** from active contracts. `Room.status` stores operational flags only (`ACTIVE | MAINTENANCE | RETIRED`), not occupancy.
6. Contract termination requires a **reason**; triggers deposit refund workflow and final prorated invoice.
7. `end_date ≥ start_date`; `paymentDay ∈ [1..31]`.

**Metering**
8. A physical meter is a first-class entity attached to a room. A room may have **at most one ACTIVE** meter per type (`ELECTRICITY`, `WATER`); retired meters stay readable for history. Meter serial numbers are globally unique.
9. A reading belongs to a **meter** (`Meter → MeterReading`), never directly to a room or a contract. Exactly one reading row per `(meter, billingPeriod)`; `billingPeriod` is a YearMonth (first day of the month). Because there is only one row per slot regardless of status, at most one FINAL reading exists per meter per period.
10. **Monotonic**: for the same physical meter, `value ≥ previous value`. A decrease is rejected (`METER_READING_DECREASE`). Meter replacement resets the sequence because the new meter is a different physical meter; a reading of `0` on the new meter is valid.
11. `value ≥ 0`; source `MANUAL | IMPORTED | ESTIMATED`. `previousValue` is a **snapshot** at creation time for audit stability; consumption = `value − previousValue`. Corrections never silently cascade into later historical readings.
12. Readings may be recorded even when the room has no active contract; such readings are stored, queryable historically, and derived as `eligibleForBilling=false`. Billing eligibility is resolved from the **billable** contract in the billing period (`start_date ≤ last_day(P)` and `effective_end ≥ first_day(P)`, where `effective_end = COALESCE(terminated_date, end_date)`); a reading recorded in the termination month therefore remains eligible for billing.

**Billing**
13. `Invoice.total = Σ line items`; total recomputed from items on persist (invariant).
14. Line items: rent, electricity, water, internet, other, late fee.
15. **No arbitrary mutation of finalized invoices** (`ISSUED` or later with payments/allocations). Corrections use `InvoiceAdjustment` (cancel + replacement, or reversal invoice).
16. Invoice generation is **idempotent**: `UNIQUE(contract_id, period)`; job skips existing.
17. Proration for partial months by calendar day; utilities by consumption/day-share; rounding documented (below).
18. `OVERDUE` is **derived** (due date passed, outstanding > 0), not stored.

**Payments**
19. **Payment cannot exceed outstanding** on any allocated invoice. Partial payments allowed.
20. **Oldest-debt-first** default allocation; configurable.
21. Idempotency: `idempotencyKey` unique per payment; replay returns existing result.
22. Payment + allocations + invoice `paidAmount` update atomically with concurrency protection (no double-pay).
23. Debt = Σ outstanding over non-cancelled issued invoices (derived).
24. Methods: `CASH`, `BANK_TRANSFER`, `E_WALLET`. E-wallet/bank transfers are recorded manually with an optional `reference` (transaction code). No gateway calls in V1.
25. **Gateway extensibility**: payment recording goes through a `PaymentProcessor` port seam. The V1 implementation is "manual recording" (immediate `RECORDED`); a real gateway later replaces the adapter and extends the status set (`PENDING/SUCCESS/FAILED/REFUNDED`) without changing core allocation logic.

**Deposits (separate from payments)**
26. Agreed deposit stored on contract; actual movements in `DepositTransaction`.
27. Types: `RECEIVED`, `REFUNDED`, `DEDUCTED`. Deductions require a reason (may reference a maintenance cost).
28. Deposit balance = Σ received − Σ refunded − Σ deducted. **Never represented as a Payment**; never affects invoice outstanding.

**Maintenance**
29. Tenant (or landlord on tenant's behalf) submits for a room; tenant can only submit for **their own** room. Attributing work to a tenant (tenant self-service, or landlord on a tenant's behalf) additionally requires an **ACTIVE contract covering today**: an unrelated tenant is rejected (`TENANT_NOT_IN_CONTRACT`), and a tenant whose contract has ended is rejected with `NO_ACTIVE_CONTRACT` (409). Landlord-run maintenance on the landlord's own room (no tenant attribution) is always allowed, including vacant rooms and rooms whose contract has ended.
30. Workflow: `SUBMITTED → ASSIGNED → IN_PROGRESS → COMPLETED`, or `REJECTED / CANCELLED` with reason.

**Miscellaneous**
31. Notification on: invoice issued, payment received, request status change.
32. Money is never negative except where explicitly allowed (adjustment line items).

## 8. Contract Lifecycle

```
DRAFT ──(start date reached, auto)──▶ ACTIVE ──(end date passed, auto)──▶ EXPIRED
                                            │
                                            └─(terminate + reason)─▶ TERMINATED
```
- Auto-transitions via lazy reconcile + nightly job (status can never contradict dates).
- Termination: requires `terminationReason`, sets `terminatedAt`, triggers: final prorated invoice for the month, deposit refund/deduction workflow, room becomes vacant (no active contract).

## 9. Metering Rules

- A **physical meter** is a first-class entity: `Room → Meter → MeterReading`. Readings are **never** attached to a room or a contract directly.
- A room may have **at most one ACTIVE electricity meter and one ACTIVE water meter** (DB partial unique indexes). Retired meters remain readable and are never destructively removed once readings exist.
- **Meter replacement** is one transaction: record the old meter's mandatory closing reading → retire the old meter (`removedAt`, `status=RETIRED`) → install a new ACTIVE meter → optionally record the new meter's initial reading. The new meter starts a **new monotonic sequence**; `0` is a valid first value. Readings are never overwritten or transferred between meters.
- `billingPeriod` is a **YearMonth** (first day of the month in the DB). Exactly one reading row per `(meter, billingPeriod)`; therefore at most one FINAL reading exists per meter per period. `readingDate` must satisfy `readingDate ≥ billingPeriod` and `readingDate ≤ billingPeriod + 2 months` (V1 rule, easily changed later).
- `value` is the **cumulative counter**, `≥ 0`; `previousValue` is a **snapshot** captured at creation for audit stability; consumption = `value − previousValue`. `previousValue` is not an independent source of truth.
- **Monotonic**: for the same physical meter, `value ≥ previous value`; a decrease is rejected (`METER_READING_DECREASE`). Replacement resets the sequence (different physical meter).
- **Lifecycle**: `DRAFT` (editable/deletable) → `FINAL` (immutable in place, finalization idempotent). A FINAL reading may only change through an explicit **correction** that appends a `meter_reading_correction` record (original value, corrected value, reason, actor, timestamp) — original audit history is preserved. Corrections never silently cascade into later historical readings.
- Source is `MANUAL | IMPORTED | ESTIMATED` only (no `ADJUSTMENT`; corrections are correction records).
- At invoice generation for period P, billing eligibility is resolved via **the contract active in P** for the room (`start_date ≤ last_day(P)` and `effective_end ≥ first_day(P)`; unique by the non-overlap rule, so the mapping is unambiguous). Readings may be recorded without a contract (`eligibleForBilling=false`) for maintenance/historical purposes.
- **Bulk monthly entry**: `GET /metering/bulk-readings?buildingId&period` (LANDLORD) returns one editable row per active meter in the building — room code/floor/type, meter type + serial, last reading value + period, and (if present) this period's value and status. Each row is saved through the same create/update path as a manual reading; the UI validates `value ≥ last reading` and shows status (DRAFT/FINAL or "chưa có") per row.
- Building and room responses surface derived occupancy for the UI: `Building.roomCount`, `Building.occupiedCount`, `Room.occupied`, and `Room.currentTenantName` (lead tenant snapshot). Both are recomputed on read from ACTIVE contracts, so a terminated/expired contract instantly frees the room.

## 10. Billing Rules

- Monthly invoice per active contract per period; **UNIQUE(contract_id, period)** guarantees idempotent generation.
- Line items computed:
  - Rent: contract `rent_amount`, prorated by day-share for partial months.
  - Electricity/water: `consumption × UtilityRate` (rate effective for the period; versioned by `effectiveFrom`).
  - Internet/other/late fee: explicit entries.
- **Money convention**: all amounts in whole VND. Backend `BigDecimal` (scale 2 internal, scale 0 for VND invariant); DB `NUMERIC(14,2)`; API serializes money as **strings**; frontend treats money as strings, formats with `Intl.NumberFormat`, and **never performs arithmetic with JS floats**.
- Rounding: per line item to nearest 1,000 VND, then sum — documented and unit-tested.
- Finalized invoice corrections: `InvoiceAdjustment` (original → replacement, or reversal invoice with negative items). Cancelled/replaced invoices are excluded from debt and reports.

## 11. Payment Rules

- Recorded by landlord (or visible as history to tenants). Methods: `CASH | BANK_TRANSFER | E_WALLET`.
- Allocation: explicit per-invoice or auto **oldest-debt-first**.
- Enforcement: for each allocated invoice, `allocated ≤ outstanding`; partial allowed.
- Transaction: allocate → update `invoice.paid_amount` → set status (`PARTIALLY_PAID`/`PAID`) → all in one transaction, with `SELECT ... FOR UPDATE` on target invoices + optimistic `@Version`; idempotency key lookup first.
- Corrections: void + re-record (audited), never silent edit.
- Gateway extensibility: recording flows through a `PaymentProcessor` port; V1 adapter is manual-recording only.

## 12. Deposit Rules

- Ledger per contract: `DepositTransaction(type, amount, reason, createdBy)`.
- `RECEIVED` at contract start; `REFUNDED` on termination after deduction; `DEDUCTED` for damages/arrears (reason required, optional link to maintenance cost).
- Balance derived from ledger; auditable (own audit entries + `audit_log`).
- **Separate accounting**: deposit is a liability, not income, not a payment; invisible to invoice outstanding and revenue reports.

## 13. Maintenance Workflow

```
SUBMITTED → ASSIGNED → IN_PROGRESS → COMPLETED
    └────────── REJECTED (reason) / CANCELLED (reason)
```
- Tenant scoping: request `room_id` must be a room in a contract where the tenant is a party.
- Completion may attach a `cost`; if `charge_to_tenant`, it becomes an `OTHER` line item on the next invoice.
- Status changes notify the submitter.

## 14. Authentication & Authorization

- **JWT access token** (~15 min) + **rotating refresh token** (hashed in DB, revocable on logout/password change).
- **BCrypt** password hashing; login rate limiting + lockout (DB-backed attempt tracking).
- Bearer tokens (no cookies) → no CSRF; strict CORS to the frontend origin.
- Authorization, in order:
  1. Role check (`@PreAuthorize`).
  2. **`AccessPolicy`** — the single seam for object-level checks and data scope.
  3. All queries scoped by the caller's ownership (landlord: via `building_access`; tenant: via contracts where they are a party).
- **Tenant login is optional**: a tenant logs in only if a `User` with `role=TENANT` is linked to the `Tenant` record. Offline tenants have no `User` and cannot authenticate; the landlord manages all their data.
- **DTOs only** across the API; entities never serialized.

## 15. Security Threat Model

| Threat | Mitigation |
|---|---|
| IDOR/BOLA | `AccessPolicy` on every object; never trust client IDs to scope; negative tests. |
| Cross-tenant leakage | Ownership filters via `building_access`; integration tests. |
| Token theft/replay | Short access tokens, rotating refresh, revocation. |
| SQL injection | JPA parameterized queries only. |
| XSS | Vue auto-escaping; no `v-html` on user data. |
| CSRF | No cookies; Bearer header; strict CORS. |
| Credential breach | BCrypt; rate limiting; lockout; no secrets in logs. |
| Money double-spend | Locks + idempotency + transactional allocation. |
| PII (CCCD) | Encrypted/masked at rest and display; excluded from logs/audit. |
| Log injection / over-logging | Structured logging; sanitize user fields. |
| AI prompt injection | LLM output treated as suggestion only; structured-intent extraction; backend validation; never SQL. |

## 16. Backend Architecture

- Spring Boot 3.x, Java 21, Spring Security, Data JPA, Flyway, Bean Validation, JUnit 5, Mockito, Testcontainers, Maven.
- Package-by-feature; within each feature: `api` (controller/DTO) → `application` (use cases, `@Transactional`) → `domain` (entities, value objects, rules) → `infrastructure` (JPA repositories).
- Shared `common` (error envelope, money/date value objects, base entity, `AccessPolicy`), `security`, `notification`, `reporting`, `ai`.
- Scheduled jobs: contract status reconcile, invoice generation, overdue reconciliation.
- No unnecessary enterprise abstraction; single deployable.

## 17. Frontend Architecture

- Vue 3 Composition API (`<script setup>`), strict TypeScript, Vite, Vue Router, Pinia, Axios, Tailwind.
- Feature-first: `src/features/<domain>/` (`api.ts`, `store.ts`, `views/`, `components/`), shared `src/core/` (http, types, router, money formatting).
- Axios instance: attach access token; single-flight silent refresh on 401; error normalization to the envelope.
- Router guards: auth + role; tenant/landlord route separation.
- Metering UI (Phase 4): `src/features/metering/` — `MetersView`/`MeterFormView`/`ReplaceMeterView` (landlord meter management per room), `ReadingsView`/`ReadingFormView`/`CorrectReadingView` (reading CRUD, finalize, correct, correction history), `MyReadingsView` (tenant read-only view resolving own rooms via `GET /contracts` then `GET /rooms/{roomId}/meters`+`/readings`); routes `meters`, `meter-new`, `meter-edit`, `meter-replace`, `readings`, `reading-new`, `reading-edit`, `reading-correct` (LANDLORD) and `my-readings` (TENANT).
- Money: strings throughout; display via `Intl.NumberFormat('vi-VN')`; no JS float arithmetic. Meter values travel as strings for display; consumption = value − previousValue.

## 18. REST API Design

- Base `/api/v1`; JSON; pagination `page`/`size` (≤100), `sort`, filters; OpenAPI documented.
- Error envelope (below). Money as strings.

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout`, `GET /users/me` |
| Buildings | `GET/POST /buildings`, `GET/PUT/DELETE /buildings/{id}` |
| Rooms | `GET/POST /buildings/{id}/rooms`, `GET/PUT/DELETE /rooms/{id}` |
| Tenants | `GET/POST /tenants`, `GET/PUT /tenants/{id}`, `POST /tenants` (optional `createUser`) |
| Contracts | `GET/POST /contracts`, `GET /contracts/{id}`, `POST /contracts/{id}/terminate` |
| Meters | `POST /meters`, `GET /meters?roomId&type&status`, `GET /meters/{id}`, `PUT /meters/{id}`, `DELETE /meters/{id}`, `POST /meters/{id}/replace` (LANDLORD) |
| Readings | `POST /meters/{meterId}/readings` (LANDLORD), `GET /meters/{meterId}/readings`, `GET /meters/{meterId}/readings/{id}`, `PUT /meters/{meterId}/readings/{id}`, `POST /meters/{meterId}/readings/{id}/finalize`, `POST /meters/{meterId}/readings/{id}/correct`, `DELETE /meters/{meterId}/readings/{id}`, `GET /meters/{meterId}/readings/{id}/corrections` (mutations LANDLORD), `GET /rooms/{roomId}/readings`, `GET /rooms/{roomId}/meters` (role-aware: LANDLORD owning building, TENANT own contracts), `GET /metering/bulk-readings?buildingId&period` (LANDLORD, monthly grid) |
| Billing | `POST /invoices/generate` (idempotent, `{period, buildingId?}`), `GET /invoices`, `GET /invoices/{id}`, `POST /invoices/{id}/cancel` |
| Payments | `POST /payments` (`Idempotency-Key`, `{contractId, amount, method, reference, allocations?}`), `GET /payments?contractId` |
| Deposits | `GET/POST /contracts/{id}/deposits` |
| Maintenance | `GET/POST /maintenance`, `PUT /maintenance/{id}/status` |
| Notifications | `GET /notifications`, `POST /notifications/{id}/read`, `GET /notifications/unread-count` |
| Reports | `GET /reports/revenue`, `GET /reports/occupancy`, `GET /reports/debt` |
| AI | `POST /ai/query`, `GET /ai/analysis/consumption`, `GET /ai/anomalies` |
| Health | `GET /health` |

## 19. Database Schema Design

PostgreSQL 16, `snake_case`, `BIGINT` PKs, FK indexes, Flyway `V*.sql`.

Key tables and constraints:

```
users(id PK, email UNIQUE, password_hash, role CHECK('LANDLORD','TENANT'), status, version)
refresh_tokens(id, user_id FK, token_hash, expires_at, revoked_at)
building(id PK, name, address_* , status CHECK)
building_access(id, building_id FK, user_id FK, role_in_building CHECK('OWNER'),
                UNIQUE(building_id,user_id),
                UNIQUE partial: one OWNER per building via
                CREATE UNIQUE INDEX ON building_access(building_id) WHERE role_in_building='OWNER')
room(id PK, building_id FK, code, floor, room_type, area, base_price NUMERIC(14,2),
     has_water, has_electricity, has_internet, status CHECK('ACTIVE','MAINTENANCE','RETIRED'))
tenant(id PK, full_name, dob, id_number(encrypted), phone, email, user_id FK NULL, created_by FK, version)
contract(id PK, room_id FK, rent_amount NUMERIC, agreed_deposit NUMERIC, start_date, end_date,
         payment_day CHECK 1-31, status CHECK('DRAFT','ACTIVE','TERMINATED','EXPIRED'),
         terminated_at, termination_reason, created_by, version,
         EXCLUDE USING gist(room_id WITH =, daterange(start_date,end_date) WITH &&))  -- btree_gist
contract_tenant(contract_id FK, tenant_id FK, is_lead, PK(contract_id,tenant_id))
meter(id PK, room_id FK, meter_type CHECK('ELECTRICITY','WATER'), serial_number UNIQUE,
      installed_at, removed_at, status CHECK('ACTIVE','RETIRED'), created_by FK, version,
      partial UNIQUE(room_id) WHERE meter_type='ELECTRICITY' AND status='ACTIVE',
      partial UNIQUE(room_id) WHERE meter_type='WATER' AND status='ACTIVE')
meter_reading(id PK, meter_id FK, reading_date, billing_period DATE(first-of-month),
              value NUMERIC(12,2) CHECK(value>=0), previous_value NUMERIC(12,2) CHECK(previous_value>=0),
              source CHECK('MANUAL','IMPORTED','ESTIMATED'), status CHECK('DRAFT','FINAL'),
              note, recorded_by FK, version,
              UNIQUE(meter_id, billing_period))
meter_reading_correction(id PK, reading_id FK, original_value NUMERIC, corrected_value NUMERIC,
                         reason, corrected_by FK, created_at)
utility_rate(id PK, building_id FK, meter_type, rate NUMERIC, effective_from, UNIQUE(building_id,meter_type,effective_from))
invoice(id PK, contract_id FK, room_id FK, period, issue_date, due_date,
        status CHECK('DRAFT','ISSUED','PARTIALLY_PAID','PAID','CANCELLED'),
        total_amount NUMERIC CHECK>=0, paid_amount NUMERIC CHECK>=0, version,
        UNIQUE(contract_id, period))
invoice_line_item(id, invoice_id FK, line_type CHECK('RENT','ELECTRICITY','WATER','INTERNET','OTHER','LATE_FEE'),
                  description, amount NUMERIC)
invoice_adjustment(id, original_invoice_id FK, replacement_invoice_id FK NULL, reason, created_by, created_at)
payment(id PK, contract_id FK, amount NUMERIC CHECK(amount>0), payment_date,
        method CHECK('CASH','BANK_TRANSFER','E_WALLET'), reference VARCHAR NULL,
        status CHECK('RECORDED','VOIDED'), idempotency_key UNIQUE NULL, created_by, version)
payment_allocation(id, payment_id FK, invoice_id FK, amount NUMERIC, UNIQUE(payment_id, invoice_id))
deposit_transaction(id PK, contract_id FK, type CHECK('RECEIVED','REFUNDED','DEDUCTED'), amount NUMERIC CHECK(amount>0),
                    reason, ref_entity, created_by, created_at)
maintenance_request(id PK, room_id FK, tenant_id FK NULL, category, priority, status
        CHECK('SUBMITTED','ASSIGNED','IN_PROGRESS','COMPLETED','REJECTED','CANCELLED'),
        description, assigned_to, cost NUMERIC NULL, charge_to_tenant BOOL, created_by, resolved_at)
notification(id PK, recipient_user_id FK NULL, recipient_tenant_id FK NULL, type, title, body, ref_type, ref_id, read_at, created_at)
audit_log(id PK, actor_user_id, action, entity_type, entity_id, before JSONB, after JSONB, request_id, created_at)
login_attempt(id PK, email, success, attempted_at)   -- rate limiting / lockout
```

- **DB-level invariant protection** where practical: contract non-overlap (`EXCLUDE` + `btree_gist`), unique active contract per room (partial unique index `WHERE status='ACTIVE'`), exactly one owner per building (`owner_id` on building in V1), one active meter per room/type (partial unique indexes), unique reading per meter/period, global unique meter serial, CHECKs on statuses/money/reading window, non-negative values.
- **Application-level** for the rest (status derivation, proration, allocation, tenant-overlap rule, authz).

## 20. Validation Strategy

1. **API/DTO** — Bean Validation: required, format (email/phone), ranges, money strings parseable.
2. **Domain** — invariants in entities/domain services (date ordering, monotonic readings, allocation ≤ outstanding, status transitions), unit-tested.
3. **Concurrency** — optimistic `@Version` on invoice/payment; pessimistic locks on contract creation and reading finalization.
4. Cross-field rules live in the domain, never only in DTOs.

## 21. Error Handling

```json
{ "requestId": "...", "code": "PAYMENT_EXCEEDS_OUTSTANDING", "message": "...", "errors": [ { "field": "...", "message": "..." } ] }
```
- Mapping: validation → 400; authn → 401; authz → 403; not found → 404; business conflict → 409; invalid domain state → 422.
- Typed domain exceptions; thin controllers; `@RestControllerAdvice`; `requestId` in MDC + response; no stack traces to clients.

## 22. Transaction Boundaries

- One use case = one `@Transactional` at the application layer; reads read-only.
- Payment: single transaction (idempotency check → lock invoices → allocate → update paid/status).
- Contract creation: lock room row → validate overlap → insert → audit.
- Invoice generation: idempotent per period; bounded batches to avoid long locks.
- Deposit, termination (contract + final invoice + deposit workflow) — single transactions per aggregate; termination orchestrated by one application service.

## 23. Logging & Audit

- SLF4J/Logback structured JSON; MDC `requestId`, `userId`, `role`.
- **Audit log** (same transaction) for: contract create/terminate, invoice generate/cancel/adjust, payment record/void, deposit transactions, tenant create/update, meter create/update/replace/delete, reading create/update/finalize/correct/delete.
- Never log: passwords, tokens, CCCD, full payment references.

## 24. Testing Strategy

- **Unit (JUnit 5)**: all business rules — proration/rounding, monotonic readings, contract status transitions, allocation, deposit balance, maintenance workflow.
- **Service (Mockito)**: orchestration, `AccessPolicy` guards, error mapping.
- **Integration (Testcontainers Postgres + @SpringBootTest)**: Flyway migrations, repositories, transactional flows (payment+invoice), the DB overlap constraints.
- **Security/ownership tests**: tenant accesses another's invoice → 403; landlord accesses another's building → 403; offline tenant cannot authenticate.
- **Concurrency tests**: double-payment race, double-billing race, overlapping-contract race.
- **Frontend (Vitest + Vue Test Utils)**; **Playwright E2E** later for critical flows (login → invoice → payment).
- Tests are part of each phase's definition of done.

## 25. AI Architecture

- In-process, in the `ai` package, **behind ports**:
  ```
  NaturalLanguageInterpreterPort   (question → {intent, params})
  NaturalLanguageExplainerPort     (result → Vietnamese explanation)
  ConsumptionAnalyzerPort          (trends)
  AnomalyDetectorPort              (unusual readings)
  ```
- Default providers are **deterministic** (stats, ratio/anomaly heuristics, template text). An optional LLM adapter is enabled by feature flag `app.ai.provider=none|llm`. All providers are behind timeouts; failure → fallback provider. Core system has zero dependency on AI.
- **AI is READ-ONLY** for V1: it cannot modify contracts, invoices, payments, readings, tenants, rooms, or buildings. Enforcement by design (read-only services + no write methods exposed to AI adapters).
- **Output is suggestion, not authoritative data**: anomaly responses carry `confidence` and an `isSuggestion` flag; they never alter stored business data.
- **NL query flow (LLM never runs SQL):**
  ```
  User question → LLM extracts structured {intent, params} (whitelisted catalog)
  → backend validates intent + params (types, period, building ownership)
  → AccessPolicy authorization (normal)
  → normal read application service (same code path as UI, same scoping)
  → database → result DTO
  → LLM (optional) generates natural-language explanation; fallback = template rendering
  → { answer, intent, data, aiGenerated }
  ```
- Data isolation unchanged: a landlord's question is scoped to their `building_access`; a tenant's question is scoped to their own contracts.

## 26. AI Use Cases (V1)

| Feature | Endpoint | Fallback behavior |
|---|---|---|
| Consumption analysis | `GET /ai/analysis/consumption?buildingId&from&to&meterType` | Deterministic monthly totals, deltas, averages, trend label. |
| Anomaly detection | `GET /ai/anomalies?buildingId&period&meterType` | Ratio vs trailing-3-month average; flagged rooms + reason + `isSuggestion:true`. |
| NL read-only queries | `POST /ai/query` | Supported intents v1: `ROOM_DEBTORS`, `BUILDING_REVENUE`, `ROOM_CONSUMPTION`, `CONSUMPTION_ANOMALY`, `OCCUPANCY`. Explanation via templates when LLM down. |

- Intent catalog is explicit and whitelisted; new intents are added as new catalog entries mapped to existing application services.

## 27. Project Folder Structure

```
rental-management-system/
├── backend/
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd / .mvn/            # Maven wrapper
│   └── src/main/java/com/.../
│       ├── common/          # error envelope, Money/date VO, base entity, AccessPolicy
│       ├── security/        # JWT, refresh tokens, rate limiting, current-user
│       ├── user/            # auth + user accounts
│       ├── building/        # building, building_access
│       ├── room/            # rooms
│       ├── tenant/          # tenant identity, optional user link
│       ├── contract/        # contracts + lifecycle
│       ├── metering/        # meters, meter readings, reading corrections, eligibility
│       ├── billing/         # invoices, line items, adjustments, generation job
│       ├── payment/         # payments, allocations, debt, payment processor port
│       ├── deposit/         # deposit ledger
│       ├── maintenance/     # requests
│       ├── notification/    # inbox, events
│       ├── reporting/       # read-model queries
│       └── ai/              # ports + deterministic providers (+ LLM adapter behind flag)
│   └── src/main/resources/db/migration/    # Flyway V*.sql
├── frontend/
│   └── src/
│       ├── core/            # http, router, stores, types, money
│       └── features/{auth,buildings,rooms,tenants,contracts,metering,billing,payments,deposits,maintenance,notifications,reports,ai}/
├── docker/                  # compose: postgres (+ optional later services)
└── docs/                    # this spec, ADRs, API
```

## 28. Development Roadmap

| Phase | Scope | Definition of done |
|---|---|---|
| 0 | Foundation: repo, Docker/Postgres, Flyway, error envelope, logging, CI, health endpoint | `docker compose up` works; backend + frontend start; CI green |
| 1 | Authentication: users, JWT+refresh, BCrypt, rate limit, roles, `AccessPolicy` | Security integration tests pass |
| 2 | Building & Room: CRUD, `building_access` ownership (one owner per building) | Isolation tests pass |
| 3 | Tenant & Contract: tenant CRUD (incl. offline), optional user link, contract lifecycle, overlap constraints | Overlap/date tests green |
| 4 | Metering: meters, monotonic readings, period uniqueness, replacement, corrections | Rule tests pass |
| 5 | Billing: idempotent generation, proration, rounding, adjustments | Golden-number tests pass |
| 6 | Payment & Deposit: allocation, idempotency, debt, deposit ledger, `PaymentProcessor` port | Concurrency tests pass |
| 7 | Maintenance & Notification | Tenant workflow e2e |
| 8 | Reporting: revenue/occupancy/debt | Data-correctness checks |
| 9 | AI: ports, fallbacks, NL query flow, flag-gated LLM adapter | Degraded-mode tests pass |
| 10 | Hardening: audit polish, rate-limit tuning, backup/restore, perf, Playwright e2e | Load + security review |

Each phase ships with its tests.

## 29. Risks and Mitigations

| Risk | Mitigation |
|---|---|
| Overlap enforcement race | DB `EXCLUDE` (btree_gist) as backstop + app check + lock. Validate extension in Docker/PG16. |
| Money precision/rounding | `NUMERIC`/`BigDecimal`, string transport, golden-number unit tests. |
| Tenant/landlord data leakage | Single `AccessPolicy`, mandatory scope filters, negative security tests. |
| Contract status drift vs dates | Derived status + lazy reconcile + nightly job. |
| Double-pay / double-bill | Locks + idempotency keys + concurrency tests. |
| Period/date boundary bugs | `LocalDate`, fixed TZ, documented month-boundary semantics. |
| AI coupling creep | Ports + deterministic fallbacks + read-only rule in review checklist. |
| Offline-tenant feature gaps | Explicit: offline tenants cannot log in or receive in-app notifications; landlord acts on their behalf. |
| Payment gateway scope creep | `PaymentProcessor` port isolates V1 manual recording; gateways are a later phase with no core changes. |
| Scope creep | Locked scope list (§0); feature flags for policies (late fees, manager role). |

---

## Consistency Review

| Check | Contradiction found | Resolution |
|---|---|---|
| Tenant vs User | "TENANT role exists" vs "tenant need not have login" | Tenant and User are separate entities; `tenant.user_id` is **nullable**; login requires a linked User. Offline tenants simply have no User. Consistent. |
| One-owner vs future managers | "exactly one owner per building" vs "managers later" | V1 implements `building.owner_id` (one owner per building); adding `MANAGER` later replaces this with a `building_access` join (ADR-0007) plus one `AccessPolicy` branch. Consistent. |
| Room vs Meter vs Reading | Reading "belongs to meter" vs "needs a contract to bill" | Reading is meter-scoped (`Room → Meter → MeterReading`); contract is consulted **only** to decide billing eligibility for a period. Unique contract per room+period makes mapping unambiguous. Consistent. |
| Contract vs occupancy | Occupancy "derived" vs stored room status | `Room.status` holds only operational flags; occupied is derived from an ACTIVE contract. No stored occupancy field. Consistent. |
| Invoice vs Payment | Invoice total from line items vs `paid_amount` on invoice | `total_amount` computed from line items and validated on persist; `paid_amount` is a separately tracked, locked counter updated only by allocations. `PAID` derives from `paid_amount = total_amount`. Consistent. |
| Payment vs Deposit | "Deposit refunds as negative payments" (rejected) | Deposit uses its own `DepositTransaction` ledger; deposits never touch `payment`/`payment_allocation`/`paid_amount`. No representational overlap. Consistent. |
| Payment methods vs gateways | E-wallet in V1 vs "no gateways" | `E_WALLET` is recorded **manually** with an optional reference; no API calls. Gateway support later replaces the `PaymentProcessor` adapter only. Consistent. |
| Landlord ownership vs authorization | Ownership stored in `building.owner_id` vs `landlord_id` | All ownership checks route through `AccessPolicy`; `building.owner_id` is the single source of ownership in V1; no query bypasses it. Consistent. |
| AI vs security | "LLM explains results" vs "LLM must not touch DB" | LLM only produces/consumes JSON text (`{intent, params}` and explanations). Execution is always via validated, whitelisted intents → `AccessPolicy` → normal read services. AI has no DB/write access. Consistent. |
| DB constraints vs application rules | DB overlaps/authz vs app-level rules | DB enforces critical invariants (non-overlap, unique reading/meter+period, one active meter per room/type, global meter serial, money ≥ 0, one owner per building, CHECK statuses/window). App enforces derived/stateful rules (status derivation, allocation, tenant-overlap, authz, monotonic chain). Documented split. Consistent. |
| Role `TENANT` vs offline tenants | Tenant accounts optional | Role applies to **Users**; a User with role TENANT must be linked to a Tenant. Offline tenants have no User and thus no role — no conflict. Consistent. |
| Reporting vs AI suggestion flag | Reports showing AI numbers as authoritative | Reports always compute from stored business data only; AI outputs are returned with `isSuggestion`/`confidence` and never written back. Consistent. |

**Result: no unresolved contradictions.**