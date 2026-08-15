package com.rental.common.access;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import com.rental.user.domain.Role;

class AccessPolicyTest {

    private final AccessPolicy policy = new AccessPolicy();

    @Test
    void landlordCanAccessOwnTenant() {
        assertThatCode(() -> policy.assertTenantVisible(1L, Role.LANDLORD, 1L, 9L))
                .doesNotThrowAnyException();
    }

    @Test
    void landlordCannotAccessAnotherLandlordsTenant() {
        assertThatThrownBy(() -> policy.assertTenantVisible(1L, Role.LANDLORD, 2L, 9L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void tenantCanAccessOwnLinkedRecord() {
        assertThatCode(() -> policy.assertTenantVisible(9L, Role.TENANT, 1L, 9L))
                .doesNotThrowAnyException();
    }

    @Test
    void tenantCannotAccessUnlinkedRecord() {
        assertThatThrownBy(() -> policy.assertTenantVisible(9L, Role.TENANT, 1L, 8L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void tenantCannotAccessRecordWithoutUserLink() {
        assertThatThrownBy(() -> policy.assertTenantVisible(9L, Role.TENANT, 1L, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void assertSelfAllowsOwnIdentity() {
        assertThatCode(() -> policy.assertSelf(5L, 5L)).doesNotThrowAnyException();
    }

    @Test
    void assertSelfRejectsOtherIdentity() {
        assertThatThrownBy(() -> policy.assertSelf(5L, 6L)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void landlordCanAccessOwnBuilding() {
        assertThatCode(() -> policy.assertBuildingAccess(1L, 1L)).doesNotThrowAnyException();
    }

    @Test
    void landlordCannotAccessAnotherLandlordsBuilding() {
        assertThatThrownBy(() -> policy.assertBuildingAccess(1L, 2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void nonOwnerUserCannotAccessBuilding() {
        assertThatThrownBy(() -> policy.assertBuildingAccess(9L, 1L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
