-- Phase 7: in-app notifications (approved Phase 7 decisions; spec sections
-- 5/19/31, ADR-0005). Notifications are delivered ONLY to users: a tenant with
-- a linked User account receives them; an offline tenant (no User) receives
-- none. recipient_user_id is therefore NOT NULL (the inbox); recipient_tenant_id
-- is a nullable provenance reference for tenant-scoped notifications.
-- Notifications are created in the same transaction as the business action
-- (invoice issued, payment recorded, maintenance status change) and are
-- append-only; the only mutation is read_at. read_at is null until marked read;
-- marking read is idempotent.

CREATE TABLE notification (
    id                  BIGSERIAL     PRIMARY KEY,
    recipient_user_id   BIGINT        NOT NULL REFERENCES users (id),
    recipient_tenant_id BIGINT        NULL REFERENCES tenant (id),
    type                VARCHAR(30)   NOT NULL
                        CHECK (type IN ('INVOICE_ISSUED', 'PAYMENT_RECEIVED',
                                        'MAINTENANCE_STATUS')),
    title               VARCHAR(200)  NOT NULL,
    body                VARCHAR(1000) NOT NULL,
    ref_type            VARCHAR(30)   NOT NULL,
    ref_id              BIGINT        NOT NULL,
    read_at             TIMESTAMPTZ,
    version             BIGINT        NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_notification_recipient CHECK (recipient_user_id IS NOT NULL)
);

CREATE INDEX idx_notification_user
    ON notification (recipient_user_id, read_at, created_at DESC);
CREATE INDEX idx_notification_ref ON notification (ref_type, ref_id);