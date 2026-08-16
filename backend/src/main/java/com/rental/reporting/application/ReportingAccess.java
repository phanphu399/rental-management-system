package com.rental.reporting.application;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.security.usercontext.CurrentUser;

/**
 * Central reporting authorization (approved Phase 8 decisions). Reports are
 * LANDLORD-only and always scoped through building ownership; a client-supplied
 * buildingId is never trusted alone. Identical shape to BillingAccess.
 */
@Component
public class ReportingAccess {

    private final BuildingRepository buildingRepository;
    private final AccessPolicy accessPolicy;

    public ReportingAccess(BuildingRepository buildingRepository, AccessPolicy accessPolicy) {
        this.buildingRepository = buildingRepository;
        this.accessPolicy = accessPolicy;
    }

    /** Loads a non-deleted building and asserts the caller owns it. */
    public Building requireBuildingManagedByLandlord(CurrentUser caller, long buildingId) {
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(buildingId)
                .orElseThrow(BuildingNotFoundException::new);
        accessPolicy.assertReportManage(caller.id(), building.getOwnerId());
        return building;
    }

    /**
     * The building ids a report covers: the single validated building when a
     * filter is given, otherwise the caller's owned buildings (paged).
     */
    public List<Long> ownedBuildingIds(CurrentUser caller, Long buildingId, Pageable pageable) {
        if (buildingId != null) {
            return List.of(requireBuildingManagedByLandlord(caller, buildingId).getId());
        }
        return buildingRepository.findByOwnerIdAndDeletedAtIsNull(caller.id(), pageable)
                .getContent().stream().map(Building::getId).toList();
    }
}