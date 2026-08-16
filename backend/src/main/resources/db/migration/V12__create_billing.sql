-- Phase 5: billing (approved Phase 5 decisions; spec sections 10/19 refined).
-- Money is NUMERIC(14,2); line amounts are whole VND after the per-line
-- rounding to the nearest 1,000 VND (raw_amount preserves the exact pre-round
-- value; subtotal = SUM(raw_amount), total = SUM(amount)). Invoice status is
-- limited to DRAFT/ISSUED/CANCELLED in V1; payment-driven statuses
-- (PAID/PARTIALLY_PAID) are Phase 6 and will widen this CHECK via migration.
-- The partial unique index uq_invoice_contract_period is BOTH the idempotency
-- backstop (one non-cancelled invoice per contract/period) and the correction
-- mechanism (a cancelled invoice frees the slot for a replacement, which the
-- application links via invoice_adjustment).

CREATE TABLE utility_rate (
    id             BIGSERIAL     PRIMARY KEY,
    building_id    BIGINT        NOT NULL REFERENCES building (id),
    meter_type     VARCHAR(20)   NOT NULL CHECK (meter_type IN ('ELECTRICITY', 'WATER')),
    rate           NUMERIC(14,2) NOT NULL CHECK (rate >= 0),
    effective_from DATE          NOT NULL,
    created_by     BIGINT        NOT NULL REFERENCES users (id),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_rate_effective_first_day CHECK (
        effective_from = date_trunc('month', effective_from)::date),
    CONSTRAINT uq_rate_building_type_from UNIQUE (building_id, meter_type, effective_from)
);

CREATE INDEX idx_utility_rate_building_type
    ON utility_rate (building_id, meter_type, effective_from);

CREATE TABLE invoice (
    id                  BIGSERIAL     PRIMARY KEY,
    contract_id         BIGINT        NOT NULL REFERENCES contract (id),
    room_id             BIGINT        NOT NULL REFERENCES room (id),
    billing_period      DATE          NOT NULL,
    issue_date          DATE          NOT NULL,
    due_date            DATE          NOT NULL,
    status              VARCHAR(20)   NOT NULL DEFAULT 'DRAFT'
                        CHECK (status IN ('DRAFT', 'ISSUED', 'CANCELLED')),
    subtotal            NUMERIC(14,2) NOT NULL CHECK (subtotal >= 0),
    total               NUMERIC(14,2) NOT NULL CHECK (total >= 0),
    finalized_at        TIMESTAMPTZ,
    cancelled_at        TIMESTAMPTZ,
    cancellation_reason VARCHAR(500),
    created_by          BIGINT        NOT NULL REFERENCES users (id),
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_invoice_period_first_day CHECK (
        billing_period = date_trunc('month', billing_period)::date),
    CONSTRAINT ck_invoice_due_after_issue CHECK (due_date >= issue_date)
);

-- One non-cancelled invoice per contract/period (idempotency + replacement).
CREATE UNIQUE INDEX uq_invoice_contract_period
    ON invoice (contract_id, billing_period) WHERE status <> 'CANCELLED';

CREATE INDEX idx_invoice_period_status ON invoice (billing_period, status);
CREATE INDEX idx_invoice_room ON invoice (room_id, billing_period);
CREATE INDEX idx_invoice_contract ON invoice (contract_id);

CREATE TABLE invoice_line_item (
    id                      BIGSERIAL     PRIMARY KEY,
    invoice_id              BIGINT        NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    line_type               VARCHAR(20)   NOT NULL
                            CHECK (line_type IN
                                   ('RENT', 'ELECTRICITY', 'WATER', 'INTERNET', 'OTHER', 'LATE_FEE')),
    description             VARCHAR(255),
    quantity                NUMERIC(14,2) CHECK (quantity IS NULL OR quantity >= 0),
    unit                    VARCHAR(30),
    unit_price              NUMERIC(14,2) CHECK (unit_price IS NULL OR unit_price >= 0),
    raw_amount              NUMERIC(14,2) CHECK (raw_amount IS NULL OR raw_amount >= 0),
    amount                  NUMERIC(14,2) NOT NULL CHECK (amount >= 0),
    source_meter_reading_id BIGINT        REFERENCES meter_reading (id),
    source_utility_rate_id  BIGINT        REFERENCES utility_rate (id),
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_line_item_invoice ON invoice_line_item (invoice_id);
CREATE INDEX idx_line_item_reading ON invoice_line_item (source_meter_reading_id);

CREATE TABLE invoice_adjustment (
    id                     BIGSERIAL    PRIMARY KEY,
    original_invoice_id    BIGINT       NOT NULL REFERENCES invoice (id),
    replacement_invoice_id BIGINT       REFERENCES invoice (id),
    reason                 VARCHAR(500) NOT NULL,
    created_by             BIGINT       NOT NULL REFERENCES users (id),
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_invoice_adjustment_original ON invoice_adjustment (original_invoice_id);
