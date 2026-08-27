package com.rental.maintenance.infrastructure;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.domain.MaintenanceStatus;
import com.rental.maintenance.domain.MaintenancePriority;

/**
 * Maintenance request repository (approved Phase 7 decisions). List reads are
 * scoped by the caller's building (landlord) or tenant (tenant) at the SQL
 * level; the ownership decisions live in MaintenanceAccess. findByIdForUpdate
 * is the concurrency seam: every transition locks the row, validates the
 * transition after acquiring the lock, then mutates + audits + bills in the
 * same transaction. findResolvedChargeableForRoom feeds the billing composer
 * and is what makes a completed charge_to_tenant request billable even when the
 * completion happened after the target invoice was already generated.
 */
public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT mr FROM MaintenanceRequest mr WHERE mr.id = :id")
    Optional<MaintenanceRequest> findByIdForUpdate(@Param("id") Long id);

    Page<MaintenanceRequest> findByRoomIdIn(Collection<Long> roomIds, Pageable pageable);

    Page<MaintenanceRequest> findBySubmittedByTenantId(Long tenantId, Pageable pageable);

    Page<MaintenanceRequest> findByRoomIdInAndStatus(Collection<Long> roomIds, MaintenanceStatus status, Pageable pageable);

    Page<MaintenanceRequest> findByRoomIdInAndPriority(Collection<Long> roomIds, MaintenancePriority priority, Pageable pageable);

    Page<MaintenanceRequest> findByRoomIdInAndStatusAndPriority(Collection<Long> roomIds, MaintenanceStatus status, MaintenancePriority priority, Pageable pageable);

    Page<MaintenanceRequest> findBySubmittedByTenantIdAndStatus(Long tenantId, MaintenanceStatus status, Pageable pageable);

    Page<MaintenanceRequest> findBySubmittedByTenantIdAndPriority(Long tenantId, MaintenancePriority priority, Pageable pageable);

    Page<MaintenanceRequest> findBySubmittedByTenantIdAndStatusAndPriority(Long tenantId, MaintenanceStatus status, MaintenancePriority priority, Pageable pageable);

    /** Completed, charge_to_tenant requests resolved on or before the period's last day. */
    @Query("""
            SELECT mr FROM MaintenanceRequest mr
            WHERE mr.roomId = :roomId
              AND mr.status = 'COMPLETED'
              AND mr.chargeToTenant = true
              AND mr.resolvedAt IS NOT NULL
              AND mr.resolvedAt <= :lastDay
            ORDER BY mr.resolvedAt, mr.id
            """)
    List<MaintenanceRequest> findResolvedChargeableForRoom(@Param("roomId") Long roomId,
            @Param("lastDay") LocalDate lastDay);
}