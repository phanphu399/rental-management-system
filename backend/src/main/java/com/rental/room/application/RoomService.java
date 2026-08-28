package com.rental.room.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.RoomCodeAlreadyExistsException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.room.api.CreateRoomRequest;
import com.rental.room.api.RoomResponse;
import com.rental.room.api.UpdateRoomRequest;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;

/**
 * Room use cases (approved Phase 2 decisions). Every operation is authorized
 * through the owning building (a room is accessible iff its building is owned
 * by the caller); buildingId is always taken from the validated path, never
 * from the request body. Soft-deleted rooms are excluded from all queries.
 * Audit records are written in the same transaction as the mutation.
 */
@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final ContractRepository contractRepository;
    private final AccessPolicy accessPolicy;
    private final AuditLogService auditLogService;

    public RoomService(RoomRepository roomRepository, BuildingRepository buildingRepository,
            ContractRepository contractRepository, AccessPolicy accessPolicy, AuditLogService auditLogService) {
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.contractRepository = contractRepository;
        this.accessPolicy = accessPolicy;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public RoomResponse create(CurrentUser caller, long buildingId, CreateRoomRequest request) {
        requireBuilding(caller, buildingId);
        String code = request.roomCode().trim();
        if (roomRepository.existsByBuildingIdAndRoomCodeIgnoreCaseAndDeletedAtIsNull(buildingId, code)) {
            throw new RoomCodeAlreadyExistsException();
        }
        Room room = roomRepository.save(new Room(buildingId, code, request.floor(), request.roomType(),
                request.area(), new BigDecimal(request.basePrice()), request.hasWater(),
                request.hasElectricity(), request.hasInternet()));
        auditLogService.record(caller.id(), "ROOM_CREATE", "room", room.getId(), null, toResponse(room));
        return toResponse(room);
    }

    @Transactional(readOnly = true)
    public Page<RoomResponse> list(CurrentUser caller, long buildingId, Pageable pageable) {
        requireBuilding(caller, buildingId);
        Page<Room> page = roomRepository.findByBuildingIdAndDeletedAtIsNull(buildingId, pageable);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        java.util.List<Long> roomIds = page.getContent().stream().map(Room::getId).toList();
        Map<Long, String> leadTenants = leadTenants(roomIds, today);
        java.util.Set<Long> active =
                new java.util.HashSet<>(contractRepository.findActiveRoomIds(roomIds, today));
        return page.map(room -> toResponse(room, active.contains(room.getId()),
                leadTenants.get(room.getId())));
    }

    @Transactional(readOnly = true)
    public RoomResponse get(CurrentUser caller, long id) {
        Room room = requireVisible(caller, id);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        boolean occupied = contractRepository.existsActiveOn(room.getId(), today);
        String leadTenant = contractRepository.findLeadTenantNameByRoomIdsAndActiveOn(List.of(room.getId()), today)
                .stream().findFirst().map(row -> (String) row[1]).orElse(null);
        return toResponse(room, occupied, leadTenant);
    }

    private Map<Long, String> leadTenants(java.util.List<Long> roomIds, LocalDate today) {
        Map<Long, String> map = new HashMap<>();
        if (roomIds.isEmpty()) {
            return map;
        }
        for (Object[] row : contractRepository.findLeadTenantNameByRoomIdsAndActiveOn(roomIds, today)) {
            map.put(((Number) row[0]).longValue(), (String) row[1]);
        }
        return map;
    }

    @Transactional
    public RoomResponse update(CurrentUser caller, long id, UpdateRoomRequest request) {
        Room room = requireVisible(caller, id);
        RoomResponse before = toResponse(room);
        String code = request.roomCode().trim();
        if (!code.equalsIgnoreCase(room.getRoomCode())
                && roomRepository.existsByBuildingIdAndRoomCodeIgnoreCaseAndDeletedAtIsNull(
                        room.getBuildingId(), code)) {
            throw new RoomCodeAlreadyExistsException();
        }
        room.update(code, request.floor(), request.roomType(), request.area(),
                new BigDecimal(request.basePrice()), request.hasWater(), request.hasElectricity(),
                request.hasInternet(), request.roomStatus() != null ? request.roomStatus() : room.getStatus());
        RoomResponse after = toResponse(roomRepository.save(room));
        auditLogService.record(caller.id(), "ROOM_UPDATE", "room", room.getId(), before, after);
        return after;
    }

    @Transactional
    public void delete(CurrentUser caller, long id) {
        Room room = requireVisible(caller, id);
        RoomResponse before = toResponse(room);
        room.softDelete();
        roomRepository.save(room);
        auditLogService.record(caller.id(), "ROOM_DELETE", "room", room.getId(), before, null);
    }

    private Building requireBuilding(CurrentUser caller, long buildingId) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(buildingId)
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertBuildingAccess(caller.id(), building.getOwnerId());
        return building;
    }

    private Room requireVisible(CurrentUser caller, long id) {
        Room room = roomRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(RoomNotFoundException::new);
        requireBuilding(caller, room.getBuildingId());
        return room;
    }

    private RoomResponse toResponse(Room room) {
        return new RoomResponse(room.getId(), room.getBuildingId(), room.getRoomCode(), room.getFloor(),
                room.getRoomType(), room.getArea(), room.getBasePrice().toPlainString(),
                room.isHasWater(), room.isHasElectricity(), room.isHasInternet(), room.getStatus(),
                false, null, room.getCreatedAt(), room.getUpdatedAt());
    }

    private RoomResponse toResponse(Room room, boolean occupied, String currentTenantName) {
        return new RoomResponse(room.getId(), room.getBuildingId(), room.getRoomCode(), room.getFloor(),
                room.getRoomType(), room.getArea(), room.getBasePrice().toPlainString(),
                room.isHasWater(), room.isHasElectricity(), room.isHasInternet(), room.getStatus(),
                occupied, currentTenantName, room.getCreatedAt(), room.getUpdatedAt());
    }
}
