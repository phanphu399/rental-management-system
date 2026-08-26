package com.rental.tenant.domain;

import java.time.LocalDate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * Tenant identity/business record (ADR-0005). Tenant and User are separate
 * concepts; login is optional via a nullable link to a User account
 * (user_id). created_by is the landlord who owns this record (Phase 1
 * ownership key; building_access arrives in Phase 2).
 */
@Entity
@Table(name = "tenant")
public class Tenant extends BaseEntity {

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column
    private LocalDate dob;

    @Column
    private String phone;

    @Column
    private String email;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "id_number")
    private String idNumber;

    @Column(name = "id_issued_date")
    private LocalDate idIssuedDate;

    @Column(name = "id_issued_place")
    private String idIssuedPlace;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    protected Tenant() {
    }

    public Tenant(String fullName, LocalDate dob, String phone, String email, Long userId, Long createdBy) {
        this.fullName = fullName;
        this.dob = dob;
        this.phone = phone;
        this.email = email;
        this.userId = userId;
        this.createdBy = createdBy;
    }

    public String getFullName() {
        return fullName;
    }

    public LocalDate getDob() {
        return dob;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public String getIdNumber() {
        return idNumber;
    }

    public LocalDate getIdIssuedDate() {
        return idIssuedDate;
    }

    public String getIdIssuedPlace() {
        return idIssuedPlace;
    }

    public void update(String fullName, LocalDate dob, String phone, String email,
            String idNumber, LocalDate idIssuedDate, String idIssuedPlace) {
        this.fullName = fullName;
        this.dob = dob;
        this.phone = phone;
        this.email = email;
        this.idNumber = idNumber;
        this.idIssuedDate = idIssuedDate;
        this.idIssuedPlace = idIssuedPlace;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setIdNumber(String idNumber) {
        this.idNumber = idNumber;
    }

    public void setIdIssuedDate(LocalDate idIssuedDate) {
        this.idIssuedDate = idIssuedDate;
    }

    public void setIdIssuedPlace(String idIssuedPlace) {
        this.idIssuedPlace = idIssuedPlace;
    }
}
