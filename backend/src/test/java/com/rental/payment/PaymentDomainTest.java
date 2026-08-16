package com.rental.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.common.error.PaymentExceedsOutstandingException;
import com.rental.payment.domain.PaymentRules;
import com.rental.payment.domain.PaymentWaterfall;

/**
 * Pure unit tests for Phase 6 payment domain rules (no DB): whole-VND money
 * validation, deterministic oldest-debt-first waterfall ordering, no-spill
 * overpayment rejection, and the invoice paid_amount/status state machine
 * (apply/reverse/recompute). The paid_amount counter invariant
 * (paid_amount == sum of RECORDED allocations, status recomputed from
 * (paid_amount, total)) is the heart of the approved Phase 6 decisions.
 */
class PaymentDomainTest {

    private Invoice invoice(long id, LocalDate dueDate, BigDecimal total, BigDecimal paid) {
        Invoice invoice = new Invoice(1L, 1L, YearMonth.of(2026, 8), LocalDate.of(2026, 8, 1), dueDate, total, total, 1L);
        ReflectionTestUtils.setField(invoice, "id", id);
        invoice.issue();
        if (paid.signum() > 0) {
            invoice.applyAllocation(paid);
        }
        return invoice;
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 9, day);
    }

    @Test
    void wholeVndValidationAcceptsIntegersAndRejectsFractional() {
        assertThat(PaymentRules.isValidWholeVndAmount(new BigDecimal("1000000"))).isTrue();
        assertThat(PaymentRules.isValidWholeVndAmount(new BigDecimal("1"))).isTrue();
        assertThat(PaymentRules.isValidWholeVndAmount(new BigDecimal("1000000.00"))).isTrue();
        assertThat(PaymentRules.isValidWholeVndAmount(new BigDecimal("1000000.50"))).isFalse();
        assertThat(PaymentRules.isValidWholeVndAmount(new BigDecimal("0"))).isFalse();
        assertThat(PaymentRules.isValidWholeVndAmount(new BigDecimal("-5"))).isFalse();
        assertThat(PaymentRules.isValidWholeVndAmount(null)).isFalse();
    }

    @Test
    void waterfallOrdersOldestDueFirstThenBillingPeriodThenId() {
        Invoice newest = invoice(3L, day(30), new BigDecimal("1000000"), BigDecimal.ZERO);
        Invoice oldest = invoice(1L, day(5), new BigDecimal("1000000"), BigDecimal.ZERO);
        Invoice middle = invoice(2L, day(5), new BigDecimal("1000000"), BigDecimal.ZERO);
        List<PaymentWaterfall.Allocation> allocations =
                PaymentWaterfall.allocate(new BigDecimal("2500000"), List.of(newest, oldest, middle));
        assertThat(allocations).extracting(PaymentWaterfall.Allocation::invoiceId).containsExactly(1L, 2L, 3L);
        assertThat(allocations).extracting(PaymentWaterfall.Allocation::amount)
                .extracting(BigDecimal::toString)
                .containsExactly("1000000", "1000000", "500000");
    }

    @Test
    void waterfallSkipsPaidInvoicesAndThrowsWhenAmountExceedsOutstanding() {
        Invoice paid = invoice(1L, day(5), new BigDecimal("1000000"), new BigDecimal("1000000"));
        Invoice unpaid = invoice(2L, day(5), new BigDecimal("500000"), BigDecimal.ZERO);
        List<PaymentWaterfall.Allocation> allocations =
                PaymentWaterfall.allocate(new BigDecimal("500000"), List.of(paid, unpaid));
        assertThat(allocations).hasSize(1);
        assertThat(allocations.get(0).invoiceId()).isEqualTo(2L);
        assertThat(allocations.get(0).amount()).isEqualByComparingTo("500000");

        assertThatThrownBy(() -> PaymentWaterfall.allocate(new BigDecimal("500001"), List.of(paid, unpaid)))
                .isInstanceOf(PaymentExceedsOutstandingException.class);
    }

    @Test
    void applyAllocationTransitionsToPartialThenPaid() {
        Invoice invoice = invoice(1L, day(5), new BigDecimal("1000000"), BigDecimal.ZERO);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.ISSUED);

        invoice.applyAllocation(new BigDecimal("400000"));
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("400000");
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
        assertThat(invoice.outstanding()).isEqualByComparingTo("600000");

        invoice.applyAllocation(new BigDecimal("600000"));
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.outstanding()).isEqualByComparingTo("0");
    }

    @Test
    void overpayingOrAllocatingToPaidInvoiceIsRejected() {
        Invoice invoice = invoice(1L, day(5), new BigDecimal("1000000"), new BigDecimal("900000"));
        assertThatThrownBy(() -> invoice.applyAllocation(new BigDecimal("200000")))
                .isInstanceOf(IllegalStateException.class);
        invoice.applyAllocation(new BigDecimal("100000"));
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThatThrownBy(() -> invoice.applyAllocation(new BigDecimal("1")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reversalRestoresStatusAndBalance() {
        Invoice invoice = invoice(1L, day(5), new BigDecimal("1000000"), new BigDecimal("1000000"));
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);

        invoice.reverseAllocation(new BigDecimal("600000"));
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("400000");
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);

        invoice.reverseAllocation(new BigDecimal("400000"));
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("0");
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.ISSUED);

        assertThatThrownBy(() -> invoice.reverseAllocation(new BigDecimal("1")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void draftAndCancelledInvoicesRejectAllocations() {
        Invoice draft = new Invoice(1L, 1L, YearMonth.of(2026, 8), LocalDate.of(2026, 8, 1), day(5),
                new BigDecimal("1000000"), new BigDecimal("1000000"), 1L);
        assertThatThrownBy(() -> draft.applyAllocation(new BigDecimal("1")))
                .isInstanceOf(IllegalStateException.class);

        Invoice cancelled = invoice(1L, day(5), new BigDecimal("1000000"), BigDecimal.ZERO);
        cancelled.cancel("test");
        assertThatThrownBy(() -> cancelled.applyAllocation(new BigDecimal("1")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cancelled.reverseAllocation(new BigDecimal("1")))
                .isInstanceOf(IllegalStateException.class);
    }
}