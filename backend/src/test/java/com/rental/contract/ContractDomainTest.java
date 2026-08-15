package com.rental.contract.domain;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * Contract lifecycle rules (approved Phase 3 decisions): inclusive calendar-day
 * effective range, derived status (ACTIVE/EXPIRED/TERMINATED), editing and
 * termination mutations.
 */
class ContractDomainTest {

    private final LocalDate start = LocalDate.of(2026, 8, 1);
    private final LocalDate end = LocalDate.of(2026, 8, 31);

    private Contract contract() {
        return new Contract(1L, start, end, new BigDecimal("2500000"), new BigDecimal("2500000"), 5, 7L);
    }

    @Test
    void inclusiveCalendarDayEndDateIsEffectiveEndWhenNotTerminated() {
        assertThat(contract().effectiveEndDate()).isEqualTo(end);
    }

    @Test
    void effectiveStatusIsActiveBeforeAndOnEndDate() {
        Contract c = contract();
        assertThat(c.effectiveStatus(LocalDate.of(2026, 8, 1))).isEqualTo(ContractStatus.ACTIVE);
        assertThat(c.effectiveStatus(LocalDate.of(2026, 8, 31))).isEqualTo(ContractStatus.ACTIVE);
    }

    @Test
    void effectiveStatusIsExpiredAfterEndDate() {
        assertThat(contract().effectiveStatus(LocalDate.of(2026, 9, 1))).isEqualTo(ContractStatus.EXPIRED);
    }

    @Test
    void effectiveStatusIsTerminatedAfterTermination() {
        Contract c = contract();
        c.terminate(LocalDate.of(2026, 8, 15), "relocation");
        assertThat(c.effectiveStatus(LocalDate.of(2026, 8, 20))).isEqualTo(ContractStatus.TERMINATED);
        assertThat(c.effectiveStatus(LocalDate.of(2026, 9, 1))).isEqualTo(ContractStatus.TERMINATED);
    }

    @Test
    void terminationDateBecomesEffectiveEnd() {
        Contract c = contract();
        c.terminate(LocalDate.of(2026, 8, 15), "relocation");
        assertThat(c.effectiveEndDate()).isEqualTo(LocalDate.of(2026, 8, 15));
        assertThat(c.isTerminated()).isTrue();
        assertThat(c.getTerminationReason()).isEqualTo("relocation");
    }

    @Test
    void updateMutatesEditableFieldsOnly() {
        Contract c = contract();
        c.update(new BigDecimal("3000000"), new BigDecimal("2000000"), 10, LocalDate.of(2026, 10, 31));
        assertThat(c.getRentAmount()).isEqualByComparingTo("3000000");
        assertThat(c.getAgreedDeposit()).isEqualByComparingTo("2000000");
        assertThat(c.getPaymentDay()).isEqualTo(10);
        assertThat(c.getEndDate()).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(c.getRoomId()).isEqualTo(1L);
        assertThat(c.getStartDate()).isEqualTo(start);
    }
}
