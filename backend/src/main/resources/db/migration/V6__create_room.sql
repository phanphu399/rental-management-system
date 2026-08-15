-- Phase 2: room (spec section 19, approved Phase 2 decisions).
-- A room belongs to exactly one building. room_code is case-insensitively
-- unique PER BUILDING for live rows; the same code may repeat in different
-- buildings. Soft-deleted rows stay physically present for future FK
-- integrity (contracts will reference room ids in Phase 3) but their codes
-- become reusable. Room status stores operational flags only
-- (ACTIVE|MAINTENANCE|RETIRED); occupancy is NEVER stored here -- it is
-- derived from an active Contract in Phase 3.

CREATE TABLE room (
    id              BIGSERIAL    PRIMARY KEY,
    building_id     BIGINT       NOT NULL REFERENCES building (id),
    room_code       VARCHAR(50)  NOT NULL,
    floor           INT          NOT NULL CHECK (floor BETWEEN 0 AND 200),
    room_type       VARCHAR(30)  NOT NULL
                    CHECK (room_type IN ('BEDROOM', 'STUDIO', 'APARTMENT', 'OFFICE', 'OTHER')),
    area            NUMERIC(10,2) CHECK (area IS NULL OR area > 0),
    base_price      NUMERIC(14,2) NOT NULL CHECK (base_price >= 0),
    has_water       BOOLEAN      NOT NULL DEFAULT FALSE,
    has_electricity BOOLEAN      NOT NULL DEFAULT FALSE,
    has_internet    BOOLEAN      NOT NULL DEFAULT FALSE,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE', 'MAINTENANCE', 'RETIRED')),
    deleted_at      TIMESTAMPTZ,
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_room_code_per_building
    ON room (building_id, LOWER(room_code)) WHERE deleted_at IS NULL;

CREATE INDEX idx_room_building ON room (building_id, deleted_at);
