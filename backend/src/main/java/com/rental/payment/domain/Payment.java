package com.rental.payment.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * A payment recorded against a contract (approved Phase 6 decisions). Always
 * contract-scoped; fully allocated (sum of allocations equals amount, enforced
 * by PaymentService); created_by is the authenticated landlord and doubles as
 * the idempotency-key scope. Immutable after recording except the explicit
 * RECORDED -> REVERSED transition ({@link #reverse}). No arbitrary amount edits.
 */
@Entity
@Table(name = "payment")
public class Payment extends BaseEntity {

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.RECORDED;

    @Column
    private String reference;

    @Column
    private String notes;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(name = "idempotency_key")
    private UUID idempotencyKey;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "reversed_at")
    private Instant reversedAt;

    @Column(name = "reversal_reason")
    private String reversalReason;

    protected Payment() {
    }

    public Payment(Long contractId, BigDecimal amount, PaymentMethod method, String reference, String notes,
            LocalDate paymentDate, UUID idempotencyKey, Long createdBy) {
        this.contractId = contractId;
        this.amount = amount;
        this.method = method;
        this.reference = reference;
        this.notes = notes;
        this.paymentDate = paymentDate;
        this.idempotencyKey = idempotencyKey;
        this.createdBy = createdBy;
    }

    public Long getContractId() {
        return contractId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getReference() {
        return reference;
    }

    public String getNotes() {
        return notes;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getReversedAt() {
        return reversedAt;
    }

    public String getReversalReason() {
        return reversalReason;
    }

    public boolean isReversed() {
        return status == PaymentStatus.REVERSED;
    }

    /**
     * RECORDED -> REVERSED with a required reason. The original payment and its
     * allocation rows are preserved; the service restores invoice outstanding
     * balances atomically in the same transaction.
     */
    public void reverse(String reason) {
        if (status == PaymentStatus.REVERSED) {
            throw new IllegalStateException("Payment is already reversed");
        }
        this.status = PaymentStatus.REVERSED;
        this.reversedAt = Instant.now();
        this.reversalReason = reason;
    }
}