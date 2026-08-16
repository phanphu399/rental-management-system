package com.rental.common.access;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import com.rental.user.domain.Role;

/**
 * The single seam for object-level authorization and data scope (spec section
 * 4/14, ADR-0007). Phase 1 covers tenant visibility; Phase 2 adds building
 * ownership (approved V1 model: currentUser.id == building.owner_id). Identity
 * is always passed in from the authenticated principal -- never from
 * client-supplied IDs.
 */
@Component
public class AccessPolicy {

    /**
     * Landlords may access buildings they own (approved Phase 2 decision:
     * currentUser.id == building.owner_id). Rooms are authorized through their
     * owning building, so this single check covers both.
     */
    public void assertBuildingAccess(Long callerId, Long buildingOwnerId) {
        if (!callerId.equals(buildingOwnerId)) {
            throw new AccessDeniedException("Building is not owned by this landlord");
        }
    }

    /**
     * Landlords may access tenants they created; a tenant user may only access
     * tenant records linked to their own user account.
     */
    public void assertTenantVisible(Long callerId, Role callerRole, Long tenantCreatedBy, Long tenantUserId) {
        switch (callerRole) {
            case LANDLORD -> {
                if (!callerId.equals(tenantCreatedBy)) {
                    throw new AccessDeniedException("Tenant is not owned by this landlord");
                }
            }
            case TENANT -> {
                if (tenantUserId == null || !callerId.equals(tenantUserId)) {
                    throw new AccessDeniedException("Tenant is not linked to this user");
                }
            }
            default -> throw new AccessDeniedException("Access denied");
        }
    }

    public void assertSelf(Long callerId, Long userId) {
        if (!callerId.equals(userId)) {
            throw new AccessDeniedException("Cannot access another user's identity");
        }
    }

    /**
     * Landlords may manage contracts for rooms in buildings they own. Rooms are
     * authorized through their owning building (approved Phase 3 decisions).
     */
    public void assertContractManage(Long callerId, Long buildingOwnerId) {
        assertBuildingAccess(callerId, buildingOwnerId);
    }

    /**
     * Tenants may only view contracts where they are a linked party. The
     * membership query is performed by the service (it needs repository access);
     * the decision still lives in this single authorization seam.
     */
    public void assertContractVisibleForTenant(Long callerUserId, boolean tenantIsParty) {
        if (!tenantIsParty) {
            throw new AccessDeniedException("Tenant is not a party to this contract");
        }
    }

    /**
     * Landlords may manage meters and readings for rooms in buildings they own.
     * Meters and readings are always authorized through their owning building
     * (room -> building -> owner), so this single check covers them.
     */
    public void assertMeterManage(Long callerId, Long buildingOwnerId) {
        assertBuildingAccess(callerId, buildingOwnerId);
    }

    /**
     * Tenants may only view meter/reading history for rooms covered by their own
     * contracts. The membership query is performed by the service (it needs
     * repository access); the decision still lives in this single seam.
     */
    public void assertReadingVisibleForTenant(Long callerUserId, boolean roomInTenantContract) {
        if (!roomInTenantContract) {
            throw new AccessDeniedException("Tenant is not a party to a contract for this room");
        }
    }

    /**
     * Landlords may manage invoices for contracts of rooms in buildings they own
     * (approved Phase 5 decisions). Invoices are authorized through the owning
     * building (contract -> room -> building), so this single check covers them.
     */
    public void assertInvoiceManage(Long callerId, Long buildingOwnerId) {
        assertBuildingAccess(callerId, buildingOwnerId);
    }

    /**
     * Landlords may record/reverse payments for contracts of rooms in buildings
     * they own (approved Phase 6 decisions). Payments are authorized through the
     * owning building (payment -> contract -> room -> building -> owner), the
     * same chain as invoices. Payments are never tenant-created.
     */
    public void assertPaymentManage(Long callerId, Long buildingOwnerId) {
        assertBuildingAccess(callerId, buildingOwnerId);
    }

    /**
     * Tenants may only view their own payments and debt. The membership query
     * (contract party or linked user) is performed by the service; the decision
     * still lives in this single authorization seam.
     */
    public void assertPaymentVisibleForTenant(Long callerUserId, boolean tenantIsParty) {
        if (!tenantIsParty) {
            throw new AccessDeniedException("Tenant is not a party to a contract for this payment");
        }
    }

    /**
     * Landlords may create/read/manage maintenance requests for rooms in
     * buildings they own (approved Phase 7 decisions). Requests are authorized
     * through the owning building (request -> room -> building), the same chain
     * as meters and invoices.
     */
    public void assertMaintenanceManage(Long callerId, Long buildingOwnerId) {
        assertBuildingAccess(callerId, buildingOwnerId);
    }

    /**
     * Tenants may submit and view maintenance requests only for rooms covered
     * by their own contracts, and cancel only their own requests. The
     * membership/ownership queries are performed by the service; the decision
     * still lives in this single authorization seam.
     */
    public void assertMaintenanceVisibleForTenant(Long callerUserId, boolean roomInTenantContract) {
        if (!roomInTenantContract) {
            throw new AccessDeniedException("Tenant is not a party to a contract for this room");
        }
    }

    /**
     * Landlords may view reports scoped to buildings they own (approved Phase 8
     * decisions). Reports are always scoped through the owning building
     * (contract -> room -> building -> owner), the same chain as invoices and
     * payments, and never trust a client-supplied buildingId alone.
     */
    public void assertReportManage(Long callerId, Long buildingOwnerId) {
        assertBuildingAccess(callerId, buildingOwnerId);
    }
}
