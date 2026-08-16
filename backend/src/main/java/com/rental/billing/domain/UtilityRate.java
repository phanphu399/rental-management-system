package com.rental.billing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import com.rental.metering.domain.MeterType;
import com.rental.metering.infrastructure.BillingPeriodConverter;

/**
 * A versioned per-building utility rate (spec section 19, approved Phase 5
 * decisions). Scope is the building; the rate applicable to a billing period is
 * the latest effectiveFrom &lt;= period. Append-only: rates are never updated or
 * deleted, so historical invoices keep their price snapshot (unitPrice and
 * sourceUtilityRateId on the line item) forever.
 */
@Entity
@Table(name = "utility_rate")
public class UtilityRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "building_id", nullable = false)
    private Long buildingId;

    @Enumerated(EnumType.STRING)
    @Column(name = "meter_type", nullable = false)
    private MeterType meterType;

    @Column(nullable = false)
    private BigDecimal rate;

    @Convert(converter = BillingPeriodConverter.class)
    @Column(name = "effective_from", nullable = false)
    private YearMonth effectiveFrom;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UtilityRate() {
    }

    public UtilityRate(Long buildingId, MeterType meterType, BigDecimal rate, YearMonth effectiveFrom,
            Long createdBy) {
        this.buildingId = buildingId;
        this.meterType = meterType;
        this.rate = rate;
        this.effectiveFrom = effectiveFrom;
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public Long getBuildingId() {
        return buildingId;
    }

    public MeterType getMeterType() {
        return meterType;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public YearMonth getEffectiveFrom() {
        return effectiveFrom;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
