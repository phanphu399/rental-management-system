package com.rental.room.domain;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * A room inside exactly one building (approved Phase 2 decisions). Room code
 * must be unique within its building; base price is a non-negative money
 * value; occupancy is NOT stored (derived from contracts in Phase 3).
 */
@Entity
@Table(name = "room")
public class Room extends BaseEntity {

    @Column(name = "building_id", nullable = false)
    private Long buildingId;

    @Column(name = "room_code", nullable = false)
    private String roomCode;

    @Column(nullable = false)
    private int floor;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_type", nullable = false)
    private RoomType roomType;

    @Column
    private BigDecimal area;

    @Column(name = "base_price", nullable = false)
    private BigDecimal basePrice;

    @Column(name = "has_water", nullable = false)
    private boolean hasWater;

    @Column(name = "has_electricity", nullable = false)
    private boolean hasElectricity;

    @Column(name = "has_internet", nullable = false)
    private boolean hasInternet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoomStatus status = RoomStatus.ACTIVE;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Room() {
    }

    public Room(Long buildingId, String roomCode, int floor, RoomType roomType, BigDecimal area,
            BigDecimal basePrice, boolean hasWater, boolean hasElectricity, boolean hasInternet) {
        this.buildingId = buildingId;
        this.roomCode = roomCode;
        this.floor = floor;
        this.roomType = roomType;
        this.area = area;
        this.basePrice = basePrice;
        this.hasWater = hasWater;
        this.hasElectricity = hasElectricity;
        this.hasInternet = hasInternet;
    }

    public Long getBuildingId() {
        return buildingId;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public int getFloor() {
        return floor;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public BigDecimal getArea() {
        return area;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public boolean isHasWater() {
        return hasWater;
    }

    public boolean isHasElectricity() {
        return hasElectricity;
    }

    public boolean isHasInternet() {
        return hasInternet;
    }

    public RoomStatus getStatus() {
        return status;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void update(String roomCode, int floor, RoomType roomType, BigDecimal area, BigDecimal basePrice,
            boolean hasWater, boolean hasElectricity, boolean hasInternet, RoomStatus status) {
        this.roomCode = roomCode;
        this.floor = floor;
        this.roomType = roomType;
        this.area = area;
        this.basePrice = basePrice;
        this.hasWater = hasWater;
        this.hasElectricity = hasElectricity;
        this.hasInternet = hasInternet;
        this.status = status;
    }

    /** Soft delete (logical deletion); the row stays for future reference integrity. */
    public void softDelete() {
        this.deletedAt = Instant.now();
    }
}
