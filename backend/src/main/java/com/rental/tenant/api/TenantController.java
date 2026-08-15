package com.rental.tenant.api;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;
import com.rental.tenant.application.TenantService;

/**
 * Tenant CRUD (decision scope). LANDLORD-only; ownership is enforced by
 * {@link com.rental.common.access.AccessPolicy} and ownership-scoped queries.
 */
@RestController
@RequestMapping("/api/v1/tenants")
@PreAuthorize("hasRole('LANDLORD')")
public class TenantController {

    private final TenantService tenantService;

    public TenantController(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @PostMapping
    public TenantResponse create(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody CreateTenantRequest request) {
        return tenantService.create(caller, request);
    }

    @GetMapping
    public Page<TenantResponse> list(@CurrentUserParameter CurrentUser caller,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return tenantService.list(caller, pageable);
    }

    @GetMapping("/{id}")
    public TenantResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return tenantService.get(caller, id);
    }

    @PutMapping("/{id}")
    public TenantResponse update(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody UpdateTenantRequest request) {
        return tenantService.update(caller, id, request);
    }

    @PostMapping("/{id}/account")
    public TenantResponse createAccount(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody CreateTenantRequest.CreateLinkedUser request) {
        return tenantService.createAccount(caller, id, request);
    }
}
