package com.rental.billing.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.billing.api.GenerateInvoicesRequest;
import com.rental.billing.api.GenerateInvoicesResponse;
import com.rental.billing.api.GenerateInvoicesResponse.FailEntry;
import com.rental.billing.api.GenerateInvoicesResponse.InvoiceSummary;
import com.rental.billing.api.GenerateInvoicesResponse.SkipEntry;
import com.rental.billing.domain.BillingRules;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceAdjustment;
import com.rental.billing.domain.InvoiceLineItem;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.billing.infrastructure.InvoiceAdjustmentRepository;
import com.rental.billing.infrastructure.InvoiceLineItemRepository;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.BillingDataIncompleteException;
import com.rental.common.error.InvoiceAlreadyExistsException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;

/**
 * Deterministic monthly invoice generation (decision 1/12). Idempotent: the
 * application pre-check skips existing invoices and the DB partial unique index
 * (contract_id, billing_period) WHERE status <> 'CANCELLED' is the concurrency
 * backstop -- a genuine race surfaces as {@link InvoiceAlreadyExistsException}
 * (409) and a retry completes. Per-contract data failures (missing/DRAFT
 * reading, missing rate) are collected as failed entries, never as partial
 * invoices. A cancelled predecessor for the same period is linked to the new
 * replacement via invoice_adjustment (decision 1).
 */
@Service
public class InvoiceGenerationService {

    private final ContractRepository contractRepository;
    private final RoomRepository roomRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineItemRepository lineItemRepository;
    private final InvoiceAdjustmentRepository adjustmentRepository;
    private final InvoiceLineComposer lineComposer;
    private final BillingAccess billingAccess;
    private final AuditLogService auditLogService;

    public InvoiceGenerationService(ContractRepository contractRepository, RoomRepository roomRepository,
            InvoiceRepository invoiceRepository, InvoiceLineItemRepository lineItemRepository,
            InvoiceAdjustmentRepository adjustmentRepository, InvoiceLineComposer lineComposer,
            BillingAccess billingAccess, AuditLogService auditLogService) {
        this.contractRepository = contractRepository;
        this.roomRepository = roomRepository;
        this.invoiceRepository = invoiceRepository;
        this.lineItemRepository = lineItemRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.lineComposer = lineComposer;
        this.billingAccess = billingAccess;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public GenerateInvoicesResponse generate(CurrentUser caller, GenerateInvoicesRequest request) {
        YearMonth period = request.billingPeriod();
        if (request.buildingId() != null) {
            billingAccess.requireBuildingManagedByLandlord(caller, request.buildingId());
        }
        LocalDate firstDay = period.atDay(1);
        LocalDate lastDay = period.atEndOfMonth();
        List<Contract> contracts = contractRepository.findBillableForPeriod(caller.id(), firstDay, lastDay,
                request.buildingId());

        List<InvoiceSummary> generated = new ArrayList<>();
        List<SkipEntry> skipped = new ArrayList<>();
        List<FailEntry> failed = new ArrayList<>();

        for (Contract contract : contracts) {
            if (invoiceRepository.existsByContractIdAndBillingPeriodAndStatusNot(contract.getId(), period,
                    InvoiceStatus.CANCELLED)) {
                skipped.add(new SkipEntry(contract.getId(), contract.getRoomId(), "INVOICE_ALREADY_EXISTS"));
                continue;
            }
            try {
                Room room = roomRepository.findById(contract.getRoomId()).orElseThrow(RoomNotFoundException::new);
                List<InvoiceLineItem> lines = lineComposer.compose(contract, room, period);
                Invoice invoice = new Invoice(contract.getId(), contract.getRoomId(), period,
                        BillingRules.issueDate(period), BillingRules.dueDate(period, contract.getPaymentDay()),
                        sumRaw(lines), sumAmount(lines), caller.id());
                invoiceRepository.saveAndFlush(invoice);
                for (InvoiceLineItem line : lines) {
                    lineItemRepository.save(new InvoiceLineItem(invoice.getId(), line.getType(),
                            line.getDescription(), line.getQuantity(), line.getUnit(), line.getUnitPrice(),
                            line.getRawAmount(), line.getAmount(), line.getSourceMeterReadingId(),
                            line.getSourceUtilityRateId(), line.getSourceMaintenanceRequestId()));
                }
                linkReplacementIfCancelled(caller, contract, period, invoice);
                InvoiceSummary summary = summary(invoice);
                generated.add(summary);
                auditLogService.record(caller.id(), "INVOICE_GENERATE", "invoice", invoice.getId(), null, summary);
            } catch (BillingDataIncompleteException e) {
                failed.add(new FailEntry(contract.getId(), contract.getRoomId(), "BILLING_DATA_INCOMPLETE",
                        e.getMessage()));
            } catch (DataIntegrityViolationException e) {
                // True concurrent race against uq_invoice_contract_period: the
                // other transaction won. Re-throw so the request returns 409 and
                // a retry finds the invoice already present (idempotent).
                throw new InvoiceAlreadyExistsException();
            }
        }
        return new GenerateInvoicesResponse(period, generated, skipped, failed);
    }

    private void linkReplacementIfCancelled(CurrentUser caller, Contract contract, YearMonth period,
            Invoice replacement) {
        invoiceRepository.findLatestCancelled(contract.getId(), period).ifPresent(cancelled -> {
            InvoiceAdjustment adjustment = adjustmentRepository.save(new InvoiceAdjustment(cancelled.getId(),
                    replacement.getId(), "Replacement for cancelled invoice " + cancelled.getId(), caller.id()));
            auditLogService.record(caller.id(), "INVOICE_ADJUSTMENT_CREATE", "invoice_adjustment",
                    adjustment.getId(), null, adjustment);
        });
    }

    private BigDecimal sumRaw(List<InvoiceLineItem> lines) {
        return lines.stream().map(l -> l.getRawAmount() != null ? l.getRawAmount() : l.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumAmount(List<InvoiceLineItem> lines) {
        return lines.stream().map(InvoiceLineItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private InvoiceSummary summary(Invoice invoice) {
        return new InvoiceSummary(invoice.getId(), invoice.getContractId(), invoice.getRoomId(),
                invoice.getBillingPeriod(), invoice.getTotal().stripTrailingZeros().toPlainString());
    }
}
