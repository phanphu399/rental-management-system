-- Phase 3: rental contracts (approved Phase 3 decisions; spec section 19 refined).
-- Calendar-day model: a contract occupies a room from start_date through
-- effective_end inclusive, where effective_end = terminated_date for TERMINATED
-- contracts else end_date. occupied_range is a STORED generated column
-- expressing [start_date, effective_end + 1) as a half-open daterange so the
-- room-overlap EXCLUDE constraint is exact on calendar days. When a contract is
-- terminated, occupied_range shrinks to the actual termination date, which lets
-- a later contract begin the day after termination without losing history.
-- btree_gist (V1) provides the `=` operator for room_id in the EXCLUDE.

CREATE TABLE contract (
    id                 BIGSERIAL     PRIMARY KEY,
    room_id            BIGINT        NOT NULL REFERENCES room (id),
    start_date         DATE          NOT NULL,
    end_date           DATE          NOT NULL,
    rent_amount        NUMERIC(14,2) NOT NULL CHECK (rent_amount >= 0),
    agreed_deposit     NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (agreed_deposit >= 0),
    payment_day        INT           NOT NULL CHECK (payment_day BETWEEN 1 AND 31),
    status             VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE'
                       CHECK (status IN ('ACTIVE', 'EXPIRED', 'TERMINATED')),
    terminated_date    DATE,
    termination_reason VARCHAR(500),
    created_by         BIGINT        NOT NULL REFERENCES users (id),
    occupied_range     daterange GENERATED ALWAYS AS (
                           daterange(start_date, COALESCE(terminated_date, end_date) + 1)
                       ) STORED,
    version            BIGINT        NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_contract_dates CHECK (start_date <= end_date),
    CONSTRAINT ck_contract_termination CHECK (
        status <> 'TERMINATED'
        OR (terminated_date IS NOT NULL AND termination_reason IS NOT NULL)),
    CONSTRAINT ex_contract_room_no_overlap
        EXCLUDE USING gist (room_id WITH =, occupied_range WITH &&)
);

CREATE INDEX idx_contract_room ON contract (room_id);
CREATE INDEX idx_contract_dates ON contract (start_date, end_date);
CREATE INDEX idx_contract_created_by ON contract (created_by);
