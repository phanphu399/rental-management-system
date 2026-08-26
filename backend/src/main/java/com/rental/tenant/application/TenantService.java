package com.rental.tenant.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.access.AccessPolicy;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.TenantNotFoundException;
import com.rental.common.error.UserAlreadyLinkedException;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.api.CreateTenantRequest;
import com.rental.tenant.api.TenantResponse;
import com.rental.tenant.api.UpdateTenantRequest;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;

/**
 * Tenant use cases. Ownership comes from the authenticated principal; the
 * landlord identity (created_by) is always set server-side. Every read/update
 * passes through {@link AccessPolicy}.
 */
@Service
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AccessPolicy accessPolicy;
    private final AuthService authService;
    private final AuditLogService auditLogService;

    public TenantService(TenantRepository tenantRepository, AccessPolicy accessPolicy,
            AuthService authService, AuditLogService auditLogService) {
        this.tenantRepository = tenantRepository;
        this.accessPolicy = accessPolicy;
        this.authService = authService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public TenantResponse create(CurrentUser caller, CreateTenantRequest request) {
        Long userId = null;
        if (request.createUser() != null) {
            CreateTenantRequest.CreateLinkedUser linked = request.createUser();
            User user = authService.createUser(linked.email(), linked.password(), Role.TENANT, caller.id());
            userId = user.getId();
        }
        Tenant tenant = tenantRepository.save(
                new Tenant(request.fullName(), request.dob(), request.phone(), normalize(request.email()), userId,
                        caller.id()));
        tenant.setIdNumber(request.idNumber());
        tenant.setIdIssuedDate(request.idIssuedDate());
        tenant.setIdIssuedPlace(request.idIssuedPlace());
        tenantRepository.save(tenant);
        auditLogService.record(caller.id(), "TENANT_CREATE", "tenant", tenant.getId(), null, toResponse(tenant));
        if (userId != null) {
            auditLogService.record(caller.id(), "TENANT_USER_LINK", "tenant", tenant.getId(), null, toResponse(tenant));
        }
        return toResponse(tenant);
    }

    @Transactional(readOnly = true)
    public Page<TenantResponse> list(CurrentUser caller, Pageable pageable) {
        return tenantRepository.findByCreatedBy(caller.id(), pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public TenantResponse get(CurrentUser caller, long id) {
        Tenant tenant = requireVisible(caller, id);
        return toResponse(tenant);
    }

    @Transactional
    public TenantResponse update(CurrentUser caller, long id, UpdateTenantRequest request) {
        Tenant tenant = requireVisible(caller, id);
        TenantResponse before = toResponse(tenant);
        tenant.update(request.fullName(), request.dob(), request.phone(), normalize(request.email()),
                request.idNumber(), request.idIssuedDate(), request.idIssuedPlace());
        TenantResponse after = toResponse(tenantRepository.save(tenant));
        auditLogService.record(caller.id(), "TENANT_UPDATE", "tenant", tenant.getId(), before, after);
        return after;
    }

    @Transactional
    public TenantResponse createAccount(CurrentUser caller, long id, CreateTenantRequest.CreateLinkedUser request) {
        Tenant tenant = requireVisible(caller, id);
        if (tenant.getUserId() != null) {
            throw new UserAlreadyLinkedException();
        }
        User user = authService.createUser(request.email(), request.password(), Role.TENANT, caller.id());
        tenant.setUserId(user.getId());
        TenantResponse after = toResponse(tenantRepository.save(tenant));
        auditLogService.record(caller.id(), "TENANT_USER_LINK", "tenant", tenant.getId(), null, after);
        return after;
    }

    private Tenant requireVisible(CurrentUser caller, long id) {
        Tenant tenant = tenantRepository.findById(id).orElseThrow(TenantNotFoundException::new);
        accessPolicy.assertTenantVisible(caller.id(), caller.role(), tenant.getCreatedBy(), tenant.getUserId());
        return tenant;
    }

    private String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private TenantResponse toResponse(Tenant tenant) {
        return new TenantResponse(tenant.getId(), tenant.getFullName(), tenant.getDob(), tenant.getPhone(),
                tenant.getEmail(), tenant.getIdNumber(), tenant.getIdIssuedDate(), tenant.getIdIssuedPlace(),
                tenant.getUserId(), tenant.getCreatedBy(),
                tenant.getCreatedAt(), tenant.getUpdatedAt());
    }
}
