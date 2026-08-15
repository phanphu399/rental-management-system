-- Phase 4: meter readings (ADR-0008, spec sections 9/19).
-- A reading belongs to a meter (never to a room/contract directly). billing_period
-- is a YearMonth stored as the first day of the month (CHECK day = 1). Exactly one
-- reading row per (meter_id, billing_period) -> at most one FINAL reading per meter
-- per period. value/previous_value are cumulative counter snapshots, never negative.
-- reading_date must fall within the V1 window: >= billing_period and
-- <= billing_period + 2 months (easily changed later). source is limited to
-- MANUAL | IMPORTED | ESTIMATED; corrections are separate correction records.

CREATE TABLE meter_reading (
    id                  BIGSERIAL    PRIMARY KEY,
    meter_id            BIGINT       NOT NULL REFERENCES meter (id),
    reading_date        DATE         NOT NULL,
    billing_period      DATE         NOT NULL,
    value               NUMERIC(12,2) NOT NULL CHECK (value >= 0),
    previous_value      NUMERIC(12,2) NOT NULL CHECK (previous_value >= 0),
    source              VARCHAR(20)  NOT NULL CHECK (source IN ('MANUAL', 'IMPORTED', 'ESTIMATED')),
    status              VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'FINAL')),
    eligible_for_billing BOOLEAN     NOT NULL DEFAULT FALSE,
    note                VARCHAR(500),
    recorded_by         BIGINT       NOT NULL REFERENCES users (id),
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_reading_period_first_day CHECK (
        billing_period = date_trunc('month', billing_period)::date),
    CONSTRAINT ck_reading_date_window CHECK (
        reading_date >= billing_period
        AND reading_date <= (billing_period + interval '2 months')::date)
);

CREATE UNIQUE INDEX uq_reading_meter_period ON meter_reading (meter_id, billing_period);
CREATE INDEX idx_reading_meter_period ON meter_reading (meter_id, billing_period);
CREATE INDEX idx_reading_meter_status ON meter_reading (meter_id, status);
CREATE INDEX idx_reading_meter_room ON meter_reading (meter_id, reading_date);
