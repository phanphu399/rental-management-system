package com.rental.billing.domain;

/**
 * Invoice line-item types (spec section 5/19). RENT/ELECTRICITY/WATER are
 * auto-generated and recalculated by regenerate; INTERNET/OTHER are manual
 * DRAFT-only lines; LATE_FEE is a reserved type that is neither auto-generated
 * nor creatable in Phase 5 (Phase 6 introduces late-fee automation).
 */
public enum InvoiceLineType {
    RENT, ELECTRICITY, WATER, INTERNET, OTHER, LATE_FEE
}
