package com.rental.metering.domain;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

/**
 * Append-only correction ledger for a FINAL reading (spec sections 9/19,
 * ADR-0008). The original value is preserved forever; meter_reading.value holds
 * the latest corrected value. Corrections never silently cascade into later
 * historical readings (Phase 5 defines invoice reconciliation).
 */
@Entity
@Table(name = "meter_reading_correction")
public class MeterReadingCorrection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reading_id", nullable = false)
    private Long readingId;

    @Column(name = "original_value", nullable = false)
    private BigDecimal originalValue;

    @Column(name = "corrected_value", nullable = false)
    private BigDecimal correctedValue;

    @Column(nullable = false)
    private String reason;

    @Column(name = "corrected_by", nullable = false)
    private Long correctedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MeterReadingCorrection() {
    }

    public MeterReadingCorrection(Long readingId, BigDecimal originalValue, BigDecimal correctedValue,
            String reason, Long correctedBy) {
        this.readingId = readingId;
        this.originalValue = originalValue;
        this.correctedValue = correctedValue;
        this.reason = reason;
        this.correctedBy = correctedBy;
    }

    public Long getId() {
        return id;
    }

    public Long getReadingId() {
        return readingId;
    }

    public BigDecimal getOriginalValue() {
        return originalValue;
    }

    public BigDecimal getCorrectedValue() {
        return correctedValue;
    }

    public String getReason() {
        return reason;
    }

    public Long getCorrectedBy() {
        return correctedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
