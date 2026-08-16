package com.rental.maintenance.application;

import org.springframework.stereotype.Component;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.MaintenanceRequestNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.infrastructure.MaintenanceRequestRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Central maintenance authorization (approved Phase 7 decisions). Landlords
 * manage requests for rooms in buildings they own (request -> room -> building
 * -> owner). Tenants submit/read requests for rooms covered by their own
 * contracts and cancel only their own requests; they never assign/start/
 * complete/reject. IDs always come from validated paths/loads.
 */
@Component
public class MaintenanceAccess {

    private final MaintenanceRequestRepository requestRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final AccessPolicy accessPolicy;

    public MaintenanceAccess(MaintenanceRequestRepository requestRepository,
            ContractTenantRepository contractTenantRepository, RoomRepository roomRepository,
            BuildingRepository buildingRepository, AccessPolicy accessPolicy) {
        this.requestRepository = requestRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.accessPolicy = accessPolicy;
    }

    public MaintenanceRequest requireRequestManagedByLandlord(CurrentUser caller, long requestId) {
        MaintenanceRequest request = requireRequest(requestId);
        requireBuildingManagedByLandlord(caller, request.getRoomId());
        return request;
    }

    /** Role-aware visibility for a single request (landlord ownership or tenant contract/submitter). */
    public MaintenanceRequest requireRequestVisible(CurrentUser caller, long requestId) {
        MaintenanceRequest request = requireRequest(requestId);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByRoomIdAndTenantUserId(request.getRoomId(),
                    caller.id());
            accessPolicy.assertMaintenanceVisibleForTenant(caller.id(), isParty);
        } else {
            requireBuildingManagedByLandlord(caller, request.getRoomId());
        }
        return request;
    }

    public Room requireRoomManagedByLandlord(CurrentUser caller, long roomId) {
        Room room = roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(RoomNotFoundException::new);
        requireBuildingManagedByLandlord(caller, roomId);
        return room;
    }

    /** Tenant submission requires the room to be covered by the tenant's own contract. */
    public void requireRoomVisibleForTenant(CurrentUser caller, long roomId) {
        boolean isParty = contractTenantRepository.existsByRoomIdAndTenantUserId(roomId, caller.id());
        accessPolicy.assertMaintenanceVisibleForTenant(caller.id(), isParty);
    }

    private Building requireBuildingManagedByLandlord(CurrentUser caller, long roomId) {
        Room room = roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(RoomNotFoundException::new);
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertMaintenanceManage(caller.id(), building.getOwnerId());
        return building;
    }

    private MaintenanceRequest requireRequest(long requestId) {
        return requestRepository.findById(requestId).orElseThrow(MaintenanceRequestNotFoundException::new);
    }
}