package com.rental.billing.application;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.billing.api.AddLineItemRequest;
import com.rental.billing.api.CancelInvoiceRequest;
import com.rental.billing.api.InvoiceLineItemResponse;
import com.rental.billing.api.InvoiceListQuery;
import com.rental.billing.api.InvoiceResponse;
import com.rental.billing.api.UpdateLineItemRequest;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceLineItem;
import com.rental.billing.domain.InvoiceLineType;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.billing.infrastructure.InvoiceLineItemRepository;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.ContractNotFoundException;
import com.rental.common.error.InvoiceAlreadyIssuedException;
import com.rental.common.error.InvoiceCancelNotAllowedException;
import com.rental.common.error.InvoiceEmptyException;
import com.rental.common.error.InvoiceLineItemInvalidException;
import com.rental.common.error.InvoiceLineItemNotFoundException;
import com.rental.common.error.InvoiceNotFoundException;
import com.rental.common.error.InvoiceNotEditableException;
import com.rental.common.error.InvoiceRegenerateInvalidException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.common.error.TenantNotFoundException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.notification.application.NotificationService;
import com.rental.notification.domain.NotificationFactory;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;

/**
 * Invoice use cases (decisions 11/14). DRAFT invoices support manual-line
 * add/update/delete (INTERNET/OTHER only) and regenerate (recomputes auto
 * lines, keeps manual lines). ISSUED invoices are immutable in place;
 * cancellation requires a reason and frees the (contract, period) slot for a
 * replacement (decision 1). Totals are always recomputed from line items.
 */
@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineItemRepository lineItemRepository;
    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final TenantRepository tenantRepository;
    private final InvoiceLineComposer lineComposer;
    private final BillingAccess billingAccess;
    private final InvoiceCancelGuard invoiceCancelGuard;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final BuildingRepository buildingRepository;

    public InvoiceService(InvoiceRepository invoiceRepository, InvoiceLineItemRepository lineItemRepository,
            ContractRepository contractRepository, ContractTenantRepository contractTenantRepository,
            RoomRepository roomRepository, TenantRepository tenantRepository,
            InvoiceLineComposer lineComposer, BillingAccess billingAccess, InvoiceCancelGuard invoiceCancelGuard,
            NotificationService notificationService, AuditLogService auditLogService,
            BuildingRepository buildingRepository) {
        this.invoiceRepository = invoiceRepository;
        this.lineItemRepository = lineItemRepository;
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.tenantRepository = tenantRepository;
        this.lineComposer = lineComposer;
        this.billingAccess = billingAccess;
        this.invoiceCancelGuard = invoiceCancelGuard;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.buildingRepository = buildingRepository;
    }

    @Transactional(readOnly = true)
    public Page<InvoiceResponse> list(CurrentUser caller, InvoiceListQuery query, Pageable pageable) {
        if (caller.role() == Role.TENANT) {
            Page<Invoice> page = invoiceRepository
                    .listForTenant(caller.id(), query.billingPeriod(), query.status(), pageable);
            Map<Long, RoomRef> refs = roomRefs(page.getContent());
            return page.map(i -> toResponse(i, List.of(), refs.get(i.getId())));
        }
        if (query.buildingId() != null) {
            billingAccess.requireBuildingManagedByLandlord(caller, query.buildingId());
        }
        if (query.roomId() != null) {
            billingAccess.requireRoomManagedByLandlord(caller, query.roomId());
        }
        if (query.contractId() != null) {
            billingAccess.requireContractManagedByLandlord(caller, query.contractId());
        }
        if (query.tenantId() != null) {
            tenantRepository.findByIdAndCreatedBy(query.tenantId(), caller.id())
                    .orElseThrow(TenantNotFoundException::new);
        }
        Page<Invoice> page = invoiceRepository.listByOwner(caller.id(), query.buildingId(), query.roomId(), query.contractId(),
                query.tenantId(), query.billingPeriod(), query.status(), pageable);
        Map<Long, RoomRef> refs = roomRefs(page.getContent());
        return page.map(i -> toResponse(i, List.of(), refs.get(i.getId())));
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(CurrentUser caller, long id) {
        Invoice invoice = billingAccess.requireInvoiceVisible(caller, id);
        return toResponse(invoice, lineItemRepository.findByInvoiceIdOrderByIdAsc(id));
    }

    @Transactional(readOnly = true)
    public Page<InvoiceResponse> listByContract(CurrentUser caller, long contractId, Pageable pageable) {
        billingAccess.requireContractVisible(caller, contractId);
        Page<Invoice> page = invoiceRepository.findByContractIdOrderByBillingPeriodDesc(contractId, pageable);
        Map<Long, RoomRef> refs = roomRefs(page.getContent());
        return page.map(i -> toResponse(i, List.of(), refs.get(i.getId())));
    }

    @Transactional
    public InvoiceResponse issue(CurrentUser caller, long id) {
        Invoice invoice = billingAccess.requireInvoiceManagedByLandlord(caller, id);
        if (!invoice.isDraft()) {
            throw new InvoiceAlreadyIssuedException();
        }
        if (lineItemRepository.findByInvoiceIdOrderByIdAsc(id).isEmpty()) {
            throw new InvoiceEmptyException();
        }
        InvoiceResponse before = toResponse(invoice, List.of());
        invoice.issue();
        invoiceRepository.save(invoice);
        InvoiceResponse after = toResponse(invoice, List.of());
        auditLogService.record(caller.id(), "INVOICE_ISSUE", "invoice", id, before, after);
        notifyInvoiceIssued(invoice);
        return after;
    }

    /**
     * Phase 7 notification trigger (approved decision 6/7; spec section 31):
     * INVOICE_ISSUED to every tenant user linked to the invoice's contract,
     * created inside the same transaction. Offline tenants (no User) get none.
     */
    private void notifyInvoiceIssued(Invoice invoice) {
        Room room = roomRepository.findById(invoice.getRoomId()).orElse(null);
        if (room == null) {
            return;
        }
        for (Long userId : contractTenantRepository.findUserIdsByContractId(invoice.getContractId())) {
            notificationService.create(NotificationFactory.invoiceIssued(userId, null,
                    invoice.getBillingPeriod(), invoice.getTotal(), room.getRoomCode(), invoice.getId()));
        }
    }

    @Transactional
    public InvoiceResponse cancel(CurrentUser caller, long id, CancelInvoiceRequest request) {
        // Lock the invoice row first so a concurrent payment allocation and this
        // cancellation cannot both proceed (Phase 6 double-spend/cancel race).
        Invoice invoice = billingAccess.requireInvoiceManagedByLandlord(caller, id);
        Invoice locked = invoiceRepository.findByIdForUpdate(id).orElseThrow(InvoiceNotFoundException::new);
        if (locked.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelNotAllowedException();
        }
        invoiceCancelGuard.assertNoLiveAllocations(locked.getId());
        InvoiceResponse before = toResponse(locked, List.of());
        locked.cancel(request.reason().trim());
        invoiceRepository.save(locked);
        InvoiceResponse after = toResponse(locked, List.of());
        auditLogService.record(caller.id(), "INVOICE_CANCEL", "invoice", id, before, after);
        return after;
    }

    @Transactional
    public InvoiceResponse regenerate(CurrentUser caller, long id) {
        Invoice invoice = requireDraftInvoice(caller, id);
        List<InvoiceLineItem> existing = lineItemRepository.findByInvoiceIdOrderByIdAsc(id);
        List<InvoiceLineItem> manual = existing.stream().filter(l -> !l.isAutoGenerated()).toList();
        lineItemRepository.deleteAll(existing.stream().filter(InvoiceLineItem::isAutoGenerated).toList());

        Contract contract = contractRepository.findById(invoice.getContractId())
                .orElseThrow(ContractNotFoundException::new);
        Room room = roomRepository.findById(invoice.getRoomId()).orElseThrow(RoomNotFoundException::new);
        List<InvoiceLineItem> auto;
        try {
            auto = lineComposer.compose(contract, room, invoice.getBillingPeriod());
        } catch (com.rental.common.error.BillingDataIncompleteException e) {
            throw new InvoiceRegenerateInvalidException();
        }
        for (InvoiceLineItem line : auto) {
            lineItemRepository.save(new InvoiceLineItem(id, line.getType(), line.getDescription(),
                    line.getQuantity(), line.getUnit(), line.getUnitPrice(), line.getRawAmount(), line.getAmount(),
                    line.getSourceMeterReadingId(), line.getSourceUtilityRateId(),
                    line.getSourceMaintenanceRequestId()));
        }
        recomputeTotals(invoice);
        InvoiceResponse after = toResponse(invoice, lineItemRepository.findByInvoiceIdOrderByIdAsc(id));
        auditLogService.record(caller.id(), "INVOICE_REGENERATE", "invoice", id, null, after);
        return after;
    }

    @Transactional
    public InvoiceResponse addLineItem(CurrentUser caller, long id, AddLineItemRequest request) {
        Invoice invoice = requireDraftInvoice(caller, id);
        if (request.type() != InvoiceLineType.INTERNET && request.type() != InvoiceLineType.OTHER) {
            throw new InvoiceLineItemInvalidException("Only INTERNET or OTHER lines can be added manually");
        }
        BigDecimal entered = money(request.amount());
        BigDecimal amount = com.rental.billing.domain.BillingRules.roundToNearestThousand(entered);
        InvoiceLineItem line = lineItemRepository.save(new InvoiceLineItem(id, request.type(),
                request.description().trim(), BigDecimal.ONE, "UNIT", entered, entered, amount, null, null, null));
        recomputeTotals(invoice);
        auditLogService.record(caller.id(), "INVOICE_LINE_ITEM_CREATE", "invoice_line_item", line.getId(), null,
                toLineResponse(line));
        return toResponse(invoice, lineItemRepository.findByInvoiceIdOrderByIdAsc(id));
    }

    @Transactional
    public InvoiceResponse updateLineItem(CurrentUser caller, long id, long lineItemId,
            UpdateLineItemRequest request) {
        Invoice invoice = requireDraftInvoice(caller, id);
        InvoiceLineItem line = requireManualLine(id, lineItemId);
        InvoiceLineItemResponse before = toLineResponse(line);
        BigDecimal entered = money(request.amount());
        BigDecimal amount = com.rental.billing.domain.BillingRules.roundToNearestThousand(entered);
        line.updateManual(request.description().trim(), entered, amount);
        lineItemRepository.save(line);
        recomputeTotals(invoice);
        auditLogService.record(caller.id(), "INVOICE_LINE_ITEM_UPDATE", "invoice_line_item", line.getId(), before,
                toLineResponse(line));
        return toResponse(invoice, lineItemRepository.findByInvoiceIdOrderByIdAsc(id));
    }

    @Transactional
    public InvoiceResponse deleteLineItem(CurrentUser caller, long id, long lineItemId) {
        Invoice invoice = requireDraftInvoice(caller, id);
        InvoiceLineItem line = requireManualLine(id, lineItemId);
        InvoiceLineItemResponse before = toLineResponse(line);
        lineItemRepository.delete(line);
        recomputeTotals(invoice);
        auditLogService.record(caller.id(), "INVOICE_LINE_ITEM_DELETE", "invoice_line_item", line.getId(), before,
                null);
        return toResponse(invoice, lineItemRepository.findByInvoiceIdOrderByIdAsc(id));
    }

    private Invoice requireDraftInvoice(CurrentUser caller, long id) {
        Invoice invoice = billingAccess.requireInvoiceManagedByLandlord(caller, id);
        if (!invoice.isDraft()) {
            throw new InvoiceNotEditableException();
        }
        return invoice;
    }

    private InvoiceLineItem requireManualLine(long invoiceId, long lineItemId) {
        InvoiceLineItem line = lineItemRepository.findById(lineItemId)
                .orElseThrow(InvoiceLineItemNotFoundException::new);
        if (!line.getInvoiceId().equals(invoiceId)) {
            throw new InvoiceLineItemNotFoundException();
        }
        if (line.isAutoGenerated()) {
            throw new InvoiceLineItemInvalidException("Auto-generated lines cannot be edited manually");
        }
        return line;
    }

    private void recomputeTotals(Invoice invoice) {
        List<InvoiceLineItem> lines = lineItemRepository.findByInvoiceIdOrderByIdAsc(invoice.getId());
        BigDecimal subtotal = lines.stream().map(l -> l.getRawAmount() != null ? l.getRawAmount() : l.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = lines.stream().map(InvoiceLineItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        invoice.updateTotals(subtotal, total);
        invoiceRepository.save(invoice);
    }

    private BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private InvoiceResponse toResponse(Invoice invoice, List<InvoiceLineItem> lines) {
        return toResponse(invoice, lines, roomRef(invoice.getRoomId()));
    }

    private InvoiceResponse toResponse(Invoice invoice, List<InvoiceLineItem> lines, RoomRef ref) {
        return new InvoiceResponse(invoice.getId(), invoice.getContractId(), invoice.getRoomId(),
                ref == null ? null : ref.buildingId(), ref == null ? null : ref.buildingName(),
                ref == null ? null : ref.buildingAddress(), ref == null ? null : ref.roomCode(),
                invoice.getBillingPeriod(), invoice.getIssueDate(), invoice.getDueDate(), invoice.getStatus(),
                money(invoice.getSubtotal()), money(invoice.getTotal()), money(invoice.getPaidAmount()),
                money(invoice.outstanding()), invoice.getFinalizedAt(), invoice.getCancelledAt(),
                invoice.getCancellationReason(), lines.stream().map(this::toLineResponse).toList(),
                invoice.getCreatedAt(), invoice.getUpdatedAt());
    }

    /** Room + building context shown on the invoice read model (list + detail). */
    private record RoomRef(Long buildingId, String buildingName, String buildingAddress, String roomCode) {
    }

    private RoomRef roomRef(long roomId) {
        return roomRepository.findById(roomId).map(room -> buildingRef(room)).orElse(null);
    }

    /**
     * Batch resolve room code + building name for a page of invoices so list
     * endpoints avoid N+1 room/building lookups.
     */
    private Map<Long, RoomRef> roomRefs(List<Invoice> invoices) {
        List<Long> roomIds = invoices.stream().map(Invoice::getRoomId).distinct().toList();
        if (roomIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Room> rooms = roomRepository.findAllById(roomIds).stream()
                .collect(Collectors.toMap(Room::getId, r -> r));
        List<Long> buildingIds = rooms.values().stream().map(Room::getBuildingId).distinct().toList();
        Map<Long, Building> buildings = buildingIds.isEmpty() ? Map.of()
                : buildingRepository.findAllById(buildingIds).stream()
                        .collect(Collectors.toMap(Building::getId, b -> b));
        Map<Long, RoomRef> result = new HashMap<>();
        rooms.forEach((roomId, room) -> {
            Building building = buildings.get(room.getBuildingId());
            result.put(roomId, toRoomRef(building, room));
        });
        return result;
    }

    private RoomRef buildingRef(Room room) {
        Building building = room.getBuildingId() == null ? null
                : buildingRepository.findById(room.getBuildingId()).orElse(null);
        return toRoomRef(building, room);
    }

    private RoomRef toRoomRef(Building building, Room room) {
        return new RoomRef(building == null ? null : building.getId(),
                building == null ? null : building.getName(),
                building == null ? null : formatAddress(building), room.getRoomCode());
    }

    private String formatAddress(Building building) {
        return java.util.stream.Stream.of(building.getAddressLine1(), building.getWard(), building.getDistrict(),
                building.getCity()).filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(", "));
    }

    private InvoiceLineItemResponse toLineResponse(InvoiceLineItem line) {
        return new InvoiceLineItemResponse(line.getId(), line.getType(), line.getDescription(),
                num(line.getQuantity()), line.getUnit(), money(line.getUnitPrice()), money(line.getRawAmount()),
                money(line.getAmount()), line.getSourceMeterReadingId(), line.getSourceUtilityRateId(),
                line.getSourceMaintenanceRequestId());
    }

    private String money(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private String num(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}
