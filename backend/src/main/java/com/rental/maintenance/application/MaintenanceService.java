package com.rental.maintenance.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.MaintenanceChargeInvalidException;
import com.rental.common.error.MaintenanceCostInvalidException;
import com.rental.common.error.MaintenanceReasonRequiredException;
import com.rental.common.error.MaintenanceRequestAlreadyResolvedException;
import com.rental.common.error.MaintenanceRequestNotFoundException;
import com.rental.common.error.MaintenanceStatusTransitionInvalidException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.common.error.TenantNotFoundException;
import com.rental.common.error.TenantNotInContractException;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.maintenance.api.CompleteMaintenanceRequest;
import com.rental.maintenance.api.CreateMaintenanceRequest;
import com.rental.maintenance.api.MaintenanceRequestResponse;
import com.rental.maintenance.api.RejectMaintenanceRequest;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.domain.MaintenanceRules;
import com.rental.maintenance.domain.MaintenanceStatus;
import com.rental.maintenance.infrastructure.MaintenanceRequestRepository;
import com.rental.notification.application.NotificationService;
import com.rental.notification.domain.NotificationFactory;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;

/**
 * Maintenance use cases (spec sections 13/19, approved Phase 7 decisions).
 * Workflow is strict: assign -> start -> complete, with reject/cancel from any
 * non-terminal state; tenant submissions require a room covered by the tenant's
 * own contract; landlords act on rooms in buildings they own. Every transition
 * locks the request (SELECT FOR UPDATE), re-validates the transition after the
 * lock, then mutates + audits + notifies in one transaction; a charge_to_tenant
 * completion additionally bills the OTHER invoice line through
 * {@link MaintenanceCostBillingPort} in the same transaction. Terminal states
 * accept no further transitions.
 */
@Service
public class MaintenanceService {

    private final MaintenanceRequestRepository maintenanceRequests;
    private final MaintenanceAccess maintenanceAccess;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final TenantRepository tenantRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final MaintenanceCostBillingPort costBilling;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public MaintenanceService(MaintenanceRequestRepository maintenanceRequests, MaintenanceAccess maintenanceAccess,
            RoomRepository roomRepository, BuildingRepository buildingRepository, TenantRepository tenantRepository,
            ContractTenantRepository contractTenantRepository, MaintenanceCostBillingPort costBilling,
            NotificationService notificationService, AuditLogService auditLogService) {
        this.maintenanceRequests = maintenanceRequests;
        this.maintenanceAccess = maintenanceAccess;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.tenantRepository = tenantRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.costBilling = costBilling;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public MaintenanceRequestResponse create(CurrentUser caller, CreateMaintenanceRequest request) {
        Room room;
        Long submittedByTenantId = null;
        if (caller.role() == Role.TENANT) {
            Tenant tenant = tenantRepository.findByUserId(caller.id())
                    .orElseThrow(TenantNotFoundException::new);
            maintenanceAccess.requireRoomVisibleForTenant(caller, request.roomId());
            submittedByTenantId = tenant.getId();
            room = requireRoom(request.roomId());
        } else {
            room = maintenanceAccess.requireRoomManagedByLandlord(caller, request.roomId());
            if (request.submittedByTenantId() != null) {
                Long tenantId = request.submittedByTenantId();
                tenantRepository.findById(tenantId).orElseThrow(TenantNotFoundException::new);
                if (!contractTenantRepository.existsByRoomIdAndTenantId(room.getId(), tenantId)) {
                    throw new TenantNotInContractException();
                }
                submittedByTenantId = tenantId;
            }
        }
        MaintenanceRequest entity = new MaintenanceRequest(room.getId(), submittedByTenantId, request.category(),
                request.priority(), request.description().trim(), caller.id());
        maintenanceRequests.save(entity);
        auditLogService.record(caller.id(), "MAINTENANCE_CREATE", "maintenance_request", entity.getId(), null,
                toResponse(entity));
        if (submittedByTenantId != null) {
            notifyLandlord(room, entity);
        }
        return toResponse(entity);
    }

    @Transactional(readOnly = true)
    public Page<MaintenanceRequestResponse> list(CurrentUser caller, Pageable pageable) {
        Page<MaintenanceRequest> page;
        if (caller.role() == Role.TENANT) {
            Tenant tenant = tenantRepository.findByUserId(caller.id())
                    .orElseThrow(TenantNotFoundException::new);
            page = maintenanceRequests.findBySubmittedByTenantId(tenant.getId(), pageable);
        } else {
            List<Long> roomIds = roomRepository.findIdsByBuildingOwner(caller.id());
            page = roomIds.isEmpty() ? Page.empty(pageable)
                    : maintenanceRequests.findByRoomIdIn(roomIds, pageable);
        }
        return page.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public MaintenanceRequestResponse get(CurrentUser caller, long requestId) {
        return toResponse(maintenanceAccess.requireRequestVisible(caller, requestId));
    }

    @Transactional
    public MaintenanceRequestResponse assign(CurrentUser caller, long requestId, Long assignedTo) {
        maintenanceAccess.requireRequestManagedByLandlord(caller, requestId);
        MaintenanceRequest locked = requireTransitionable(requestId, MaintenanceStatus.ASSIGNED);
        locked.assign(assignedTo != null ? assignedTo : caller.id());
        return transitioned(caller, locked, "MAINTENANCE_ASSIGN");
    }

    @Transactional
    public MaintenanceRequestResponse start(CurrentUser caller, long requestId) {
        maintenanceAccess.requireRequestManagedByLandlord(caller, requestId);
        MaintenanceRequest locked = requireTransitionable(requestId, MaintenanceStatus.IN_PROGRESS);
        locked.start();
        return transitioned(caller, locked, "MAINTENANCE_START");
    }

    @Transactional
    public MaintenanceRequestResponse complete(CurrentUser caller, long requestId,
            CompleteMaintenanceRequest request) {
        maintenanceAccess.requireRequestManagedByLandlord(caller, requestId);
        MaintenanceRequest locked = requireTransitionable(requestId, MaintenanceStatus.COMPLETED);
        BigDecimal cost = parseCost(request.cost());
        boolean charge = request.charge();
        validateCompletion(cost, charge);
        locked.complete(cost, charge, LocalDate.now(ZoneOffset.UTC));
        MaintenanceRequestResponse after = transitioned(caller, locked, "MAINTENANCE_COMPLETE");
        if (charge) {
            costBilling.billOnCompletion(locked.getId());
        }
        return after;
    }

    @Transactional
    public MaintenanceRequestResponse reject(CurrentUser caller, long requestId,
            RejectMaintenanceRequest request) {
        maintenanceAccess.requireRequestManagedByLandlord(caller, requestId);
        String reason = requireReason(request.reason());
        MaintenanceRequest locked = requireTransitionable(requestId, MaintenanceStatus.REJECTED);
        locked.reject(reason, LocalDate.now(ZoneOffset.UTC));
        return transitioned(caller, locked, "MAINTENANCE_REJECT");
    }

    @Transactional
    public MaintenanceRequestResponse cancel(CurrentUser caller, long requestId,
            RejectMaintenanceRequest request) {
        MaintenanceRequest visible = maintenanceAccess.requireRequestVisible(caller, requestId);
        if (caller.role() == Role.TENANT) {
            assertTenantOwns(caller, visible);
        } else {
            maintenanceAccess.requireRequestManagedByLandlord(caller, requestId);
        }
        String reason = requireReason(request.reason());
        MaintenanceRequest locked = requireTransitionable(requestId, MaintenanceStatus.CANCELLED);
        locked.cancel(reason, LocalDate.now(ZoneOffset.UTC));
        return transitioned(caller, locked, "MAINTENANCE_CANCEL");
    }

    private MaintenanceRequestResponse transitioned(CurrentUser caller, MaintenanceRequest request, String action) {
        maintenanceRequests.save(request);
        MaintenanceRequestResponse after = toResponse(request);
        auditLogService.record(caller.id(), action, "maintenance_request", request.getId(), null, after);
        notifySubmitter(request);
        return after;
    }

    private MaintenanceRequest requireTransitionable(long requestId, MaintenanceStatus target) {
        MaintenanceRequest request = maintenanceRequests.findByIdForUpdate(requestId)
                .orElseThrow(MaintenanceRequestNotFoundException::new);
        if (request.isResolved()) {
            throw new MaintenanceRequestAlreadyResolvedException();
        }
        if (!MaintenanceRules.canTransition(request.getStatus(), target)) {
            throw new MaintenanceStatusTransitionInvalidException("Cannot transition maintenance request from "
                    + request.getStatus() + " to " + target);
        }
        return request;
    }

    private void assertTenantOwns(CurrentUser caller, MaintenanceRequest request) {
        Tenant tenant = tenantRepository.findByUserId(caller.id()).orElseThrow(TenantNotFoundException::new);
        if (!tenant.getId().equals(request.getSubmittedByTenantId())) {
            throw new AccessDeniedException("Tenant can only cancel their own maintenance request");
        }
    }

    private String requireReason(String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.isBlank()) {
            throw new MaintenanceReasonRequiredException();
        }
        return trimmed;
    }

    private void validateCompletion(BigDecimal cost, boolean charge) {
        if (charge) {
            if (cost == null) {
                throw new MaintenanceChargeInvalidException("A charge to the tenant requires a cost");
            }
            if (cost.signum() <= 0) {
                throw new MaintenanceChargeInvalidException("The charged cost must be positive");
            }
        }
        if (cost != null && (cost.signum() < 0 || cost.stripTrailingZeros().scale() > 0)) {
            throw new MaintenanceCostInvalidException("Cost must be a non-negative whole-VND number");
        }
    }

    private BigDecimal parseCost(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new MaintenanceCostInvalidException("Cost must be a valid whole-VND number");
        }
    }

    private void notifyLandlord(Room room, MaintenanceRequest request) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                .orElseThrow(BuildingNotFoundException::new);
        notificationService.create(NotificationFactory.maintenanceStatus(building.getOwnerId(),
                request.getSubmittedByTenantId(), room.getRoomCode(), request.getStatus().name(),
                request.getId()));
    }

    private void notifySubmitter(MaintenanceRequest request) {
        if (request.getSubmittedByTenantId() == null) {
            return;
        }
        Long userId = tenantRepository.findById(request.getSubmittedByTenantId())
                .map(Tenant::getUserId).filter(Objects::nonNull).orElse(null);
        if (userId == null) {
            return;
        }
        Room room = requireRoom(request.getRoomId());
        notificationService.create(NotificationFactory.maintenanceStatus(userId,
                request.getSubmittedByTenantId(), room.getRoomCode(), request.getStatus().name(),
                request.getId()));
    }

    private Room requireRoom(long roomId) {
        return roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(RoomNotFoundException::new);
    }

    private MaintenanceRequestResponse toResponse(MaintenanceRequest request) {
        return new MaintenanceRequestResponse(request.getId(), request.getRoomId(),
                request.getSubmittedByTenantId(), request.getCategory(), request.getPriority(),
                request.getStatus(), request.getDescription(), request.getAssignedTo(),
                money(request.getCost()), request.isChargeToTenant(), request.getStatusReason(),
                request.getResolvedAt(), request.getCreatedBy(), request.getCreatedAt(),
                request.getUpdatedAt());
    }

    private String money(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}