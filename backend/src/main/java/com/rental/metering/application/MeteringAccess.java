package com.rental.metering.application;

import org.springframework.stereotype.Component;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.MeterNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.metering.domain.Meter;
import com.rental.metering.infrastructure.MeterRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Central metering authorization (spec sections 12/13, ADR-0008). Landlords act
 * on meters/readings of rooms in buildings they own (ownerId, never
 * building_access). Tenants are strictly read-only and only for rooms covered by
 * their own contracts. IDs come from validated paths/loads, never from the
 * client.
 */
@Component
public class MeteringAccess {

    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final MeterRepository meterRepository;
    private final AccessPolicy accessPolicy;

    public MeteringAccess(RoomRepository roomRepository, BuildingRepository buildingRepository,
            ContractTenantRepository contractTenantRepository, MeterRepository meterRepository,
            AccessPolicy accessPolicy) {
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.meterRepository = meterRepository;
        this.accessPolicy = accessPolicy;
    }

    public Room requireRoomManagedByLandlord(CurrentUser caller, long roomId) {
        Room room = requireRoom(roomId);
        requireBuildingManagedByLandlord(caller, room.getBuildingId());
        return room;
    }

    public Building requireBuildingManagedByLandlord(CurrentUser caller, long buildingId) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(buildingId)
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertMeterManage(caller.id(), building.getOwnerId());
        return building;
    }

    public Meter requireMeterManagedByLandlord(CurrentUser caller, long meterId) {
        Meter meter = requireMeter(meterId);
        requireRoomManagedByLandlord(caller, meter.getRoomId());
        return meter;
    }

    /** Role-aware visibility: landlord ownership or tenant contract membership. */
    public Room requireRoomVisible(CurrentUser caller, long roomId) {
        Room room = requireRoom(roomId);
        assertVisibleByRole(caller, room.getBuildingId(), roomId);
        return room;
    }

    /** Role-aware visibility for a meter (its room must be visible). */
    public Meter requireMeterVisible(CurrentUser caller, long meterId) {
        Meter meter = requireMeter(meterId);
        Room room = requireRoom(meter.getRoomId());
        assertVisibleByRole(caller, room.getBuildingId(), room.getId());
        return meter;
    }

    private void assertVisibleByRole(CurrentUser caller, long buildingId, long roomId) {
        if (caller.role() == Role.TENANT) {
            boolean inOwnContract = contractTenantRepository.existsByRoomIdAndTenantUserId(roomId, caller.id());
            accessPolicy.assertReadingVisibleForTenant(caller.id(), inOwnContract);
        } else {
            requireBuildingManagedByLandlord(caller, buildingId);
        }
    }

    private Room requireRoom(long roomId) {
        return roomRepository.findByIdAndDeletedAtIsNull(roomId).orElseThrow(RoomNotFoundException::new);
    }

    private Meter requireMeter(long meterId) {
        return meterRepository.findById(meterId).orElseThrow(MeterNotFoundException::new);
    }
}
