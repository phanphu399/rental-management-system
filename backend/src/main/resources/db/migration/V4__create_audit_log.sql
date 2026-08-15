-- Phase 1: audit log (spec section 19/23). Snapshots before/after as JSONB.
-- Raw passwords, refresh tokens, JWTs and CCCD are NEVER written here.

CREATE TABLE audit_log (
    id            BIGSERIAL    PRIMARY KEY,
    actor_user_id BIGINT       REFERENCES users (id),
    action        VARCHAR(100) NOT NULL,
    entity_type   VARCHAR(100) NOT NULL,
    entity_id     BIGINT,
    before_data   JSONB,
    after_data    JSONB,
    request_id    UUID,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_log_actor ON audit_log (actor_user_id);
CREATE INDEX idx_audit_log_entity ON audit_log (entity_type, entity_id);
CREATE INDEX idx_audit_log_created ON audit_log (created_at);
