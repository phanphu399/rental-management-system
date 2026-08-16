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

    /**
     * Locked payment counter, maintained atomically by payment allocations
     * (Phase 6). Not a debt source of truth: debt is derived as total - paid.
     * Must equal the sum of allocations of RECORDED payments per invoice.
     */
    @Column(name = "paid_amount", nullable = false)
    private BigDecimal paidAmount = BigDecimal.ZERO;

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

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    /**
     * Outstanding = total - paid, the derived debt for this invoice. Zero for
     * any state that is not collectable (DRAFT, PAID, CANCELLED); the caller
     * (debt queries) filters payable statuses. Never stored.
     */
    public BigDecimal outstanding() {
        return total.subtract(paidAmount);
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
     * replacement invoice for the same contract/period. Phase 6 guard: the
     * application (InvoiceCancelGuard) blocks cancellation when the invoice has
     * live payment allocations, so paid_amount is always 0 on a CANCELLED row
     * (DB CHECK ck_invoice_paid_status is the backstop).
     */
    public void cancel(String reason) {
        if (status == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("Invoice is already cancelled");
        }
        this.status = InvoiceStatus.CANCELLED;
        this.cancelledAt = Instant.now();
        this.cancellationReason = reason;
    }

    /**
     * Applies a payment allocation: increments paid_amount and recomputes the
     * payment-driven status (ISSUED -> PARTIALLY_PAID/PAID). Validates the
     * invoice is payable (ISSUED/PARTIALLY_PAID) and the counter never exceeds
     * total. The service pre-validates with typed exceptions; this is the
     * domain backstop (same style as {@link #issue()}).
     */
    public void applyAllocation(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalStateException("Allocation amount must be positive");
        }
        if (status == InvoiceStatus.DRAFT) {
            throw new IllegalStateException("A DRAFT invoice cannot receive payment");
        }
        if (status == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("A CANCELLED invoice cannot receive payment");
        }
        if (status == InvoiceStatus.PAID) {
            throw new IllegalStateException("A PAID invoice cannot receive payment");
        }
        if (paidAmount.add(amount).compareTo(total) > 0) {
            throw new IllegalStateException("Allocation exceeds invoice outstanding");
        }
        this.paidAmount = paidAmount.add(amount);
        recomputePaymentStatus();
    }

    /**
     * Reverses a payment allocation (Phase 6): decrements paid_amount and
     * recomputes status. Never called on DRAFT/CANCELLED; amount is validated
     * against the current counter.
     */
    public void reverseAllocation(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(paidAmount) > 0) {
            throw new IllegalStateException("Invalid reversal amount");
        }
        if (status == InvoiceStatus.DRAFT || status == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("Invoice is not payable");
        }
        this.paidAmount = paidAmount.subtract(amount);
        recomputePaymentStatus();
    }

    /**
     * Recomputes the stored payment status from (paid_amount, total) so the
     * stored value can never contradict the counter (Phase 6 decision 9).
     */
    private void recomputePaymentStatus() {
        if (paidAmount.compareTo(total) >= 0) {
            this.status = InvoiceStatus.PAID;
        } else if (paidAmount.signum() == 0) {
            this.status = InvoiceStatus.ISSUED;
        } else {
            this.status = InvoiceStatus.PARTIALLY_PAID;
        }
    }
}
