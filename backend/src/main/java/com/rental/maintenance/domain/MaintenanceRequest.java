package com.rental.maintenance.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import com.rental.common.domain.BaseEntity;

/**
 * A room-scoped maintenance request (spec section 13, approved Phase 7
 * decisions). It is attached to a {@code room}, never to a contract: tenant
 * submission requires the room to be covered by a contract where the tenant is
 * a party, and a charge_to_tenant completion is billed to the contract active in
 * the completion month. submitted_by_tenant_id is null when the landlord creates
 * the request on behalf of a tenant. cost is optional whole VND; when
 * charge_to_tenant is true the cost must be present. resolved_at is the DATE on
 * which the request reached a terminal state and keys the billing rule.
 */
@Entity
@Table(name = "maintenance_request")
public class MaintenanceRequest extends BaseEntity {

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "submitted_by_tenant_id")
    private Long submittedByTenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MaintenanceCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MaintenancePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MaintenanceStatus status = MaintenanceStatus.SUBMITTED;

    @Column(nullable = false)
    private String description;

    @Column(name = "assigned_to")
    private Long assignedTo;

    @Column
    private BigDecimal cost;

    @Column(name = "charge_to_tenant", nullable = false)
    private boolean chargeToTenant;

    @Column(name = "status_reason")
    private String statusReason;

    @Column(name = "resolved_at")
    private LocalDate resolvedAt;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    protected MaintenanceRequest() {
    }

    public MaintenanceRequest(Long roomId, Long submittedByTenantId, MaintenanceCategory category,
            MaintenancePriority priority, String description, Long createdBy) {
        this.roomId = roomId;
        this.submittedByTenantId = submittedByTenantId;
        this.category = category;
        this.priority = priority;
        this.description = description;
        this.createdBy = createdBy;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getSubmittedByTenantId() {
        return submittedByTenantId;
    }

    public MaintenanceCategory getCategory() {
        return category;
    }

    public MaintenancePriority getPriority() {
        return priority;
    }

    public MaintenanceStatus getStatus() {
        return status;
    }

    public String getDescription() {
        return description;
    }

    public Long getAssignedTo() {
        return assignedTo;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public boolean isChargeToTenant() {
        return chargeToTenant;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public LocalDate getResolvedAt() {
        return resolvedAt;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public boolean isResolved() {
        return MaintenanceRules.isTerminal(status);
    }

    private void transition(MaintenanceStatus to) {
        if (!MaintenanceRules.canTransition(status, to)) {
            throw new IllegalStateException("Cannot transition maintenance request from " + status + " to " + to);
        }
        this.status = to;
    }

    /** SUBMITTED -> ASSIGNED; the acting landlord is the default assignee. */
    public void assign(Long assignedTo) {
        transition(MaintenanceStatus.ASSIGNED);
        this.assignedTo = assignedTo;
    }

    /** ASSIGNED -> IN_PROGRESS. */
    public void start() {
        transition(MaintenanceStatus.IN_PROGRESS);
    }

    /**
     * IN_PROGRESS -> COMPLETED with optional cost/charge. chargeToTenant=true
     * requires a positive whole-VND cost (service validates whole VND); the
     * billing side effect (OTHER line) is orchestrated by the service.
     */
    public void complete(BigDecimal cost, boolean chargeToTenant, LocalDate resolvedAt) {
        transition(MaintenanceStatus.COMPLETED);
        if (chargeToTenant && (cost == null || cost.signum() <= 0)) {
            throw new IllegalStateException("A charge_to_tenant completion requires a positive cost");
        }
        if (cost != null && cost.signum() < 0) {
            throw new IllegalStateException("Maintenance cost cannot be negative");
        }
        this.cost = cost;
        this.chargeToTenant = chargeToTenant;
        this.resolvedAt = resolvedAt;
    }

    /** Any non-terminal -> REJECTED (reason required; service validates). */
    public void reject(String reason, LocalDate resolvedAt) {
        transition(MaintenanceStatus.REJECTED);
        this.statusReason = reason;
        this.resolvedAt = resolvedAt;
    }

    /** Any non-terminal -> CANCELLED (reason required; service validates). */
    public void cancel(String reason, LocalDate resolvedAt) {
        transition(MaintenanceStatus.CANCELLED);
        this.statusReason = reason;
        this.resolvedAt = resolvedAt;
    }
}