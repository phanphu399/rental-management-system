package com.rental.billing.domain;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

/**
 * Append-only link between a cancelled invoice and its replacement (spec
 * section 10). The original is immutable forever; the replacement is created by
 * a later idempotent generation for the same contract/period. Payment-related
 * adjustments are out of Phase 5 scope.
 */
@Entity
@Table(name = "invoice_adjustment")
public class InvoiceAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "original_invoice_id", nullable = false)
    private Long originalInvoiceId;

    @Column(name = "replacement_invoice_id")
    private Long replacementInvoiceId;

    @Column(nullable = false)
    private String reason;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InvoiceAdjustment() {
    }

    public InvoiceAdjustment(Long originalInvoiceId, Long replacementInvoiceId, String reason, Long createdBy) {
        this.originalInvoiceId = originalInvoiceId;
        this.replacementInvoiceId = replacementInvoiceId;
        this.reason = reason;
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public Long getOriginalInvoiceId() {
        return originalInvoiceId;
    }

    public Long getReplacementInvoiceId() {
        return replacementInvoiceId;
    }

    public String getReason() {
        return reason;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
