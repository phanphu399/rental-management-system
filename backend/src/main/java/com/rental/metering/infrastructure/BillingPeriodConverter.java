package com.rental.metering.infrastructure;

import java.time.LocalDate;
import java.time.YearMonth;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps the domain YearMonth billing period to a DATE column holding the first
 * day of the month (spec sections 9/19, ADR-0008). The DB CHECK
 * ck_reading_period_first_day keeps the invariant at the database level.
 */
@Converter
public class BillingPeriodConverter implements AttributeConverter<YearMonth, LocalDate> {

    @Override
    public LocalDate convertToDatabaseColumn(YearMonth period) {
        return period == null ? null : period.atDay(1);
    }

    @Override
    public YearMonth convertToEntityAttribute(LocalDate date) {
        return date == null ? null : YearMonth.from(date);
    }
}
