package com.rental.building.infrastructure;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.building.domain.Building;

/**
 * Ownership-aware repository (approved Phase 2 decisions). List queries are
 * scoped by owner_id at the SQL level; single-record reads still pass through
 * AccessPolicy in the service. Soft-deleted rows are excluded everywhere.
 */
public interface BuildingRepository extends JpaRepository<Building, Long> {

    Page<Building> findByOwnerIdAndDeletedAtIsNull(Long ownerId, Pageable pageable);

    Optional<Building> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByOwnerIdAndNameIgnoreCaseAndDeletedAtIsNull(Long ownerId, String name);
}
