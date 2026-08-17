# Load Review — Phase 10

Phase 10 performed a **bounded, non-destructive** load review of representative
read endpoints against a locally-running backend, then measured latency
percentiles. The review is **explicitly not a capacity test**: it does not
saturate the server, does not scale concurrency, and it **never asserts on
latency** — CI runs only correctness tests (see `.github/workflows/ci.yml`); no
latency threshold is enforced anywhere.

## Methodology

The harness is `tools/load-review/run.mjs`:

```bash
# Requires a running backend (default http://localhost:8080) and the
# bootstrap landlord credentials.
node tools/load-review/run.mjs
```

Env knobs (all optional): `BASE`, `EMAIL`, `PASSWORD`, `BUILDINGS`, `ROOMS`,
`ITERATIONS`, `WARMUP`. Defaults: 5 buildings, 6 rooms each, 150 measured
requests + 5 warm-up requests per endpoint.

The run:

1. **Logs in** as the bootstrap landlord.
2. **Seeds** uniquely-tagged data through the public API only (see below).
3. **Measures** each read endpoint serially: warm-up, then `ITERATIONS` requests
   with per-request `process.hrtime` timing; p50/p95/p99/max/mean are computed
   from the sorted samples.
4. **Prints** a JSON report (`{ environment, seed, results[] }`) to stdout.

It is non-destructive: buildings are created with a `lr-<timestamp><rand>`
prefix so they are identifiable and removable, and no production-like data is
touched.

## Seed / data shape

| Item | Value |
|---|---|
| Buildings | 5 (`lr-*` tag) |
| Rooms per building | 6 |
| Tenants | 1 per room |
| Contracts | 30 (1 per room, lead tenant, current period) |
| Invoices | 1 per contract, generated + issued for the current billing period |
| Payments | ~half the contracts paid (via `Idempotency-Key`) |
| Seed path | public API only (`POST /buildings`, `/rooms`, `/tenants`, `/contracts`, `/invoices/generate`, `/invoices/{id}/issue`, `/payments`) |

## Endpoints measured

| # | Endpoint (as measured) |
|---|---|
| 1 | `GET /buildings?page=0&size=20` |
| 2 | `GET /buildings?page=0&size=100` |
| 3 | `GET /buildings/{id}/rooms` |
| 4 | `GET /invoices?page=0&size=100` |
| 5 | `GET /invoices?billingPeriod=…&buildingId=…&page=0&size=100` (filtered) |
| 6 | `GET /debt` |
| 7 | `GET /invoices/{id}` |
| 8 | `GET /reports/revenue?from=…&to=…&size=20` |
| 9 | `GET /reports/debt?size=100` |

## Results

The harness emits `p50Ms`, `p95Ms`, `p99Ms`, `maxMs`, `meanMs`, and `errors`
per endpoint in its JSON report. Results are generated on demand by
`tools/load-review/run.mjs`; they are environment- and data-dependent and are
not asserted by CI, so no percentile table is reproduced here.

## Finding: filtered-invoice list returns 500 (P1)

During the review, the **filtered** invoice list
(`GET /invoices?billingPeriod=…&buildingId=…`) returned **HTTP 500** with
SQLState `42P18` ("could not determine data type of parameter") on every
request, while the unfiltered list (`GET /invoices?page=0&size=100`) returned
200. The plain list had been measured fine; the filtered query failed.

**Root cause:** the `billing_period` column is a `DATE`, and the JPQL
`(:period IS NULL OR i.billingPeriod = :period)` emitted an **untyped** `? IS NULL`
predicate. Postgres could not infer the parameter type, so the query failed at
bind time. The numeric filters already typed their parameters
(`CAST(:buildingId AS long)`); the date filter did not.

**Fix (`InvoiceRepository`):** every query body that accepts a billing-period
filter now uses `CAST(:period AS date)`, both in the list and count variants for
the owner and tenant queries (4 query bodies total):

```java
CAST(:period AS date) IS NULL OR i.billingPeriod = :period
```

**Regression test:** `BillingAuthorizationIntegrationTest.invoiceListFilteredByBillingPeriodAndBuildingIsTyped`
asserts `GET /api/v1/invoices?billingPeriod=2026-08&buildingId=…` returns 200
with the expected content.

## Latency assertion policy

**No CI-blocking latency assertion was introduced.** The load harness measures
and reports percentiles but deliberately never fails the build on a latency
number; the CI workflow runs backend/frontend correctness tests and Playwright
e2e only. Load goals should be defined separately (SLOs, target throughput)
before any threshold is enforced.