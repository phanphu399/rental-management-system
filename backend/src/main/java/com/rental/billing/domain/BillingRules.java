package com.rental.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Deterministic billing rules (spec section 10, approved Phase 5 decisions).
 * Calendar-day proration with inclusive day counting; money arithmetic stays in
 * BigDecimal; the ONLY rounding pass is the final per-line rounding to the
 * nearest 1,000 VND using HALF_UP. Division uses an intermediate scale so the
 * final rounding is not biased by truncation.
 */
public final class BillingRules {

    public static final int ROUND_TO_NEAREST = 1000;

    /** Intermediate scale for divisions that precede the final rounding pass. */
    public static final int INTERMEDIATE_SCALE = 6;

    private BillingRules() {
    }

    /**
     * A contract is billable for a period iff its inclusive occupancy interval
     * [startDate, effectiveEnd] overlaps the calendar month (decision 8). This
     * mirrors the DB occupied_range half-open semantics, so at most one contract
     * per room is billable per period.
     */
    public static boolean overlapsPeriod(LocalDate startDate, LocalDate effectiveEnd, YearMonth period) {
        return !startDate.isAfter(period.atEndOfMonth()) && !effectiveEnd.isBefore(period.atDay(1));
    }

    /**
     * Inclusive count of occupied calendar days within the period:
     * max(startDate, firstDay) .. min(effectiveEnd, lastDay), both ends included.
     */
    public static long occupiedDays(LocalDate startDate, LocalDate effectiveEnd, YearMonth period) {
        LocalDate from = startDate.isAfter(period.atDay(1)) ? startDate : period.atDay(1);
        LocalDate to = effectiveEnd.isBefore(period.atEndOfMonth()) ? effectiveEnd : period.atEndOfMonth();
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    /**
     * Prorated monthly rent: rent x occupiedDays / daysInMonth, divided at the
     * intermediate scale only; the caller applies the final 1,000-VND rounding.
     */
    public static BigDecimal proratedRent(BigDecimal rentAmount, long occupiedDays, YearMonth period) {
        return rentAmount.multiply(BigDecimal.valueOf(occupiedDays))
                .divide(BigDecimal.valueOf(period.lengthOfMonth()), INTERMEDIATE_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Final rounding policy: nearest 1,000 VND, HALF_UP, scale 0. Applied once
     * per line item; the invoice total is the sum of rounded line amounts.
     */
    public static BigDecimal roundToNearestThousand(BigDecimal raw) {
        return raw.divide(BigDecimal.valueOf(ROUND_TO_NEAREST), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(ROUND_TO_NEAREST))
                .setScale(0);
    }

    /**
     * Invoice issue date is deterministic: the first day of the billing period.
     * The real issuance instant is recorded separately (invoice.finalized_at).
     * Keeping it fixed guarantees the DB invariant dueDate >= issueDate under the
     * dueDate rule below regardless of when generation runs.
     */
    public static LocalDate issueDate(YearMonth billingPeriod) {
        return billingPeriod.atDay(1);
    }

    /**
     * Due date (decision 5): the contract's paymentDay in the month immediately
     * after the billing period, clamped to that month's last day. Never shifted
     * based on the generation date.
     */
    public static LocalDate dueDate(YearMonth billingPeriod, int paymentDay) {
        YearMonth following = billingPeriod.plusMonths(1);
        return following.atDay(Math.min(paymentDay, following.lengthOfMonth()));
    }
}
