package com.rental.payment.domain;

import java.math.BigDecimal;

/**
 * Money rules for payments (approved Phase 6 decisions, spec section 10).
 * Payments are whole VND (consistent with billing's whole-VND invariant):
 * fractional amounts are rejected, not silently rounded.
 */
public final class PaymentRules {

    private PaymentRules() {
    }

    /** Amount must be positive and an integer number of VND. */
    public static boolean isValidWholeVndAmount(BigDecimal value) {
        return value != null && value.signum() > 0 && value.stripTrailingZeros().scale() <= 0;
    }

    /** Allocation amount must be positive and an integer number of VND. */
    public static boolean isValidWholeVndAllocation(BigDecimal value) {
        return isValidWholeVndAmount(value);
    }
}