package com.rental.payment.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import com.rental.billing.application.BillingAccess;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.InvoiceCancelledException;
import com.rental.common.error.InvoiceNotFoundException;
import com.rental.common.error.InvoiceNotPayableException;
import com.rental.common.error.PaymentAllocationInvalidException;
import com.rental.common.error.PaymentAlreadyReversedException;
import com.rental.common.error.PaymentAmountInvalidException;
import com.rental.common.error.PaymentDateInvalidException;
import com.rental.common.error.PaymentExceedsOutstandingException;
import com.rental.common.error.PaymentIdempotencyConflictException;
import com.rental.common.error.PaymentReversalReasonRequiredException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.notification.application.NotificationService;
import com.rental.notification.domain.NotificationFactory;
import com.rental.payment.api.PaymentResponse;
import com.rental.payment.api.RecordPaymentRequest;
import com.rental.payment.api.ReversePaymentRequest;
import com.rental.payment.domain.Payment;
import com.rental.payment.domain.PaymentAllocation;
import com.rental.payment.domain.PaymentRules;
import com.rental.payment.domain.PaymentWaterfall;
import com.rental.payment.infrastructure.PaymentAllocationRepository;
import com.rental.payment.infrastructure.PaymentRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;

/**
 * Payment recording and reversal (approved Phase 6 decisions). Recording is
 * idempotent per (created_by, idempotency_key): a replay returns the stored
 * payment 200; a key reused with a different payload is a 409
 * PAYMENT_IDEMPOTENCY_CONFLICT. Concurrent same-key races are broken by the DB
 * partial unique index; the loser surfaces 409 CONFLICT and a client retry with
 * the same key replays the winner's payment.
 *
 * <p>Every write path locks invoice rows PESSIMISTIC_WRITE in ascending id
 * order before touching paid_amount, so overlapping invoice sets never
 * deadlock and the paid_amount counter stays provably equal to the sum of
 * RECORDED allocations. Invoice statuses are recomputed from (paid_amount,
 * total) inside the same transaction (phase 5 decision 9 stays valid).
 */
@Service
public class PaymentService {

    private static final List<InvoiceStatus> PAYABLE = List.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIALLY_PAID);

    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentAccess paymentAccess;
    private final BillingAccess billingAccess;
    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final NotificationService notificationService;
    private final EntityManager entityManager;
    private final AuditLogService auditLogService;

    public PaymentService(PaymentRepository paymentRepository, PaymentAllocationRepository allocationRepository,
            InvoiceRepository invoiceRepository, PaymentAccess paymentAccess, BillingAccess billingAccess,
            ContractRepository contractRepository, ContractTenantRepository contractTenantRepository,
            RoomRepository roomRepository, NotificationService notificationService, EntityManager entityManager,
            AuditLogService auditLogService) {
        this.paymentRepository = paymentRepository;
        this.allocationRepository = allocationRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentAccess = paymentAccess;
        this.billingAccess = billingAccess;
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.notificationService = notificationService;
        this.entityManager = entityManager;
        this.auditLogService = auditLogService;
    }

    /**
     * Records a payment and fully allocates it. Replays the stored payment when
     * the same idempotency key is used again with a matching payload. Payments
     * are LANDLORD-only and ownership-scoped (payment -> contract -> room ->
     * building -> owner).
     */
    @Transactional
    public PaymentResponse record(CurrentUser caller, RecordPaymentRequest request, UUID idempotencyKey) {
        BigDecimal amount = parseAmount(request.amount());
        if (amount == null || !PaymentRules.isValidWholeVndAmount(amount)) {
            throw new PaymentAmountInvalidException("Amount must be a positive whole-VND number");
        }
        if (request.paymentDate().isAfter(LocalDate.now(ZoneOffset.UTC))) {
            throw new PaymentDateInvalidException();
        }

        paymentAccess.requireContractManagedByLandlord(caller, request.contractId());

        if (idempotencyKey != null) {
            Payment existing = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
            if (existing != null) {
                if (!existing.getCreatedBy().equals(caller.id())) {
                    throw new PaymentIdempotencyConflictException();
                }
                assertPayloadMatches(existing, request);
                return toResponse(existing, allocationsOf(existing.getId()));
            }
        }

        List<AllocationPlan> plans = buildAllocationPlan(caller.id(), request.contractId(), amount, request);

        Payment payment = new Payment(request.contractId(), amount, request.method(), request.reference(),
                request.notes(), request.paymentDate(), idempotencyKey, caller.id());
        paymentRepository.save(payment);
        long paymentId = payment.getId();

        List<PaymentAllocation> allocations = new ArrayList<>();
        for (AllocationPlan plan : plans) {
            PaymentAllocation allocation = new PaymentAllocation(paymentId, plan.invoice().getId(), plan.amount());
            allocationRepository.save(allocation);
            allocations.add(allocation);
            plan.invoice().applyAllocation(plan.amount());
            invoiceRepository.save(plan.invoice());
        }

        PaymentResponse response = toResponse(payment, allocations);
        auditLogService.record(caller.id(), "PAYMENT_CREATE", "payment", paymentId, Map.of(), response);
        notifyPaymentReceived(request.contractId(), plans.get(0).invoice().getBillingPeriod(), amount, paymentId);
        return response;
    }

    /**
     * Phase 7 notification trigger (approved decision 6/7; spec section 31):
     * PAYMENT_RECEIVED to every tenant user linked to the payment's contract,
     * created inside the same transaction as the allocation. Offline tenants
     * (no User) get none. Reversals are deliberately not notified.
     */
    private void notifyPaymentReceived(long contractId, java.time.YearMonth period, BigDecimal amount,
            long paymentId) {
        Contract contract = contractRepository.findById(contractId).orElse(null);
        if (contract == null) {
            return;
        }
        Room room = roomRepository.findById(contract.getRoomId()).orElse(null);
        if (room == null) {
            return;
        }
        for (Long userId : contractTenantRepository.findUserIdsByContractId(contractId)) {
            notificationService.create(NotificationFactory.paymentReceived(userId, null, period, amount,
                    room.getRoomCode(), paymentId));
        }
    }

    /** Reverses a RECORDED payment, restoring each invoice's paid_amount atomically. */
    @Transactional
    public PaymentResponse reverse(CurrentUser caller, long paymentId, ReversePaymentRequest request) {
        String reason = request.reason().trim();
        if (reason.isEmpty()) {
            throw new PaymentReversalReasonRequiredException();
        }
        Payment payment = paymentAccess.requirePaymentManagedByLandlord(caller, paymentId);
        if (payment.isReversed()) {
            throw new PaymentAlreadyReversedException();
        }
        List<PaymentAllocation> allocations = allocationsOf(paymentId);
        List<Long> invoiceIds = allocations.stream().map(PaymentAllocation::getInvoiceId).toList();
        List<Invoice> locked = invoiceIds.isEmpty() ? List.of()
                : invoiceRepository.findAllByIdForUpdate(invoiceIds);
        for (PaymentAllocation allocation : allocations) {
            Invoice invoice = findById(locked, allocation.getInvoiceId());
            invoice.reverseAllocation(allocation.getAmount());
            invoiceRepository.save(invoice);
        }
        PaymentResponse before = toResponse(payment, allocations);
        payment.reverse(reason);
        paymentRepository.save(payment);
        PaymentResponse after = toResponse(payment, allocations);
        auditLogService.record(caller.id(), "PAYMENT_REVERSE", "payment", paymentId, before, after);
        return after;
    }

    /** Role-aware single-payment read (landlord ownership or tenant party). */
    @Transactional(readOnly = true)
    public PaymentResponse get(CurrentUser caller, long paymentId) {
        Payment payment = paymentAccess.requirePaymentVisible(caller, paymentId);
        return toResponse(payment, allocationsOf(payment.getId()));
    }

    /** Payments of one contract, newest first (landlord-only). */
    @Transactional(readOnly = true)
    public Page<PaymentResponse> listByContract(CurrentUser caller, long contractId, Pageable pageable) {
        paymentAccess.requireContractManagedByLandlord(caller, contractId);
        Page<Payment> page = paymentRepository.findByContractIdOrderByCreatedAtDesc(contractId, pageable);
        List<Long> ids = page.getContent().stream().map(Payment::getId).toList();
        Map<Long, List<PaymentAllocation>> byPayment = ids.isEmpty() ? Map.of() : groupByPayment(ids);
        return page.map(p -> toResponse(p, byPayment.getOrDefault(p.getId(), List.of())));
    }

    /**
     * Payments allocated to one invoice (role-aware: landlord ownership or
     * tenant party). Includes RECORDED and REVERSED payments: the ledger is
     * append-only and reversals restore the invoice balance, so both must be
     * visible for a complete payment history.
     */
    @Transactional(readOnly = true)
    public List<PaymentResponse> listByInvoice(CurrentUser caller, long invoiceId) {
        billingAccess.requireInvoiceVisible(caller, invoiceId);
        List<PaymentAllocation> allocations = allocationRepository.findAllByInvoiceIdOrderByIdAsc(invoiceId);
        List<Long> paymentIds = allocations.stream().map(PaymentAllocation::getPaymentId).distinct().toList();
        if (paymentIds.isEmpty()) {
            return List.of();
        }
        Map<Long, List<PaymentAllocation>> byPayment = groupByPayment(paymentIds);
        return paymentRepository.findByIdIn(paymentIds).stream()
                .sorted(Comparator.comparing(Payment::getCreatedAt).reversed())
                .map(p -> toResponse(p, byPayment.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    // ------------------------------------------------------------------
    // allocation planning
    // ------------------------------------------------------------------

    private record AllocationPlan(Invoice invoice, BigDecimal amount) {
    }

    private List<AllocationPlan> buildAllocationPlan(Long callerId, long contractId, BigDecimal amount,
            RecordPaymentRequest request) {
        boolean hasAllocations = request.allocations() != null && !request.allocations().isEmpty();
        boolean hasInvoiceIds = request.invoiceIds() != null && !request.invoiceIds().isEmpty();
        if (hasAllocations) {
            if (hasInvoiceIds) {
                throw new PaymentAllocationInvalidException("Cannot combine invoiceIds with explicit allocations");
            }
            return planExplicit(contractId, amount, request.allocations());
        }
        return planWaterfall(contractId, amount, hasInvoiceIds ? request.invoiceIds() : null);
    }

    /**
     * Explicit allocation mode: restricted exactly to the given invoices, no
     * spill. Payment amount must equal the sum of allocations; any allocation
     * beyond an invoice's outstanding is a 409 PAYMENT_EXCEEDS_OUTSTANDING.
     */
    private List<AllocationPlan> planExplicit(long contractId, BigDecimal amount,
            List<RecordPaymentRequest.AllocationRequest> allocations) {
        Map<Long, BigDecimal> byInvoice = new HashMap<>();
        for (RecordPaymentRequest.AllocationRequest allocation : allocations) {
            BigDecimal allocAmount = parseAmount(allocation.amount());
            if (allocAmount == null || !PaymentRules.isValidWholeVndAllocation(allocAmount)) {
                throw new PaymentAllocationInvalidException("Allocation amount must be a positive whole-VND number");
            }
            if (byInvoice.putIfAbsent(allocation.invoiceId(), allocAmount) != null) {
                throw new PaymentAllocationInvalidException("An invoice may only appear once in allocations");
            }
        }
        BigDecimal sum = byInvoice.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(amount) != 0) {
            throw new PaymentAllocationInvalidException("Allocation amounts must sum to the payment amount");
        }
        List<Invoice> locked = lockInvoices(byInvoice.keySet(), contractId);
        List<AllocationPlan> plans = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : byInvoice.entrySet()) {
            Invoice invoice = findById(locked, entry.getKey());
            assertPayable(invoice);
            BigDecimal allocAmount = entry.getValue();
            if (allocAmount.compareTo(invoice.outstanding()) > 0) {
                throw new PaymentExceedsOutstandingException();
            }
            plans.add(new AllocationPlan(invoice, allocAmount));
        }
        return plans;
    }

    /**
     * Waterfall mode: oldest-debt-first across the payable invoices of the
     * contract. When invoiceIds are given they restrict the waterfall to those
     * invoices only (no spill). A CANCELLED/DRAFT invoice in the subset is a
     * client error; PAID invoices contribute nothing.
     */
    private List<AllocationPlan> planWaterfall(long contractId, BigDecimal amount, List<Long> invoiceIds) {
        Set<Long> ids = invoiceIds == null || invoiceIds.isEmpty() ? null
                : new LinkedHashSet<>(invoiceIds);
        List<Invoice> candidates;
        if (ids == null) {
            candidates = invoiceRepository.findByContractIdAndStatusInOrderByBillingPeriodAsc(contractId, PAYABLE);
        } else {
            List<Invoice> all = invoiceRepository.findAllById(ids);
            if (all.size() != ids.size()) {
                throw new InvoiceNotFoundException();
            }
            for (Invoice invoice : all) {
                if (!invoice.getContractId().equals(contractId)) {
                    throw new PaymentAllocationInvalidException("Invoice does not belong to the contract");
                }
            }
            candidates = all;
        }
        if (candidates.isEmpty()) {
            throw new PaymentExceedsOutstandingException();
        }
        // Detach the pre-lock reads so the FOR UPDATE query re-loads fresh rows
        // (current @Version + paid_amount) once the lock is acquired; otherwise
        // a concurrent payment would trip the optimistic-lock check on flush.
        entityManager.clear();
        List<Invoice> locked = invoiceRepository.findAllByIdForUpdate(
                candidates.stream().map(Invoice::getId).toList());
        List<Invoice> payable = new ArrayList<>();
        for (Invoice invoice : locked) {
            if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
                throw new InvoiceCancelledException();
            }
            if (invoice.getStatus() == InvoiceStatus.DRAFT) {
                throw new InvoiceNotPayableException("A DRAFT invoice cannot receive payment");
            }
            if (invoice.getStatus() == InvoiceStatus.PAID) {
                continue;
            }
            payable.add(invoice);
        }
        List<PaymentWaterfall.Allocation> waterfall = PaymentWaterfall.allocate(amount, payable);
        return waterfall.stream()
                .map(a -> new AllocationPlan(findById(locked, a.invoiceId()), a.amount()))
                .toList();
    }

    /**
     * Locks the given invoices in ascending id order (deterministic lock order,
     * independent of the allocation order) and validates they belong to the
     * contract.
     */
    private List<Invoice> lockInvoices(Set<Long> invoiceIds, long contractId) {
        List<Invoice> all = invoiceRepository.findAllById(invoiceIds);
        if (all.size() != invoiceIds.size()) {
            throw new InvoiceNotFoundException();
        }
        for (Invoice invoice : all) {
            if (!invoice.getContractId().equals(contractId)) {
                throw new PaymentAllocationInvalidException("Invoice does not belong to the contract");
            }
        }
        // See planWaterfall: detach stale reads so the lock query re-loads fresh rows.
        entityManager.clear();
        return invoiceRepository.findAllByIdForUpdate(all.stream().map(Invoice::getId).toList());
    }

    private void assertPayable(Invoice invoice) {
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException();
        }
        if (invoice.getStatus() == InvoiceStatus.DRAFT) {
            throw new InvoiceNotPayableException("A DRAFT invoice cannot receive payment");
        }
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new InvoiceNotPayableException("A PAID invoice cannot receive payment");
        }
    }

    // ------------------------------------------------------------------
    // idempotency
    // ------------------------------------------------------------------

    private void assertPayloadMatches(Payment existing, RecordPaymentRequest request) {
        boolean explicitFieldsMatch = existing.getContractId().equals(request.contractId())
                && existing.getAmount().compareTo(parseAmount(request.amount())) == 0
                && existing.getMethod() == request.method()
                && existing.getPaymentDate().equals(request.paymentDate())
                && Objects.equals(existing.getReference(), request.reference())
                && Objects.equals(existing.getNotes(), request.notes());
        if (!explicitFieldsMatch) {
            throw new PaymentIdempotencyConflictException();
        }
        Map<Long, BigDecimal> stored = allocationsOf(existing.getId()).stream()
                .collect(Collectors.toMap(PaymentAllocation::getInvoiceId, PaymentAllocation::getAmount, (a, b) -> a));
        if (request.allocations() != null && !request.allocations().isEmpty()) {
            Map<Long, BigDecimal> requested = request.allocations().stream()
                    .collect(Collectors.toMap(RecordPaymentRequest.AllocationRequest::invoiceId,
                            a -> parseAmount(a.amount()), (a, b) -> a));
            if (!sameAllocations(stored, requested)) {
                throw new PaymentIdempotencyConflictException();
            }
        } else if (request.invoiceIds() != null && !request.invoiceIds().isEmpty()) {
            Set<Long> requestedIds = new HashSet<>(request.invoiceIds());
            if (!stored.keySet().equals(requestedIds)) {
                throw new PaymentIdempotencyConflictException();
            }
        }
    }

    private boolean sameAllocations(Map<Long, BigDecimal> a, Map<Long, BigDecimal> b) {
        if (!a.keySet().equals(b.keySet())) {
            return false;
        }
        for (Map.Entry<Long, BigDecimal> entry : a.entrySet()) {
            if (entry.getValue().compareTo(b.get(entry.getKey())) != 0) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private List<PaymentAllocation> allocationsOf(long paymentId) {
        return allocationRepository.findByPaymentIdOrderByIdAsc(paymentId);
    }

    private Map<Long, List<PaymentAllocation>> groupByPayment(List<Long> paymentIds) {
        Map<Long, List<PaymentAllocation>> grouped = new HashMap<>();
        for (PaymentAllocation allocation : allocationRepository.findByPaymentIdInOrderByPaymentIdAsc(paymentIds)) {
            grouped.computeIfAbsent(allocation.getPaymentId(), k -> new ArrayList<>()).add(allocation);
        }
        return grouped;
    }

    private Invoice findById(List<Invoice> invoices, long id) {
        return invoices.stream().filter(i -> i.getId().equals(id)).findFirst().orElseThrow(InvoiceNotFoundException::new);
    }

    private BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private PaymentResponse toResponse(Payment payment, List<PaymentAllocation> allocations) {
        return new PaymentResponse(payment.getId(), payment.getContractId(), payment.getCreatedBy(),
                money(payment.getAmount()), payment.getMethod(), payment.getStatus(), payment.getReference(),
                payment.getNotes(), payment.getPaymentDate(),
                allocations.stream().map(a -> new PaymentResponse.PaymentAllocationResponse(a.getId(),
                        a.getInvoiceId(), money(a.getAmount())))
                        .toList(),
                payment.getReversedAt(), payment.getReversalReason(), payment.getCreatedAt(), payment.getUpdatedAt());
    }

    private String money(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}