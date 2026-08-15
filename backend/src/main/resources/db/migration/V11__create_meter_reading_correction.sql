-- Phase 4: meter reading corrections (ADR-0008, spec sections 9/19).
-- Append-only correction ledger: the original value is preserved forever so a
-- FINAL reading is never silently overwritten. The chain is read in created_at
-- (id) order; meter_reading.value always holds the latest corrected value.

CREATE TABLE meter_reading_correction (
    id              BIGSERIAL    PRIMARY KEY,
    reading_id      BIGINT       NOT NULL REFERENCES meter_reading (id),
    original_value  NUMERIC(12,2) NOT NULL CHECK (original_value >= 0),
    corrected_value NUMERIC(12,2) NOT NULL CHECK (corrected_value >= 0),
    reason          VARCHAR(500) NOT NULL,
    corrected_by    BIGINT       NOT NULL REFERENCES users (id),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_reading_correction_reading ON meter_reading_correction (reading_id);
