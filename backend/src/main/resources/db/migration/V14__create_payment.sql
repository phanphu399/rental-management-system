-- Phase 6: payments and allocations (approved Phase 6 decisions; spec sections
-- 11/19 refined). A payment is contract-scoped, fully allocated (no unallocated
-- remainder), and idempotent per (created_by, idempotency_key). PaymentStatus is
-- intentionally minimal (RECORDED/REVERSED): gateway states (PENDING/SUCCESS/
-- FAILED) are a later phase behind the PaymentProcessor port. Money is whole VND
-- (CHECK amount = floor(amount)), consistent with billing's whole-VND invariant.
-- idempotency_key is nullable so a future non-idempotent recording context is
-- expressible; the partial unique index enforces uniqueness only when present.
-- payment_allocation is an immutable audit ledger (never deleted, even on
-- reversal); the LIVE effect is tracked by invoice.paid_amount (V15).

CREATE TABLE payment (
    id               BIGSERIAL     PRIMARY KEY,
    contract_id      BIGINT        NOT NULL REFERENCES contract (id),
    created_by       BIGINT        NOT NULL REFERENCES users (id),
    amount           NUMERIC(14,2) NOT NULL
                     CHECK (amount > 0 AND amount = floor(amount)),
    method           VARCHAR(20)   NOT NULL
                     CHECK (method IN ('CASH', 'BANK_TRANSFER', 'E_WALLET')),
    status           VARCHAR(20)   NOT NULL DEFAULT 'RECORDED'
                     CHECK (status IN ('RECORDED', 'REVERSED')),
    reference        VARCHAR(255),
    notes            VARCHAR(500),
    payment_date     DATE          NOT NULL,
    idempotency_key  UUID,
    reversed_at      TIMESTAMPTZ,
    reversal_reason  VARCHAR(500),
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_payment_reversal CHECK (
        (status = 'REVERSED') = (reversed_at IS NOT NULL AND reversal_reason IS NOT NULL))
);

CREATE UNIQUE INDEX uq_payment_idempotency
    ON payment (created_by, idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE INDEX idx_payment_contract ON payment (contract_id, payment_date);
CREATE INDEX idx_payment_created_by ON payment (created_by);

CREATE TABLE payment_allocation (
    id           BIGSERIAL     PRIMARY KEY,
    payment_id   BIGINT        NOT NULL REFERENCES payment (id),
    invoice_id   BIGINT        NOT NULL REFERENCES invoice (id),
    amount       NUMERIC(14,2) NOT NULL
                 CHECK (amount > 0 AND amount = floor(amount)),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_payment_allocation_pair UNIQUE (payment_id, invoice_id)
);

CREATE INDEX idx_allocation_invoice ON payment_allocation (invoice_id);
CREATE INDEX idx_allocation_payment ON payment_allocation (payment_id);