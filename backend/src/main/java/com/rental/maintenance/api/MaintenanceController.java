package com.rental.maintenance.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.rental.maintenance.application.MaintenanceService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Maintenance API (spec sections 13/19, approved Phase 7 decisions). NOTE: this
 * uses explicit transition endpoints (assign/start/complete/reject/cancel)
 * instead of the spec's PUT /maintenance/{id}/status — a documented deviation
 * (ADR-0010). Submitting and viewing are open to LANDLORD (owning buildings)
 * and TENANT (own contracted rooms); assign/start/complete/reject are
 * LANDLORD-only; cancel is available to the owning landlord or the submitting
 * tenant.
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PostMapping("/maintenance")
    public MaintenanceRequestResponse create(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody CreateMaintenanceRequest request) {
        return maintenanceService.create(caller, request);
    }

    @GetMapping("/maintenance")
    public Page<MaintenanceRequestResponse> list(@CurrentUserParameter CurrentUser caller,
            @PageableDefault(size = 20, sort = "id") Pageable pageable,
            @org.springframework.web.bind.annotation.RequestParam(required = false) String status,
            @org.springframework.web.bind.annotation.RequestParam(required = false) String priority) {
        return maintenanceService.list(caller, pageable, status, priority);
    }

    @GetMapping("/maintenance/{id}")
    public MaintenanceRequestResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return maintenanceService.get(caller, id);
    }

    @PostMapping("/maintenance/{id}/assign")
    @PreAuthorize("hasRole('LANDLORD')")
    public MaintenanceRequestResponse assign(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @RequestBody(required = false) @Valid AssignMaintenanceRequest request) {
        return maintenanceService.assign(caller, id, request == null ? null : request.assignedTo());
    }

    @PostMapping("/maintenance/{id}/start")
    @PreAuthorize("hasRole('LANDLORD')")
    public MaintenanceRequestResponse start(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return maintenanceService.start(caller, id);
    }

    @PostMapping("/maintenance/{id}/complete")
    @PreAuthorize("hasRole('LANDLORD')")
    public MaintenanceRequestResponse complete(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @RequestBody(required = false) CompleteMaintenanceRequest request) {
        return maintenanceService.complete(caller, id,
                request == null ? new CompleteMaintenanceRequest(null, false) : request);
    }

    @PostMapping("/maintenance/{id}/reject")
    @PreAuthorize("hasRole('LANDLORD')")
    public MaintenanceRequestResponse reject(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody RejectMaintenanceRequest request) {
        return maintenanceService.reject(caller, id, request);
    }

    @PostMapping("/maintenance/{id}/cancel")
    public MaintenanceRequestResponse cancel(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody RejectMaintenanceRequest request) {
        return maintenanceService.cancel(caller, id, request);
    }
}