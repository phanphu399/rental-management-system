# Security Review — Phase 10

Phase 10 reviewed the security posture against the threat model in
`docs/technical-design.md` §15 and recorded the findings fixed and deferred
during hardening. This document records what was checked, what was fixed, and
what is intentionally not addressed in Phase 10. It does **not** introduce new
requirements beyond the approved technical specification.

## 1. Threat-model-to-control mapping

| §15 Threat | Control(s) in code | Verification |
|---|---|---|
| IDOR/BOLA | `AccessPolicy` (single seam): `assertBuildingAccess`, `assertTenantVisible`, `assertContractVisibleForTenant`, `assertReadingVisibleForTenant`, `assertInvoiceManage`, `assertPaymentManage/Visible`, `assertMaintenanceManage/Visible`, `assertReportManage`. Identity always from the authenticated principal, never client IDs. | `TenantIsolationIntegrationTest` (10 tests), `BillingAuthorizationIntegrationTest`, `MeteringAuthorizationIntegrationTest`, `AccessPolicyTest`; role guard on the frontend router. |
| Cross-tenant leakage | Ownership filters on every query (`building.owner_id == caller`, tenant scoping via contracts the user is a party to); rooms/meters/invoices/payments/reports authorize through room → building → owner. | Same integration suites; tenant list/count queries for invoices are separately scoped. |
| Token theft/replay | Short-lived JWT access tokens (~15 min); **rotating refresh token** hashed at rest (`RefreshTokenHasher`) and revocable on logout/password change (`RefreshTokenRevoker`); refresh cookie is `HttpOnly` + `SameSite=Strict` with restricted path and `Secure` in production (`RefreshCookieManager`). | `RefreshTokenHasherTest`, `RefreshCookieManagerTest`, `AuthIntegrationTest` (13 tests), Playwright sign-in/sign-out flow. |
| SQL injection | JPA/Spring Data parameterized queries only; no string-concatenated SQL. | No raw SQL in the codebase; typed parameters (`CAST(...)`) for filter predicates. |
| XSS | Vue auto-escaping; no `v-html` on user data. | Frontend review; money/user text rendered as text only. |
| CSRF | Bearer-token auth for normal APIs (no cookies → no CSRF there). Cookie-driven `/auth/refresh` and `/auth/logout` are protected by **double-submit cookie** CSRF (`CookieCsrfTokenRepository.withHttpOnlyFalse`; `XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header; strict CORS origin allow-list, `withCredentials` only on the frontend origin). | `SecurityConfig`; frontend CSRF bootstrap + header injection; Playwright login/logout e2e. |
| Credential breach | BCrypt (strength 12); login rate limiting + lockout (DB-backed, rolling 15-min window, 5 failures, cleared on success); lazy 30-day retention cleanup on the write path; no secrets in logs. | `LoginAttemptService`, `LockoutProperties`, `LoginAttemptRetentionIntegrationTest`, `LockoutTuningIntegrationTest`. |
| Money double-spend | Locks + idempotency + transactional allocation; `Idempotency-Key` on payments; derived outstanding. | `PaymentFlowIntegrationTest` (payments, idempotency). |
| PII (CCCD) | No national-ID handling in API DTOs; user/tenant display data only; PII not logged. | Audit log stores entity references, not PII. |
| Log injection / over-logging | Structured JSON logging (`logback-spring.xml`); user-controlled fields are data, not format strings. | Code review; audit log records structured fields. |
| AI prompt injection | LLM output treated as a suggestion only; structured-intent extraction; backend validation; never executes SQL from model output. | `AiQueryServiceTest`, `HeuristicAnomalyDetectorTest`. |

## 2. Findings fixed in Phase 10

| ID | Severity | Finding | Fix |
|---|---|---|---|
| L1 | P1 | Filtered invoice list 500 (SQLState `42P18`, untyped date parameter). | `CAST(:period AS date)` in all 4 query bodies in `InvoiceRepository`. Regression test added. See `docs/load-review.md`. |
| F1 | P1 | Frontend never bootstrapped the CSRF token, so cookie-driven refresh/logout would fail the double-submit check. | `ensureCsrfToken()` (GET `/auth/csrf`, cached, cookie fallback) + `X-XSRF-TOKEN` header on `/auth/refresh` and `/auth/logout` + `withCredentials: true` in `frontend/src/core/http/api.ts`. |
| F2 | P2 | Stale local-storage refresh-token plumbing remained from an earlier design, contradicting ADR-0004 (cookie-only). | Removed `getRefreshToken`/refresh-token storage; `logout()` no longer sends a token body; `AuthSession` no longer carries `refreshToken`. |
| F3 | P1 | Room edit route `/rooms/:id/edit` produced `/buildings/NaN/rooms` on save/cancel because the route has no `buildingId` param. | `RoomFormView` derives `buildingId` from the loaded room (`room.buildingId`). |
| F4 | P1 | On a hard reload the router treated an authenticated-but-not-yet-loaded session as authorized, skipping role checks. | Router guard now awaits `auth.fetchMe()` when authenticated without a loaded user, then applies role checks; failure redirects to login. |
| M1 | P2 | A landlord could attribute a maintenance request to a tenant with no relationship to the room/contract. | Landlord-supplied `submittedByTenantId` validated via `ContractTenantRepository.existsByRoomIdAndTenantId`; throws `TenantNotInContractException` (409) when unrelated. A tenant whose contract has ended (or a tenant with no ACTIVE contract covering today) is rejected with `NoActiveContractException` (409 `NO_ACTIVE_CONTRACT`), both for tenant self-service and landlord-attributed requests. |

## 3. Remaining P3 / deferred items

These were reviewed and deliberately **not** addressed in Phase 10. They are
either out of hardening scope or tracked as separate work; none block
correctness or the security controls above.

| Item | Status | Reference |
|---|---|---|
| Deposit ledger (`deposit_transaction`, deposit lifecycle/endpoints) | Deferred — not part of Phase 10 | `docs/adr/0012-deposit-ledger-deferred.md` |
| Scheduled jobs (contract reconcile, invoice generation, overdue reconcile) | Deferred — derived state makes them unnecessary today | `docs/adr/0013-scheduled-jobs-deferred.md` |
| `building_access` table (multi-owner buildings) | Not introduced — V1 model is `currentUser.id == building.owner_id` | `AccessPolicy` javadoc; ADR-0007 |
| Additional lower-severity (P3) polish | Reviewed; no security-relevant action taken in Phase 10 | This document |

## 4. Fixed vs. accepted/deferred — summary

**Fixed (Phase 10):** L1, F1, F2, F3, F4, M1 — six findings, all closed with
regression coverage (backend integration tests + frontend unit tests +
Playwright e2e).

**Accepted/deferred (not fixed):** the items in §3. Deferral is a scope
decision recorded in the ADRs, not a security regression: the approved V1
threat-model controls (§1) are implemented and tested.

## 5. Scope note

This review introduced **no new requirements**. Every mapped control above is
already implemented per the approved `technical-design.md`; the findings §2
are defects in that implementation, fixed in place.