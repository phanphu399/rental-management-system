package com.rental.ai.application;

import org.springframework.stereotype.Component;
import com.rental.ai.domain.Intent;
import com.rental.user.domain.Role;

/**
 * Role capability matrix for AI intents (approved Phase 9 decisions). LANDLORD
 * can run all five intents; TENANT is limited to their own debt, their own
 * room's consumption and consumption anomalies. BUILDING_REVENUE and OCCUPANCY
 * are never available to tenants.
 */
@Component
public class IntentCatalog {

    public boolean supports(Role role, Intent intent) {
        if (role == Role.LANDLORD) {
            return true;
        }
        return switch (intent) {
            case ROOM_DEBTORS, ROOM_CONSUMPTION, CONSUMPTION_ANOMALY -> true;
            case BUILDING_REVENUE, OCCUPANCY -> false;
        };
    }
}