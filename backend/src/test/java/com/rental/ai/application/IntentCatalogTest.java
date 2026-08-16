package com.rental.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import com.rental.ai.domain.Intent;
import com.rental.user.domain.Role;

class IntentCatalogTest {

    private final IntentCatalog catalog = new IntentCatalog();

    @Test
    void landlordSupportsAllIntents() {
        for (Intent intent : Intent.values()) {
            assertThat(catalog.supports(Role.LANDLORD, intent))
                    .as("landlord should support %s", intent).isTrue();
        }
    }

    @Test
    void tenantSupportsOwnScopeIntents() {
        assertThat(catalog.supports(Role.TENANT, Intent.ROOM_DEBTORS)).isTrue();
        assertThat(catalog.supports(Role.TENANT, Intent.ROOM_CONSUMPTION)).isTrue();
        assertThat(catalog.supports(Role.TENANT, Intent.CONSUMPTION_ANOMALY)).isTrue();
    }

    @Test
    void tenantCannotAccessBuildingWideIntents() {
        assertThat(catalog.supports(Role.TENANT, Intent.BUILDING_REVENUE)).isFalse();
        assertThat(catalog.supports(Role.TENANT, Intent.OCCUPANCY)).isFalse();
    }
}