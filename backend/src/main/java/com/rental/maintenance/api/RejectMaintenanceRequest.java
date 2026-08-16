package com.rental.maintenance.api;

import jakarta.validation.constraints.Size;

/**
 * Reject/cancel payload: the reason is mandatory for both reject and cancel
 * (approved Phase 7 decisions, spec section 13). Blankness is enforced by the
 * service (422 MAINTENANCE_REASON_REQUIRED), not bean validation (400), per
 * the approved error model.
 */
public record RejectMaintenanceRequest(
        @Size(max = 500) String reason) {
}