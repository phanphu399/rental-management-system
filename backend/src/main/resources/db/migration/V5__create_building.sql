-- Phase 2: building (spec section 19, approved Phase 2 decisions).
-- V1 ownership model: a building has exactly one owner via owner_id FK to
-- users. No building_access table in V1 (property-manager delegation is a
-- later phase; ADR-0007 stays valid for that future design).
-- Building names are case-insensitively unique PER OWNER at the database
-- level; cross-landlord duplicates are allowed. The functional unique index
-- covers only live (non-soft-deleted) rows so a name is reusable after delete.

CREATE TABLE building (
    id            BIGSERIAL    PRIMARY KEY,
    owner_id      BIGINT       NOT NULL REFERENCES users (id),
    name          VARCHAR(255) NOT NULL,
    address_line1 VARCHAR(255) NOT NULL,
    ward          VARCHAR(100) NOT NULL,
    district      VARCHAR(100) NOT NULL,
    city          VARCHAR(100) NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'RETIRED')),
    deleted_at    TIMESTAMPTZ,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_building_name_per_owner
    ON building (owner_id, LOWER(name)) WHERE deleted_at IS NULL;

CREATE INDEX idx_building_owner ON building (owner_id, deleted_at);
