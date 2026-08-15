-- Phase 1: tenant identity records (spec section 19, ADR-0005).
-- Tenant is a business/identity record; login is optional via a nullable
-- link to a User account (user_id). created_by is always set server-side from
-- the authenticated LANDLORD and is the Phase 1 ownership key.
-- id_number (CCCD) is deliberately omitted until the encryption-at-rest phase
-- (approved Phase 1 decision R7/D7).

CREATE TABLE tenant (
    id         BIGSERIAL    PRIMARY KEY,
    full_name  VARCHAR(255) NOT NULL,
    dob        DATE,
    phone      VARCHAR(20),
    email      VARCHAR(255),
    user_id    BIGINT       REFERENCES users (id),
    created_by BIGINT       NOT NULL REFERENCES users (id),
    version    BIGINT       NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_tenant_user ON tenant (user_id);
CREATE INDEX idx_tenant_created_by ON tenant (created_by);
