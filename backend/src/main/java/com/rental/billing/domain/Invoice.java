package com.rental.billing.domain;

import java.math.BigDecimal;
import java.time.Instant;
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
 * A financial invoice for one contract for one calendar month (spec section 10,
 * approved Phase 5 decisions). room_id is a denormalized query/scope field and
 * MUST equal contract.room_id; it is always derived server-side from the
 * contract, never from the client. subtotal and total are stored snapshots
 * (subtotal = SUM(raw_amount), total = SUM(amount)) recomputed and validated
 * from line items on every persist; line items remain the authoritative
 * breakdown. ISSUED is immutable in place; corrections go through cancel +
 * replacement linked by invoice_adjustment.
 */
@Entity
@Table(name = "invoice")
public class Invoice extends BaseEntity {

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Convert(converter = BillingPeriodConverter.class)
    @Column(name = "billing_period", nullable = false)
    private YearMonth billingPeriod;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

    @Column(nullable = false, precision = 18, scale = 6)
    private BigDecimal subtotal;

    @Column(nullable = false)
    private BigDecimal total;

    @Column(name = "finalized_at")
    private Instant finalizedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    protected Invoice() {
    }

    public Invoice(Long contractId, Long roomId, YearMonth billingPeriod, LocalDate issueDate, LocalDate dueDate,
            BigDecimal subtotal, BigDecimal total, Long createdBy) {
        this.contractId = contractId;
        this.roomId = roomId;
        this.billingPeriod = billingPeriod;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.subtotal = subtotal;
        this.total = total;
        this.createdBy = createdBy;
    }

    public Long getContractId() {
        return contractId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public YearMonth getBillingPeriod() {
        return billingPeriod;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getFinalizedAt() {
        return finalizedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public boolean isDraft() {
        return status == InvoiceStatus.DRAFT;
    }

    public boolean isIssued() {
        return status == InvoiceStatus.ISSUED;
    }

    /** Recompute-and-persist guard; totals are derived from line items. */
    public void updateTotals(BigDecimal subtotal, BigDecimal total) {
        this.subtotal = subtotal;
        this.total = total;
    }

    /**
     * DRAFT -> ISSUED: locks the invoice and records the issuance instant.
     * The service validates that at least one line item exists first.
     */
    public void issue() {
        if (status != InvoiceStatus.DRAFT) {
            throw new IllegalStateException("Only a DRAFT invoice can be issued");
        }
        this.status = InvoiceStatus.ISSUED;
        this.finalizedAt = Instant.now();
    }

    /**
     * DRAFT/ISSUED -> CANCELLED with a required reason. The original audit
     * trail and snapshot are preserved; the partial unique index then permits a
     * replacement invoice for the same contract/period. Phase 6 hook: once
     * payment allocations exist, cancellation of an ISSUED invoice with
     * allocations must be blocked here.
     */
    public void cancel(String reason) {
        if (status == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("Invoice is already cancelled");
        }
        this.status = InvoiceStatus.CANCELLED;
        this.cancelledAt = Instant.now();
        this.cancellationReason = reason;
    }
}
