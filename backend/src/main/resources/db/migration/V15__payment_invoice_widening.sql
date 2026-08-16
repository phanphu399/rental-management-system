-- Phase 6: widen invoice payment state and add the paid_amount counter
-- (approved Phase 6 decisions; spec sections 10/19). Phase 5 kept status to
-- DRAFT/ISSUED/CANCELLED with the note that payment-driven statuses would widen
-- this CHECK in Phase 6. paid_amount is a locked counter maintained atomically
-- by payment allocations; debt is derived as total - paid_amount, never stored.
--
-- Invariant CHECKs are deliberately one-directional where Phase 5 permits
-- zero-total invoices (total >= 0). The strict biconditional
--   (status = 'PAID') = (paid_amount = total)
-- would reject an ISSUED zero-total invoice (0 = 0 trivially true), so instead:
--   - (status IN (PARTIALLY_PAID, PAID)) = (paid_amount > 0)  -- paid iff > 0
--   - status <> 'PAID' OR paid_amount = total                  -- PAID implies full
-- Cancellation of an invoice with live allocations is blocked at the
-- application layer (InvoiceCancelGuard); ck_invoice_paid_status is the DB
-- backstop that CANCELLED rows can never carry paid_amount > 0.

ALTER TABLE invoice ADD COLUMN paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0;

ALTER TABLE invoice DROP CONSTRAINT IF EXISTS invoice_status_check;
ALTER TABLE invoice ADD CONSTRAINT ck_invoice_status
    CHECK (status IN ('DRAFT', 'ISSUED', 'PARTIALLY_PAID', 'PAID', 'CANCELLED'));

ALTER TABLE invoice ADD CONSTRAINT ck_invoice_paid_not_negative   CHECK (paid_amount >= 0);
ALTER TABLE invoice ADD CONSTRAINT ck_invoice_paid_not_over_total CHECK (paid_amount <= total);
ALTER TABLE invoice ADD CONSTRAINT ck_invoice_paid_status
    CHECK ((status IN ('PARTIALLY_PAID', 'PAID')) = (paid_amount > 0));
ALTER TABLE invoice ADD CONSTRAINT ck_invoice_paid_implies_total
    CHECK (status <> 'PAID' OR paid_amount = total);

CREATE INDEX idx_invoice_payment_state ON invoice (contract_id, status, due_date);