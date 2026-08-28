package com.rental.building.application;

import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.building.api.BuildingResponse;
import com.rental.building.api.CreateBuildingRequest;
import com.rental.building.api.UpdateBuildingRequest;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.BuildingHasRoomsException;
import com.rental.common.error.BuildingNameExistsException;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;

/**
 * Building use cases (approved Phase 2 decisions). Ownership always comes from
 * the authenticated principal (owner_id set server-side) and every read/write
 * passes through {@link AccessPolicy} (currentUser.id == building.owner_id).
 * Soft-deleted buildings are excluded from all queries. Audit records are
 * written in the same transaction as the mutation.
 */
@Service
public class BuildingService {

    private final BuildingRepository buildingRepository;
    private final RoomRepository roomRepository;
    private final ContractRepository contractRepository;
    private final AccessPolicy accessPolicy;
    private final AuditLogService auditLogService;

    public BuildingService(BuildingRepository buildingRepository, RoomRepository roomRepository,
            ContractRepository contractRepository, AccessPolicy accessPolicy, AuditLogService auditLogService) {
        this.buildingRepository = buildingRepository;
        this.roomRepository = roomRepository;
        this.contractRepository = contractRepository;
        this.accessPolicy = accessPolicy;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public BuildingResponse create(CurrentUser caller, CreateBuildingRequest request) {
        String name = request.name().trim();
        if (buildingRepository.existsByOwnerIdAndNameIgnoreCaseAndDeletedAtIsNull(caller.id(), name)) {
            throw new BuildingNameExistsException();
        }
        Building building = buildingRepository.save(new Building(caller.id(), name,
                request.addressLine1().trim(), request.ward().trim(), request.district().trim(),
                request.city().trim()));
        auditLogService.record(caller.id(), "BUILDING_CREATE", "building", building.getId(), null,
                toResponse(building));
        return toResponse(building);
    }

    @Transactional(readOnly = true)
    public Page<BuildingResponse> list(CurrentUser caller, Pageable pageable) {
        return buildingRepository.findByOwnerIdAndDeletedAtIsNull(caller.id(), pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public BuildingResponse get(CurrentUser caller, long id) {
        return toResponse(requireVisible(caller, id));
    }

    @Transactional
    public BuildingResponse update(CurrentUser caller, long id, UpdateBuildingRequest request) {
        Building building = requireVisible(caller, id);
        BuildingResponse before = toResponse(building);
        String name = request.name().trim();
        if (!name.equalsIgnoreCase(building.getName())
                && buildingRepository.existsByOwnerIdAndNameIgnoreCaseAndDeletedAtIsNull(caller.id(), name)) {
            throw new BuildingNameExistsException();
        }
        building.update(name, request.addressLine1().trim(), request.ward().trim(),
                request.district().trim(), request.city().trim(),
                request.status() != null ? request.status() : building.getStatus());
        BuildingResponse after = toResponse(buildingRepository.save(building));
        auditLogService.record(caller.id(), "BUILDING_UPDATE", "building", building.getId(), before, after);
        return after;
    }

    @Transactional
    public void delete(CurrentUser caller, long id) {
        Building building = requireVisible(caller, id);
        if (roomRepository.existsByBuildingIdAndDeletedAtIsNull(id)) {
            throw new BuildingHasRoomsException();
        }
        BuildingResponse before = toResponse(building);
        building.softDelete();
        buildingRepository.save(building);
        auditLogService.record(caller.id(), "BUILDING_DELETE", "building", building.getId(), before, null);
    }

    private Building requireVisible(CurrentUser caller, long id) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertBuildingAccess(caller.id(), building.getOwnerId());
        return building;
    }

    private BuildingResponse toResponse(Building building) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        long roomCount = roomRepository.countByBuildingIdAndDeletedAtIsNull(building.getId());
        long occupiedCount = contractRepository.countActiveRoomsForBuilding(building.getId(), today);
        return new BuildingResponse(building.getId(), building.getName(), building.getAddressLine1(),
                building.getWard(), building.getDistrict(), building.getCity(), building.getStatus(),
                building.getOwnerId(), roomCount, occupiedCount, building.getCreatedAt(), building.getUpdatedAt());
    }
}
