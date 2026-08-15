-- Phase 4: meters (ADR-0008, spec sections 9/19).
-- A physical meter is a first-class entity attached to a room. A room may hold
-- at most one ACTIVE meter per type (partial unique indexes); retired meters
-- stay readable and are never destructively removed once readings exist.
-- serial_number is normalized (trimmed, uppercased) by the application and is
-- globally unique. created_by is always set server-side from the principal.

CREATE TABLE meter (
    id            BIGSERIAL    PRIMARY KEY,
    room_id       BIGINT       NOT NULL REFERENCES room (id),
    meter_type    VARCHAR(20)  NOT NULL CHECK (meter_type IN ('ELECTRICITY', 'WATER')),
    serial_number VARCHAR(100) NOT NULL,
    installed_at  DATE         NOT NULL,
    removed_at    DATE,
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'RETIRED')),
    created_by    BIGINT       NOT NULL REFERENCES users (id),
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_meter_status_removed CHECK (
        (status = 'ACTIVE' AND removed_at IS NULL)
        OR (status = 'RETIRED' AND removed_at IS NOT NULL)),
    CONSTRAINT ck_meter_removed_after_install CHECK (
        removed_at IS NULL OR removed_at >= installed_at)
);

CREATE UNIQUE INDEX uq_meter_serial ON meter (serial_number);
CREATE UNIQUE INDEX uq_meter_active_electricity ON meter (room_id)
    WHERE meter_type = 'ELECTRICITY' AND status = 'ACTIVE';
CREATE UNIQUE INDEX uq_meter_active_water ON meter (room_id)
    WHERE meter_type = 'WATER' AND status = 'ACTIVE';

CREATE INDEX idx_meter_room ON meter (room_id);
CREATE INDEX idx_meter_room_type ON meter (room_id, meter_type);
CREATE INDEX idx_meter_status ON meter (status);
