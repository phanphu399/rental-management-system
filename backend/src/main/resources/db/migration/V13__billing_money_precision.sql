-- Phase 5 money-precision correction (spec section 10, approved decisions).
-- raw_amount must preserve the exact pre-round value (BillingRules uses an
-- intermediate scale of 6) so the documented invariants subtotal = SUM(raw_amount)
-- and the audit of the 1,000-VND rounding step hold exactly in the database.
-- unit_price (rent raw/days at scale 6) and quantity (metered consumption) can
-- be fractional too. amount and total remain whole VND (scale 2 is ample);
-- utility_rate.rate is unchanged (configured whole-VND rates).

ALTER TABLE invoice
    ALTER COLUMN subtotal TYPE NUMERIC(18,6);

ALTER TABLE invoice_line_item
    ALTER COLUMN quantity TYPE NUMERIC(18,6),
    ALTER COLUMN unit_price TYPE NUMERIC(18,6),
    ALTER COLUMN raw_amount TYPE NUMERIC(18,6);
