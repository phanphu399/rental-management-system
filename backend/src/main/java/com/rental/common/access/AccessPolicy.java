package com.rental.common.access;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import com.rental.user.domain.Role;

/**
 * The single seam for object-level authorization and data scope (spec section
 * 4/14, ADR-0007). Phase 1 covers tenant visibility; building_access scoping is
 * added in Phase 2 without changing the domain. Identity is always passed in
 * from the authenticated principal — never from client-supplied IDs.
 */
@Component
public class AccessPolicy {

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
}
