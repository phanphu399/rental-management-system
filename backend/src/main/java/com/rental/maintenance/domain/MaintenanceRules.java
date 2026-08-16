package com.rental.maintenance.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Maintenance workflow rules (spec section 13, approved Phase 7 decisions).
 * The state machine is strict: assign -> start -> complete, with reject/cancel
 * allowed from any non-terminal state. Terminal states (COMPLETED, REJECTED,
 * CANCELLED) accept no further transitions. Cost/charge rules are enforced by
 * the entity ({@link MaintenanceRequest}) and the service.
 */
public final class MaintenanceRules {

    private static final Map<MaintenanceStatus, Set<MaintenanceStatus>> TRANSITIONS = new EnumMap<>(
            MaintenanceStatus.class);

    static {
        TRANSITIONS.put(MaintenanceStatus.SUBMITTED, EnumSet.of(MaintenanceStatus.ASSIGNED,
                MaintenanceStatus.REJECTED, MaintenanceStatus.CANCELLED));
        TRANSITIONS.put(MaintenanceStatus.ASSIGNED, EnumSet.of(MaintenanceStatus.IN_PROGRESS,
                MaintenanceStatus.REJECTED, MaintenanceStatus.CANCELLED));
        TRANSITIONS.put(MaintenanceStatus.IN_PROGRESS, EnumSet.of(MaintenanceStatus.COMPLETED,
                MaintenanceStatus.REJECTED, MaintenanceStatus.CANCELLED));
        TRANSITIONS.put(MaintenanceStatus.COMPLETED, EnumSet.noneOf(MaintenanceStatus.class));
        TRANSITIONS.put(MaintenanceStatus.REJECTED, EnumSet.noneOf(MaintenanceStatus.class));
        TRANSITIONS.put(MaintenanceStatus.CANCELLED, EnumSet.noneOf(MaintenanceStatus.class));
    }

    private MaintenanceRules() {
    }

    public static boolean canTransition(MaintenanceStatus from, MaintenanceStatus to) {
        if (from == null || to == null || from == to) {
            return false;
        }
        return TRANSITIONS.getOrDefault(from, EnumSet.noneOf(MaintenanceStatus.class)).contains(to);
    }

    public static boolean isTerminal(MaintenanceStatus status) {
        return status == MaintenanceStatus.COMPLETED || status == MaintenanceStatus.REJECTED
                || status == MaintenanceStatus.CANCELLED;
    }
}