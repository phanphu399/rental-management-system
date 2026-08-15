package com.rental.metering.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Central, unit-testable metering rules (spec section 20.2). The service
 * applies these and maps violations to typed exceptions; keeping them here
 * makes the V1 business rules easy to locate and change later.
 */
public final class MeteringRules {

    private MeteringRules() {
    }

    /**
     * V1 reading-date window (spec sections 9/19, ADR-0008): a reading taken for
     * billing period P must be taken no earlier than the first day of P and no
     * later than the first day of the month two months after P.
     */
    public static boolean isReadingDateInWindow(LocalDate readingDate, YearMonth billingPeriod) {
        LocalDate firstDay = billingPeriod.atDay(1);
        LocalDate lastAllowed = firstDay.plusMonths(2);
        return !readingDate.isBefore(firstDay) && !readingDate.isAfter(lastAllowed);
    }

    /**
     * Monotonic rule for the SAME physical meter: the new value must be greater
     * than or equal to the previous authoritative value. A decrease is rejected
     * (METER_READING_DECREASE). Meter replacement resets the sequence because the
     * new meter is a different physical meter.
     */
    public static boolean isMonotonic(BigDecimal value, BigDecimal previousValue) {
        return value.compareTo(previousValue) >= 0;
    }
}
