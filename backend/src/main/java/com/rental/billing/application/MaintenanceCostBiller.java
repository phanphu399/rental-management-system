package com.rental.billing.application;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Component;
import com.rental.billing.domain.BillingRules;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceLineItem;
import com.rental.billing.domain.InvoiceLineType;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.billing.infrastructure.InvoiceLineItemRepository;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.maintenance.application.MaintenanceCostBillingPort;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.infrastructure.MaintenanceRequestRepository;

/**
 * Phase 7 maintenance-cost billing (approved decision 14; spec section 13).
 * Invoked inside the maintenance COMPLETE transaction, this targets the first
 * billing period whose month is >= the completion month and is covered by the
 * room's active contract, then adds (or reconciles) the OTHER line ONLY if that
 * invoice already exists as a DRAFT. An ISSUED/paid invoice is never mutated:
 * the charge defers to the next eligible period and is composed by
 * {@link InvoiceLineComposer} on the next generation. The implementation is
 * idempotent — the V18 partial unique index on
 * invoice_line_item.source_maintenance_request_id guarantees exactly-once even
 * under concurrent completion and regeneration.
 */
@Component
public class MaintenanceCostBiller implements MaintenanceCostBillingPort {

    private static final int MAX_FORWARD_MONTHS = 24;

    private final MaintenanceRequestRepository maintenanceRequests;
    private final ContractRepository contracts;
    private final InvoiceRepository invoices;
    private final InvoiceLineItemRepository lineItems;

    public MaintenanceCostBiller(MaintenanceRequestRepository maintenanceRequests, ContractRepository contracts,
            InvoiceRepository invoices, InvoiceLineItemRepository lineItems) {
        this.maintenanceRequests = maintenanceRequests;
        this.contracts = contracts;
        this.invoices = invoices;
        this.lineItems = lineItems;
    }

    @Override
    public void billOnCompletion(long maintenanceRequestId) {
        MaintenanceRequest request = maintenanceRequests.findById(maintenanceRequestId).orElse(null);
        if (request == null || request.getStatus() != com.rental.maintenance.domain.MaintenanceStatus.COMPLETED
                || !request.isChargeToTenant() || request.getResolvedAt() == null || request.getCost() == null) {
            return;
        }
        YearMonth completionMonth = YearMonth.from(request.getResolvedAt());
        for (int i = 0; i < MAX_FORWARD_MONTHS; i++) {
            YearMonth target = completionMonth.plusMonths(i);
            if (!contracts.existsActiveContractForPeriod(request.getRoomId(), target.atDay(1),
                    target.atEndOfMonth())) {
                continue;
            }
            Contract contract = contracts.findActiveForRoomAndPeriod(request.getRoomId(), target.atDay(1),
                    target.atEndOfMonth()).orElse(null);
            if (contract == null) {
                continue;
            }
            Invoice invoice = invoices
                    .findByContractIdAndBillingPeriodAndStatusNot(contract.getId(), target, InvoiceStatus.CANCELLED)
                    .orElse(null);
            if (invoice == null) {
                // No invoice yet for the target period: the composer bills this
                // request on the next generation (completion month <= period).
                return;
            }
            if (!invoice.isDraft()) {
                // Already ISSUED/paid: never mutate; defer to a later eligible period.
                continue;
            }
            addOrReconcile(invoice, request);
            return;
        }
    }

    private void addOrReconcile(Invoice invoice, MaintenanceRequest request) {
        BigDecimal cost = request.getCost();
        BigDecimal amount = BillingRules.roundToNearestThousand(cost);
        InvoiceLineItem existing = lineItems.findByInvoiceIdOrderByIdAsc(invoice.getId()).stream()
                .filter(l -> request.getId().equals(l.getSourceMaintenanceRequestId())).findFirst().orElse(null);
        if (existing != null) {
            existing.updateManual(InvoiceLineComposer.maintenanceDescription(request.getCategory(),
                    YearMonth.from(request.getResolvedAt())), cost, amount);
            lineItems.save(existing);
        } else {
            if (lineItems.existsBySourceMaintenanceRequestId(request.getId())) {
                return;
            }
            lineItems.save(new InvoiceLineItem(invoice.getId(), InvoiceLineType.OTHER,
                    InvoiceLineComposer.maintenanceDescription(request.getCategory(),
                            YearMonth.from(request.getResolvedAt())),
                    BigDecimal.ONE, "UNIT", cost, cost, amount, null, null, request.getId()));
        }
        List<InvoiceLineItem> all = lineItems.findByInvoiceIdOrderByIdAsc(invoice.getId());
        BigDecimal subtotal = all.stream()
                .map(l -> l.getRawAmount() != null ? l.getRawAmount() : l.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = all.stream().map(InvoiceLineItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        invoice.updateTotals(subtotal, total);
        invoices.save(invoice);
    }
}