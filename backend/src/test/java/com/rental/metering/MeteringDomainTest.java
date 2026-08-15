package com.rental.metering;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeteringRules;
import com.rental.metering.domain.ReadingSource;
import com.rental.metering.infrastructure.BillingPeriodConverter;

/**
 * Pure unit tests for the metering rules (spec section 20.2): reading-date
 * window, monotonic chain, billing-period conversion and consumption math.
 * These run without Spring/Docker.
 */
class MeteringDomainTest {

    private static final YearMonth PERIOD = YearMonth.of(2026, 8);

    @Test
    void readingDateWindowAllowsFirstAndLastAllowedDay() {
        assertThat(MeteringRules.isReadingDateInWindow(LocalDate.of(2026, 8, 1), PERIOD)).isTrue();
        assertThat(MeteringRules.isReadingDateInWindow(LocalDate.of(2026, 10, 1), PERIOD)).isTrue();
    }

    @Test
    void readingDateWindowRejectsTooEarlyAndTooLate() {
        assertThat(MeteringRules.isReadingDateInWindow(LocalDate.of(2026, 7, 31), PERIOD)).isFalse();
        assertThat(MeteringRules.isReadingDateInWindow(LocalDate.of(2026, 10, 2), PERIOD)).isFalse();
    }

    @Test
    void monotonicAcceptsEqualAndGreaterValues() {
        assertThat(MeteringRules.isMonotonic(BigDecimal.valueOf(100), BigDecimal.valueOf(100))).isTrue();
        assertThat(MeteringRules.isMonotonic(BigDecimal.valueOf(120), BigDecimal.valueOf(100))).isTrue();
    }

    @Test
    void monotonicRejectsDecrease() {
        assertThat(MeteringRules.isMonotonic(BigDecimal.valueOf(90), BigDecimal.valueOf(100))).isFalse();
    }

    @Test
    void zeroIsValidOnANewMeter() {
        assertThat(MeteringRules.isMonotonic(BigDecimal.ZERO, BigDecimal.ZERO)).isTrue();
    }

    @Test
    void billingPeriodConverterRoundTripsToFirstOfMonth() {
        BillingPeriodConverter converter = new BillingPeriodConverter();
        assertThat(converter.convertToDatabaseColumn(PERIOD)).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(converter.convertToEntityAttribute(LocalDate.of(2026, 8, 1))).isEqualTo(PERIOD);
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void consumptionIsValueMinusPreviousValue() {
        MeterReading reading = new MeterReading(1L, LocalDate.of(2026, 9, 5), YearMonth.of(2026, 9),
                BigDecimal.valueOf(120), BigDecimal.valueOf(100), ReadingSource.MANUAL, false, null, 1L);
        assertThat(reading.consumption()).isEqualByComparingTo("20");
    }
}
