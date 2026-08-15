package com.rental.metering.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;
import com.rental.metering.infrastructure.BillingPeriodConverter;

/**
 * A meter reading: the cumulative counter of a physical meter for a billing
 * period (spec sections 9/19, ADR-0008). value is the cumulative counter (never
 * stored consumption); previousValue is a snapshot at creation time for audit
 * stability; consumption = value - previousValue. Exactly one row per
 * (meter, billingPeriod), so at most one FINAL reading exists per period.
 */
@Entity
@Table(name = "meter_reading")
public class MeterReading extends BaseEntity {

    @Column(name = "meter_id", nullable = false)
    private Long meterId;

    @Column(name = "reading_date", nullable = false)
    private LocalDate readingDate;

    @Convert(converter = BillingPeriodConverter.class)
    @Column(name = "billing_period", nullable = false)
    private YearMonth billingPeriod;

    @Column(nullable = false)
    private BigDecimal value;

    @Column(name = "previous_value", nullable = false)
    private BigDecimal previousValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReadingSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeterReadingStatus status = MeterReadingStatus.DRAFT;

    @Column(name = "eligible_for_billing", nullable = false)
    private boolean eligibleForBilling;

    @Column
    private String note;

    @Column(name = "recorded_by", nullable = false)
    private Long recordedBy;

    protected MeterReading() {
    }

    public MeterReading(Long meterId, LocalDate readingDate, YearMonth billingPeriod, BigDecimal value,
            BigDecimal previousValue, ReadingSource source, boolean eligibleForBilling, String note,
            Long recordedBy) {
        this.meterId = meterId;
        this.readingDate = readingDate;
        this.billingPeriod = billingPeriod;
        this.value = value;
        this.previousValue = previousValue;
        this.source = source;
        this.eligibleForBilling = eligibleForBilling;
        this.note = note;
        this.recordedBy = recordedBy;
    }

    public Long getMeterId() {
        return meterId;
    }

    public LocalDate getReadingDate() {
        return readingDate;
    }

    public YearMonth getBillingPeriod() {
        return billingPeriod;
    }

    public BigDecimal getValue() {
        return value;
    }

    public BigDecimal getPreviousValue() {
        return previousValue;
    }

    public ReadingSource getSource() {
        return source;
    }

    public MeterReadingStatus getStatus() {
        return status;
    }

    public boolean isEligibleForBilling() {
        return eligibleForBilling;
    }

    public String getNote() {
        return note;
    }

    public Long getRecordedBy() {
        return recordedBy;
    }

    public BigDecimal consumption() {
        return value.subtract(previousValue);
    }

    public boolean isDraft() {
        return status == MeterReadingStatus.DRAFT;
    }

    public boolean isFinal() {
        return status == MeterReadingStatus.FINAL;
    }

    /** In-place edit of a DRAFT reading; the service revalidates monotonicity/uniqueness. */
    public void update(LocalDate readingDate, YearMonth billingPeriod, BigDecimal value, ReadingSource source,
            String note) {
        this.readingDate = readingDate;
        this.billingPeriod = billingPeriod;
        this.value = value;
        this.source = source;
        this.note = note;
    }

    /** Refreshes the authoritative-previous snapshot when a DRAFT reading moves period. */
    public void updatePreviousValue(BigDecimal previousValue) {
        this.previousValue = previousValue;
    }

    /** Marks the reading FINAL (idempotent); afterwards it is immutable in place. */
    public void finalize() {
        this.status = MeterReadingStatus.FINAL;
    }

    /** Applies an approved correction; the original value is preserved in the correction record. */
    public void applyCorrection(BigDecimal correctedValue) {
        this.value = correctedValue;
    }
}
