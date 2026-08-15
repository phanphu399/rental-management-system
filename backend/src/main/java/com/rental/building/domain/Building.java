package com.rental.building.domain;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * A building owned by exactly one LANDLORD (approved Phase 2 decisions).
 * Ownership is a plain owner_id FK to users; property-manager delegation via a
 * building_access table is intentionally deferred to a future phase.
 */
@Entity
@Table(name = "building")
public class Building extends BaseEntity {

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(nullable = false)
    private String name;

    @Column(name = "address_line1", nullable = false)
    private String addressLine1;

    @Column(nullable = false)
    private String ward;

    @Column(nullable = false)
    private String district;

    @Column(nullable = false)
    private String city;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BuildingStatus status = BuildingStatus.ACTIVE;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Building() {
    }

    public Building(Long ownerId, String name, String addressLine1, String ward, String district, String city) {
        this.ownerId = ownerId;
        this.name = name;
        this.addressLine1 = addressLine1;
        this.ward = ward;
        this.district = district;
        this.city = city;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getName() {
        return name;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public String getWard() {
        return ward;
    }

    public String getDistrict() {
        return district;
    }

    public String getCity() {
        return city;
    }

    public BuildingStatus getStatus() {
        return status;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void update(String name, String addressLine1, String ward, String district, String city,
            BuildingStatus status) {
        this.name = name;
        this.addressLine1 = addressLine1;
        this.ward = ward;
        this.district = district;
        this.city = city;
        this.status = status;
    }

    /** Soft delete (logical deletion); the row stays for future reference integrity. */
    public void softDelete() {
        this.deletedAt = Instant.now();
    }
}
