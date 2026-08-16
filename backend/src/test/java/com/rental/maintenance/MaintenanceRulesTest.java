package com.rental.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import com.rental.maintenance.domain.MaintenanceCategory;
import com.rental.maintenance.domain.MaintenancePriority;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.domain.MaintenanceRules;
import com.rental.maintenance.domain.MaintenanceStatus;

/**
 * Phase 7 domain rules (approved decisions 3/4/13): the strict maintenance
 * state machine, terminal-state behavior, reason/cost invariants. Pure unit
 * tests, no Spring.
 */
class MaintenanceRulesTest {

    @Test
    void linearWorkflowIsAllowed() {
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.SUBMITTED, MaintenanceStatus.ASSIGNED)).isTrue();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.ASSIGNED, MaintenanceStatus.IN_PROGRESS)).isTrue();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.IN_PROGRESS, MaintenanceStatus.COMPLETED)).isTrue();
    }

    @Test
    void rejectAndCancelAllowedFromEveryNonTerminalState() {
        for (MaintenanceStatus from : new MaintenanceStatus[] {
                MaintenanceStatus.SUBMITTED, MaintenanceStatus.ASSIGNED, MaintenanceStatus.IN_PROGRESS}) {
            assertThat(MaintenanceRules.canTransition(from, MaintenanceStatus.REJECTED)).isTrue();
            assertThat(MaintenanceRules.canTransition(from, MaintenanceStatus.CANCELLED)).isTrue();
        }
    }

    @Test
    void skippedAndBackwardTransitionsAreRejected() {
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.SUBMITTED, MaintenanceStatus.IN_PROGRESS)).isFalse();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.SUBMITTED, MaintenanceStatus.COMPLETED)).isFalse();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.ASSIGNED, MaintenanceStatus.SUBMITTED)).isFalse();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.COMPLETED, MaintenanceStatus.IN_PROGRESS)).isFalse();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.REJECTED, MaintenanceStatus.SUBMITTED)).isFalse();
    }

    @Test
    void sameStatusIsNotATransition() {
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.SUBMITTED, MaintenanceStatus.SUBMITTED)).isFalse();
        assertThat(MaintenanceRules.canTransition(MaintenanceStatus.ASSIGNED, MaintenanceStatus.ASSIGNED)).isFalse();
    }

    @Test
    void terminalStatesAcceptNothing() {
        assertThat(MaintenanceRules.isTerminal(MaintenanceStatus.COMPLETED)).isTrue();
        assertThat(MaintenanceRules.isTerminal(MaintenanceStatus.REJECTED)).isTrue();
        assertThat(MaintenanceRules.isTerminal(MaintenanceStatus.CANCELLED)).isTrue();
        assertThat(MaintenanceRules.isTerminal(MaintenanceStatus.SUBMITTED)).isFalse();
        assertThat(MaintenanceRules.isTerminal(MaintenanceStatus.IN_PROGRESS)).isFalse();
    }

    @Test
    void entityTransitionsThroughTheWorkflow() {
        MaintenanceRequest request = request();
        assertThat(request.getStatus()).isEqualTo(MaintenanceStatus.SUBMITTED);
        request.assign(9L);
        assertThat(request.getAssignedTo()).isEqualTo(9L);
        request.start();
        assertThat(request.getStatus()).isEqualTo(MaintenanceStatus.IN_PROGRESS);
        request.complete(new BigDecimal("500000"), true, LocalDate.of(2026, 8, 16));
        assertThat(request.getStatus()).isEqualTo(MaintenanceStatus.COMPLETED);
        assertThat(request.getCost()).isEqualByComparingTo("500000");
        assertThat(request.isChargeToTenant()).isTrue();
        assertThat(request.getResolvedAt()).isEqualTo(LocalDate.of(2026, 8, 16));
    }

    @Test
    void completeWithChargeRequiresPositiveCost() {
        MaintenanceRequest request = request();
        request.assign(9L);
        request.start();
        assertThatThrownBy(() -> request.complete(null, true, LocalDate.of(2026, 8, 16)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void completeWithoutChargeAllowsNoCost() {
        MaintenanceRequest request = request();
        request.assign(9L);
        request.start();
        request.complete(null, false, LocalDate.of(2026, 8, 16));
        assertThat(request.getCost()).isNull();
        assertThat(request.isChargeToTenant()).isFalse();
    }

    @Test
    void terminalRequestRejectsFurtherTransitions() {
        MaintenanceRequest request = request();
        request.reject("Too expensive", LocalDate.of(2026, 8, 16));
        assertThat(request.getStatus()).isEqualTo(MaintenanceStatus.REJECTED);
        assertThat(request.getStatusReason()).isEqualTo("Too expensive");
        assertThat(request.isResolved()).isTrue();
        assertThatThrownBy(() -> request.start()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> request.cancel("nope", LocalDate.of(2026, 8, 17)))
                .isInstanceOf(IllegalStateException.class);
    }

    private MaintenanceRequest request() {
        return new MaintenanceRequest(1L, 5L, MaintenanceCategory.PLUMBING, MaintenancePriority.HIGH,
                "Leaking pipe", 9L);
    }
}