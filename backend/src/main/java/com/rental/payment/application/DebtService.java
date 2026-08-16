package com.rental.payment.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.billing.application.BillingAccess;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.common.error.TenantNotFoundException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.payment.api.DebtContractResponse;
import com.rental.payment.api.InvoiceDebtResponse;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;

/**
 * Debt queries (approved Phase 6 decisions). Debt is always derived from the
 * stored total/paid_amount counters (total - paid_amount), never stored;
 * overdue is derived on read (payable status, dueDate before today UTC,
 * outstanding > 0). Debt is contract/invoice scoped: a shared contract is never
 * divided between tenants. Tenants are strictly read-only.
 */
@Service
public class DebtService {

    private static final List<InvoiceStatus> PAYABLE = List.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIALLY_PAID);

    private final InvoiceRepository invoiceRepository;
    private final ContractRepository contractRepository;
    private final TenantRepository tenantRepository;
    private final BillingAccess billingAccess;
    private final PaymentAccess paymentAccess;

    public DebtService(InvoiceRepository invoiceRepository, ContractRepository contractRepository,
            TenantRepository tenantRepository, BillingAccess billingAccess, PaymentAccess paymentAccess) {
        this.invoiceRepository = invoiceRepository;
        this.contractRepository = contractRepository;
        this.tenantRepository = tenantRepository;
        this.billingAccess = billingAccess;
        this.paymentAccess = paymentAccess;
    }

    /** Role-aware overview: landlord sees all owned contracts, tenant sees their own. */
    @Transactional(readOnly = true)
    public List<DebtContractResponse> list(CurrentUser caller) {
        LocalDate today = today();
        List<Contract> contracts = caller.role() == Role.TENANT
                ? contractRepository.listForTenant(caller.id(), null, null, null, today, Pageable.unpaged()).getContent()
                : contractRepository.listByOwner(caller.id(), null, null, null, null, null, null, today,
                        Pageable.unpaged()).getContent();
        return contracts.stream().map(this::toDebt).toList();
    }

    /** Debt for a single contract (landlord ownership or tenant party). */
    @Transactional(readOnly = true)
    public DebtContractResponse getByContract(CurrentUser caller, long contractId) {
        Contract contract = paymentAccess.requireContractVisible(caller, contractId);
        return toDebt(contract);
    }

    /** Debt of all contracts in a building (landlord owns the building). */
    @Transactional(readOnly = true)
    public List<DebtContractResponse> getByBuilding(CurrentUser caller, long buildingId) {
        billingAccess.requireBuildingManagedByLandlord(caller, buildingId);
        List<Contract> contracts = contractRepository.listByOwner(caller.id(), buildingId, null, null, null, null, null,
                today(), Pageable.unpaged()).getContent();
        return contracts.stream().map(this::toDebt).toList();
    }

    /** Debt of all contracts where the tenant is a party (landlord owns the tenant). */
    @Transactional(readOnly = true)
    public List<DebtContractResponse> getByTenant(CurrentUser caller, long tenantId) {
        tenantRepository.findByIdAndCreatedBy(tenantId, caller.id()).orElseThrow(TenantNotFoundException::new);
        List<Contract> contracts = contractRepository.listByOwner(caller.id(), null, null, tenantId, null, null, null,
                today(), Pageable.unpaged()).getContent();
        return contracts.stream().map(this::toDebt).toList();
    }

    /** My debt (tenant only). */
    @Transactional(readOnly = true)
    public List<DebtContractResponse> me(CurrentUser caller) {
        if (caller.role() != Role.TENANT) {
            throw new org.springframework.security.access.AccessDeniedException("Only tenants may access own debt");
        }
        return list(caller);
    }

    // ------------------------------------------------------------------

    private DebtContractResponse toDebt(Contract contract) {
        LocalDate today = today();
        List<Invoice> invoices = invoiceRepository.findByContractIdAndStatusInOrderByBillingPeriodAsc(
                contract.getId(), PAYABLE);
        List<InvoiceDebtResponse> rows = invoices.stream()
                .map(i -> new InvoiceDebtResponse(i.getId(), contract.getId(), i.getBillingPeriod(), i.getDueDate(),
                        i.getStatus(), money(i.getTotal()), money(i.getPaidAmount()), money(i.outstanding()),
                        i.outstanding().signum() > 0 && i.getDueDate().isBefore(today)))
                .toList();
        BigDecimal totalOutstanding = rows.stream()
                .map(r -> parseMoney(r.outstanding()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal overdueAmount = rows.stream()
                .filter(InvoiceDebtResponse::overdue)
                .map(r -> parseMoney(r.outstanding()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new DebtContractResponse(contract.getId(), money(totalOutstanding), money(overdueAmount), rows);
    }

    private BigDecimal parseMoney(String value) {
        return new BigDecimal(value);
    }

    private String money(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private LocalDate today() {
        return LocalDate.now(ZoneOffset.UTC);
    }
}