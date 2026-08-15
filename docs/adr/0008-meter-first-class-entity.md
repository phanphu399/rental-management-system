# ADR-0008: Meter as a First-Class Entity

Status: Accepted
Date: 2026-08-15

## Context

Phase 4 (metering) must support electricity/water meter readings, reading
validation, historical readings, reading corrections, and physical meter
replacement without destroying history. The earlier draft model attached a
reading directly to a room (`Room → MeterReading`, `UNIQUE(room_id,
meter_type, period)`). That model cannot express "the physical meter was
replaced", because replacement would either look like a decrease (monotonic
rule) or require overwriting/transferring readings between meters.

## Decision

Introduce a **physical `Meter` as a first-class entity**:

```
Room → Meter → MeterReading
```

- A room may have at most **one ACTIVE** meter per type (`ELECTRICITY`,
  `WATER`), enforced by DB partial unique indexes. Retired meters remain
  readable and are never destructively removed once readings exist.
- Meter serial numbers are globally unique.
- A reading belongs to a meter, never to a room or a contract directly. It
  stores `billingPeriod` (YearMonth = first day of the month), `value`
  (cumulative counter, `≥ 0`), a `previousValue` snapshot, `source`
  (`MANUAL | IMPORTED | ESTIMATED`), and a lifecycle (`DRAFT → FINAL`).
- Exactly one reading row per `(meter, billingPeriod)` — therefore at most one
  FINAL reading per meter per period.
- **Monotonic rule is per meter.** `value ≥ previous value` for the same
  physical meter; a decrease is rejected (`METER_READING_DECREASE`).
- **Meter replacement** is one transaction: mandatory closing reading on the
  old meter → retire the old meter (`removedAt`, `status=RETIRED`) → create a
  new ACTIVE meter → optionally record its initial reading. The new meter
  starts a new monotonic sequence; `0` is a valid first value. Readings are
  never overwritten or transferred between meters.
- Corrections are append-only `meter_reading_correction` records (original
  value, corrected value, reason, actor, timestamp); a FINAL reading is never
  silently overwritten. Corrections do not cascade into later readings.
- Billing eligibility is **derived later** (Phase 5) from the contract active
  in the reading's billing period for the room; recording is independent of
  contracts (`eligibleForBilling=false` when no contract).

## Consequences

- Correct meter-replacement semantics with fully preserved history.
- The earlier `UNIQUE(room_id, meter_type, period)` model is superseded by
  `UNIQUE(meter_id, billing_period)`; the technical specification (§5, §9,
  §19) is updated accordingly.
- Utility rates (`utility_rate`) remain out of Phase 4 scope and are a Phase 5
  billing input.
- New tables `meter`, `meter_reading`, `meter_reading_correction` (Flyway
  V9-V11); V1-V8 are unchanged.
- Tenants get read-only visibility of meter/reading history for rooms covered
  by their own contracts; all writes are LANDLORD-only behind `AccessPolicy`.
