-- Phase 7: maintenance requests (approved Phase 7 decisions; spec sections
-- 13/19). A request is room-scoped (never contract-scoped) and follows the
-- approved workflow SUBMITTED -> ASSIGNED -> IN_PROGRESS -> COMPLETED, with
-- REJECTED/CANCELLED (reason required) from any non-terminal state. completed /
-- rejected / cancelled are terminal. submitted_by_tenant_id is NULL when the
-- landlord creates the request on behalf of a tenant. assigned_to is the
-- landlord user assigned to the work. cost is optional whole VND; when
-- charge_to_tenant is true the cost must be present and is billed as an OTHER
-- invoice line via V18 (exactly-once via uq_line_item_maintenance). resolved_at
-- is the DATE on which the request reached a terminal state; the maintenance
-- cost billing rule keys off its month.

CREATE TABLE maintenance_request (
    id                    BIGSERIAL     PRIMARY KEY,
    room_id               BIGINT        NOT NULL REFERENCES room (id),
    submitted_by_tenant_id BIGINT       NULL REFERENCES tenant (id),
    category              VARCHAR(30)   NOT NULL
                          CHECK (category IN
                                 ('ELECTRICAL', 'PLUMBING', 'AIR_CONDITIONING',
                                  'APPLIANCE', 'STRUCTURAL', 'OTHER')),
    priority              VARCHAR(10)   NOT NULL
                          CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    status                VARCHAR(20)   NOT NULL DEFAULT 'SUBMITTED'
                          CHECK (status IN
                                 ('SUBMITTED', 'ASSIGNED', 'IN_PROGRESS',
                                  'COMPLETED', 'REJECTED', 'CANCELLED')),
    description           VARCHAR(2000) NOT NULL,
    assigned_to           BIGINT        NULL REFERENCES users (id),
    cost                  NUMERIC(14,2) NULL
                          CHECK (cost IS NULL OR (cost >= 0 AND cost = floor(cost))),
    charge_to_tenant      BOOLEAN       NOT NULL DEFAULT FALSE,
    status_reason         VARCHAR(500),
    resolved_at           DATE,
    created_by            BIGINT        NOT NULL REFERENCES users (id),
    version               BIGINT        NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_maint_reason CHECK (
        status NOT IN ('REJECTED', 'CANCELLED') OR status_reason IS NOT NULL),
    CONSTRAINT ck_maint_charge CHECK (
        NOT charge_to_tenant OR cost IS NOT NULL),
    CONSTRAINT ck_maint_resolved CHECK (
        status IN ('COMPLETED', 'REJECTED', 'CANCELLED') = (resolved_at IS NOT NULL))
);

CREATE INDEX idx_maint_room ON maintenance_request (room_id, created_at);
CREATE INDEX idx_maint_status ON maintenance_request (status);
CREATE INDEX idx_maint_tenant ON maintenance_request (submitted_by_tenant_id);