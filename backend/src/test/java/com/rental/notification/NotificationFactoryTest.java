package com.rental.notification;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import com.rental.notification.domain.Notification;
import com.rental.notification.domain.NotificationDraft;
import com.rental.notification.domain.NotificationFactory;
import com.rental.notification.domain.NotificationType;

/**
 * Phase 7 notification factory + entity invariants (approved decisions 6/7/8):
 * the four trigger drafts, whole-VND body rendering, and idempotent mark-read.
 * Pure unit tests, no Spring.
 */
class NotificationFactoryTest {

    @Test
    void invoiceIssuedDraftCarriesInvoiceRef() {
        NotificationDraft draft = NotificationFactory.invoiceIssued(10L, 5L, YearMonth.of(2026, 8),
                new BigDecimal("1200000"), "101", 42L);
        assertThat(draft.recipientUserId()).isEqualTo(10L);
        assertThat(draft.recipientTenantId()).isEqualTo(5L);
        assertThat(draft.type()).isEqualTo(NotificationType.INVOICE_ISSUED);
        assertThat(draft.refType()).isEqualTo("INVOICE");
        assertThat(draft.refId()).isEqualTo(42L);
        assertThat(draft.body()).contains("2026-08").contains("1200000 VND").contains("room 101");
    }

    @Test
    void paymentReceivedDraftCarriesPaymentRef() {
        NotificationDraft draft = NotificationFactory.paymentReceived(10L, 5L, YearMonth.of(2026, 8),
                new BigDecimal("500000"), "101", 7L);
        assertThat(draft.type()).isEqualTo(NotificationType.PAYMENT_RECEIVED);
        assertThat(draft.refType()).isEqualTo("PAYMENT");
        assertThat(draft.refId()).isEqualTo(7L);
        assertThat(draft.body()).contains("500000 VND");
    }

    @Test
    void maintenanceStatusDraftCarriesRequestRef() {
        NotificationDraft draft = NotificationFactory.maintenanceStatus(10L, 5L, "101",
                "IN_PROGRESS", 9L);
        assertThat(draft.type()).isEqualTo(NotificationType.MAINTENANCE_STATUS);
        assertThat(draft.refType()).isEqualTo("MAINTENANCE_REQUEST");
        assertThat(draft.refId()).isEqualTo(9L);
        assertThat(draft.body()).contains("room 101").contains("IN_PROGRESS");
    }

    @Test
    void wholeVndRenderingAvoidsScientificNotation() {
        assertThat(NotificationFactory.vnd(new BigDecimal("500000"))).isEqualTo("500000 VND");
        assertThat(NotificationFactory.vnd(new BigDecimal("1200000"))).isEqualTo("1200000 VND");
    }

    @Test
    void markReadIsIdempotent() {
        Notification notification = new Notification(10L, 5L, NotificationType.MAINTENANCE_STATUS,
                "t", "b", "MAINTENANCE_REQUEST", 9L);
        assertThat(notification.isRead()).isFalse();
        notification.markRead();
        assertThat(notification.isRead()).isTrue();
        Notification firstReadAt = notification;
        notification.markRead();
        assertThat(notification.getReadAt()).isEqualTo(firstReadAt.getReadAt());
    }
}