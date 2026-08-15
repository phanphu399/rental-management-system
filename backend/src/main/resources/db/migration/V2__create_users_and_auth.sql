-- Phase 1: users, refresh tokens, login attempts (spec section 19, ADR-0004).
-- Emails are normalized to lowercase at the application layer; the functional
-- unique index guarantees case-insensitive uniqueness regardless.

CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('LANDLORD', 'TENANT')),
    status        VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'DISABLED')),
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_users_email_lower ON users (LOWER(email));

-- Refresh tokens are stored ONLY as a SHA-256 hash of the opaque random value.
CREATE TABLE refresh_tokens (
    id         BIGSERIAL    PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id),
    token_hash CHAR(64)     NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT ck_refresh_tokens_expiry CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_tokens_user_active ON refresh_tokens (user_id) WHERE revoked_at IS NULL;
CREATE INDEX idx_refresh_tokens_user_all ON refresh_tokens (user_id);

-- DB-backed brute-force protection: sliding-window failure tracking (spec 19).
CREATE TABLE login_attempt (
    id           BIGSERIAL    PRIMARY KEY,
    email        VARCHAR(255) NOT NULL,
    success      BOOLEAN      NOT NULL,
    attempted_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_login_attempt_email_time ON login_attempt (email, attempted_at);
CREATE INDEX idx_login_attempt_time ON login_attempt (attempted_at);
