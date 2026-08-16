package com.rental.payment.api;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.payment.application.DebtService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Debt API (approved Phase 6 decisions). Debt and overdue are always derived
 * (never stored) from total/paid_amount with dueDate; overdue is relative to
 * today UTC. Tenants are read-only and scoped to their own contracts.
 */
@RestController
@RequestMapping("/api/v1/debt")
@PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
public class DebtController {

    private final DebtService debtService;

    public DebtController(DebtService debtService) {
        this.debtService = debtService;
    }

    @GetMapping
    public List<DebtContractResponse> list(@CurrentUserParameter CurrentUser caller) {
        return debtService.list(caller);
    }

    @GetMapping("/contracts/{contractId}")
    public DebtContractResponse getByContract(@CurrentUserParameter CurrentUser caller,
            @PathVariable long contractId) {
        return debtService.getByContract(caller, contractId);
    }

    @GetMapping("/buildings/{buildingId}")
    @PreAuthorize("hasRole('LANDLORD')")
    public List<DebtContractResponse> getByBuilding(@CurrentUserParameter CurrentUser caller,
            @PathVariable long buildingId) {
        return debtService.getByBuilding(caller, buildingId);
    }

    @GetMapping("/tenants/{tenantId}")
    @PreAuthorize("hasRole('LANDLORD')")
    public List<DebtContractResponse> getByTenant(@CurrentUserParameter CurrentUser caller,
            @PathVariable long tenantId) {
        return debtService.getByTenant(caller, tenantId);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('TENANT')")
    public List<DebtContractResponse> me(@CurrentUserParameter CurrentUser caller) {
        return debtService.me(caller);
    }
}