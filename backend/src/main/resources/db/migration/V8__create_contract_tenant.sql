-- Phase 3: contract <-> tenant join (approved Phase 3 decisions).
-- occupied_range mirrors contract.occupied_range (half-open, inclusive calendar
-- day model) and is maintained by the application inside the same transaction
-- as any contract range/status change; ContractService keeps it in sync with a
-- single UPDATE ... FROM contract. The tenant-overlap EXCLUDE gives
-- database-level protection against a tenant holding two contracts whose
-- occupied periods overlap, even across rooms. uq_contract_tenant_pair
-- (PK-equivalent) rejects a tenant twice in one contract; the partial unique
-- index allows at most one lead tenant per contract.

CREATE TABLE contract_tenant (
    id             BIGSERIAL   PRIMARY KEY,
    contract_id    BIGINT      NOT NULL REFERENCES contract (id) ON DELETE CASCADE,
    tenant_id      BIGINT      NOT NULL REFERENCES tenant (id),
    is_lead        BOOLEAN     NOT NULL DEFAULT FALSE,
    occupied_range daterange   NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_contract_tenant_pair UNIQUE (contract_id, tenant_id),
    CONSTRAINT ex_contract_tenant_no_overlap
        EXCLUDE USING gist (tenant_id WITH =, occupied_range WITH &&)
);

CREATE UNIQUE INDEX uq_contract_tenant_one_lead
    ON contract_tenant (contract_id) WHERE is_lead;

CREATE INDEX idx_contract_tenant_tenant ON contract_tenant (tenant_id);
