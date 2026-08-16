-- Phase 7: link invoice line items to the maintenance request that produced
-- them (spec section 13: a completed charge_to_tenant maintenance cost becomes
-- an OTHER line item on the next eligible invoice). This is a NEW migration
-- (V18); V12 is untouched. source_maintenance_request_id mirrors the existing
-- source_meter_reading_id / source_utility_rate_id snapshot pattern.
--
-- The partial unique index uq_line_item_maintenance guarantees exactly-once
-- billing: no maintenance cost can ever appear on two invoice lines, under
-- concurrent invoice generation or regeneration, because the database rejects
-- the second row. The composer and the maintenance-complete reconcile path both
-- rely on it.

ALTER TABLE invoice_line_item
    ADD COLUMN source_maintenance_request_id BIGINT NULL
    REFERENCES maintenance_request (id);

CREATE UNIQUE INDEX uq_line_item_maintenance
    ON invoice_line_item (source_maintenance_request_id)
    WHERE source_maintenance_request_id IS NOT NULL;

CREATE INDEX idx_line_item_maintenance
    ON invoice_line_item (source_maintenance_request_id);