package com.rental.contract.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * A rental contract between a landlord and one or more tenants for a single
 * room over an inclusive calendar-day period [startDate, effectiveEnd]
 * (approved Phase 3 decisions). room_id, start_date and created_by are
 * immutable after creation; ACTIVE contracts may be edited (rent/deposit/
 * paymentDay/endDate/tenant set) and terminated. EXPIRED/TERMINATED contracts
 * are immutable. Occupancy is derived from effective dates -- see
 * {@link #effectiveEndDate()} and {@link #effectiveStatus(LocalDate)}.
 * The DB's occupied_range generated column is NOT mapped here (it is maintained
 * and enforced by PostgreSQL).
 */
@Entity
@Table(name = "contract")
public class Contract extends BaseEntity {

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "rent_amount", nullable = false)
    private BigDecimal rentAmount;

    @Column(name = "agreed_deposit", nullable = false)
    private BigDecimal agreedDeposit;

    @Column(name = "payment_day", nullable = false)
    private int paymentDay;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContractStatus status = ContractStatus.ACTIVE;

    @Column(name = "terminated_date")
    private LocalDate terminatedDate;

    @Column(name = "termination_reason")
    private String terminationReason;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    protected Contract() {
    }

    public Contract(Long roomId, LocalDate startDate, LocalDate endDate, BigDecimal rentAmount,
            BigDecimal agreedDeposit, int paymentDay, Long createdBy) {
        this.roomId = roomId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.rentAmount = rentAmount;
        this.agreedDeposit = agreedDeposit;
        this.paymentDay = paymentDay;
        this.createdBy = createdBy;
    }

    public Long getRoomId() {
        return roomId;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public BigDecimal getRentAmount() {
        return rentAmount;
    }

    public BigDecimal getAgreedDeposit() {
        return agreedDeposit;
    }

    public int getPaymentDay() {
        return paymentDay;
    }

    public ContractStatus getStatus() {
        return status;
    }

    public LocalDate getTerminatedDate() {
        return terminatedDate;
    }

    public String getTerminationReason() {
        return terminationReason;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    /**
     * Effective end of occupancy (inclusive): the termination date for a
     * TERMINATED contract, otherwise the contractual end date. This is the
     * single definition used by occupancy checks, overlap rules and the DB
     * occupied_range generated column (verified against PostgreSQL).
     */
    public LocalDate effectiveEndDate() {
        return terminatedDate != null ? terminatedDate : endDate;
    }

    /**
     * Effective status derived from dates and termination data (never relies on
     * the stored status, which may lag until a write reconciles it).
     * TERMINATED if terminated; else EXPIRED once today is after end_date; else
     * ACTIVE (a not-yet-started contract reads as ACTIVE/reserved).
     */
    public ContractStatus effectiveStatus(LocalDate today) {
        if (terminatedDate != null) {
            return ContractStatus.TERMINATED;
        }
        if (today.isAfter(endDate)) {
            return ContractStatus.EXPIRED;
        }
        return ContractStatus.ACTIVE;
    }

    public boolean isTerminated() {
        return terminatedDate != null;
    }

    /** Edits allowed for an ACTIVE contract (approved Phase 3 decisions). */
    public void update(BigDecimal rentAmount, BigDecimal agreedDeposit, int paymentDay, LocalDate endDate) {
        this.rentAmount = rentAmount;
        this.agreedDeposit = agreedDeposit;
        this.paymentDay = paymentDay;
        this.endDate = endDate;
    }

    public void terminate(LocalDate terminatedDate, String terminationReason) {
        this.status = ContractStatus.TERMINATED;
        this.terminatedDate = terminatedDate;
        this.terminationReason = terminationReason;
    }
}
