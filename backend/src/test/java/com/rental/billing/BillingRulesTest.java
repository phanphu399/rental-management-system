package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import com.rental.billing.domain.BillingRules;

/**
 * Pure golden-number unit tests for the billing rules (spec section 10,
 * approved Phase 5 decisions): calendar-day proration, inclusive day counting,
 * the single 1,000-VND HALF_UP rounding pass, and deterministic issue/due dates.
 * These run without Spring/Docker.
 */
class BillingRulesTest {

    private static final YearMonth AUG_2026 = YearMonth.of(2026, 8);

    @Test
    void fullMonthRentIsNotProrated() {
        long days = BillingRules.occupiedDays(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31), AUG_2026);
        assertThat(days).isEqualTo(31);
        BigDecimal raw = BillingRules.proratedRent(new BigDecimal("3000000"), days, AUG_2026);
        assertThat(raw).isEqualByComparingTo("3000000.000000");
        assertThat(BillingRules.roundToNearestThousand(raw)).isEqualByComparingTo("3000000");
    }

    @Test
    void partialMonthRentProratesByCalendarDay() {
        long days = BillingRules.occupiedDays(LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 20), AUG_2026);
        assertThat(days).isEqualTo(11);
        BigDecimal raw = BillingRules.proratedRent(new BigDecimal("3000000"), days, AUG_2026);
        assertThat(raw).isEqualByComparingTo("1064516.129032");
        assertThat(BillingRules.roundToNearestThousand(raw)).isEqualByComparingTo("1065000");
    }

    @Test
    void inclusiveDayCountingCountsBothEnds() {
        assertThat(BillingRules.occupiedDays(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15), AUG_2026))
                .isEqualTo(15);
        assertThat(BillingRules.occupiedDays(LocalDate.of(2026, 8, 15), LocalDate.of(2026, 8, 15), AUG_2026))
                .isEqualTo(1);
        assertThat(BillingRules.occupiedDays(LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 31), AUG_2026))
                .isEqualTo(22);
    }

    @Test
    void terminationProrationUsesEffectiveEndDate() {
        // A contract terminated on Aug 15 bills the 15 inclusive days of Aug.
        long days = BillingRules.occupiedDays(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15), AUG_2026);
        assertThat(days).isEqualTo(15);
        BigDecimal raw = BillingRules.proratedRent(new BigDecimal("3100000"), days, AUG_2026);
        assertThat(raw).isEqualByComparingTo("1500000.000000");
        assertThat(BillingRules.roundToNearestThousand(raw)).isEqualByComparingTo("1500000");
    }

    @Test
    void roundToNearestThousandRoundsBelowAndAboveTies() {
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("1234499"))).isEqualByComparingTo("1234000");
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("1234999"))).isEqualByComparingTo("1235000");
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("999999"))).isEqualByComparingTo("1000000");
        assertThat(BillingRules.roundToNearestThousand(BigDecimal.ZERO)).isEqualByComparingTo("0");
    }

    @Test
    void halfUpTiesRoundUp() {
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("1234500"))).isEqualByComparingTo("1235000");
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("1235500"))).isEqualByComparingTo("1236000");
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("500"))).isEqualByComparingTo("1000");
    }

    @Test
    void dueDateUsesFollowingMonthAndClampsToLastDay() {
        assertThat(BillingRules.dueDate(AUG_2026, 5)).isEqualTo(LocalDate.of(2026, 9, 5));
        assertThat(BillingRules.dueDate(AUG_2026, 31)).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(BillingRules.dueDate(YearMonth.of(2026, 9), 31)).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(BillingRules.dueDate(YearMonth.of(2026, 12), 31)).isEqualTo(LocalDate.of(2027, 1, 31));
    }

    @Test
    void issueDateIsFirstOfBillingPeriod() {
        assertThat(BillingRules.issueDate(AUG_2026)).isEqualTo(LocalDate.of(2026, 8, 1));
    }

    @Test
    void overlapsPeriodHonorsInclusiveBoundaries() {
        // A contract starting on the last day of the period still overlaps.
        assertThat(BillingRules.overlapsPeriod(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 8, 31), AUG_2026))
                .isTrue();
        // A contract ending on the first day of the period still overlaps.
        assertThat(BillingRules.overlapsPeriod(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 1), AUG_2026))
                .isTrue();
        // A contract starting after the period does not overlap.
        assertThat(BillingRules.overlapsPeriod(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), AUG_2026))
                .isFalse();
        // A contract ending before the period does not overlap.
        assertThat(BillingRules.overlapsPeriod(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 7, 31), AUG_2026))
                .isFalse();
    }

    @Test
    void arithmeticIsExactBigDecimal() {
        // 3,100,000 / 31 is exactly 100,000 -- a value no binary float can hold exactly.
        assertThat(BillingRules.proratedRent(new BigDecimal("3100000"), 1, AUG_2026))
                .isEqualByComparingTo("100000.000000");
        // 1/31 is carried at the documented intermediate scale, not truncated to float.
        assertThat(BillingRules.proratedRent(BigDecimal.ONE, 1, AUG_2026)).isEqualByComparingTo("0.032258");
        // Decimal multiplication stays exact (0.3 is not representable in double).
        assertThat(new BigDecimal("0.1").multiply(new BigDecimal("3")).setScale(6)).isEqualByComparingTo("0.300000");
        assertThat(BillingRules.roundToNearestThousand(new BigDecimal("0.3"))).isEqualByComparingTo("0");
    }
}