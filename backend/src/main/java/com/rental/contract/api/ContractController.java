package com.rental.contract.api;

import java.time.LocalDate;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.rental.contract.application.ContractListQuery;
import com.rental.contract.application.ContractService;
import com.rental.contract.domain.ContractStatus;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Contract API (approved Phase 3 decisions). Writes are LANDLORD-only;
 * GET /contracts and GET /contracts/{id} are available to LANDLORD (owning
 * building) and TENANT (party to the contract). Filtering for landlords is
 * by room/building/tenant/status/date range; tenants always see only their own
 * contracts.
 */
@RestController
@RequestMapping("/api/v1/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @PostMapping
    @PreAuthorize("hasRole('LANDLORD')")
    public ContractResponse create(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody CreateContractRequest request) {
        return contractService.create(caller, request);
    }

    @GetMapping
    public Page<ContractResponse> list(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) ContractStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return contractService.list(caller, new ContractListQuery(roomId, buildingId, tenantId, status, from, to),
                pageable);
    }

    @GetMapping("/{id}")
    public ContractResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return contractService.get(caller, id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('LANDLORD')")
    public ContractResponse update(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody UpdateContractRequest request) {
        return contractService.update(caller, id, request);
    }

    @PostMapping("/{id}/terminate")
    @PreAuthorize("hasRole('LANDLORD')")
    public ContractResponse terminate(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody TerminateContractRequest request) {
        return contractService.terminate(caller, id, request);
    }
}
