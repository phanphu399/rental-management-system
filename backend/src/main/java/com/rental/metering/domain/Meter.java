package com.rental.metering.domain;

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
 * A physical meter attached to exactly one room (spec sections 9/19,
 * ADR-0008). A room may hold at most one ACTIVE meter per type (DB partial
 * unique index); retired meters stay readable for history. serialNumber is
 * globally unique and normalized (trimmed, uppercased) by the service.
 */
@Entity
@Table(name = "meter")
public class Meter extends BaseEntity {

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Enumerated(EnumType.STRING)
    @Column(name = "meter_type", nullable = false)
    private MeterType meterType;

    @Column(name = "serial_number", nullable = false)
    private String serialNumber;

    @Column(name = "installed_at", nullable = false)
    private LocalDate installedAt;

    @Column(name = "removed_at")
    private LocalDate removedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeterStatus status = MeterStatus.ACTIVE;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    protected Meter() {
    }

    public Meter(Long roomId, MeterType meterType, String serialNumber, LocalDate installedAt, Long createdBy) {
        this.roomId = roomId;
        this.meterType = meterType;
        this.serialNumber = serialNumber;
        this.installedAt = installedAt;
        this.createdBy = createdBy;
    }

    public Long getRoomId() {
        return roomId;
    }

    public MeterType getMeterType() {
        return meterType;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public LocalDate getInstalledAt() {
        return installedAt;
    }

    public LocalDate getRemovedAt() {
        return removedAt;
    }

    public MeterStatus getStatus() {
        return status;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public boolean isActive() {
        return status == MeterStatus.ACTIVE;
    }

    /** Corrects a typo in the serial number; no other meter field is mutable in V1. */
    public void updateSerialNumber(String serialNumber) {
        this.serialNumber = serialNumber;
    }

    /** Retires the meter; the service validates that a closing reading exists. */
    public void retire(LocalDate removedAt) {
        this.removedAt = removedAt;
        this.status = MeterStatus.RETIRED;
    }
}
