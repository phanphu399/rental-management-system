package com.rental.contract.infrastructure;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rental.contract.domain.Contract;

/**
 * Contract repository. All list reads are ownership-scoped at the SQL level
 * (landlord: through the room's building owner; tenant: through a linked
 * contract_tenant row). Overlap pre-checks mirror the DB EXCLUDE constraints;
 * the database remains the concurrency backstop. The status filter is
 * translated to date predicates so a stored status that has not been reconciled
 * cannot produce a wrong result. Nullable filters are explicitly cast so
 * PostgreSQL can bind untyped NULLs (JDBC sends them without a type for the
 * "IS NULL" branch).
 */
public interface ContractRepository extends JpaRepository<Contract, Long> {

    Optional<Contract> findByRoomId(Long roomId);

    @Query(value = """
            SELECT c FROM Contract c
            WHERE EXISTS (SELECT 1 FROM Room r JOIN Building b ON b.id = r.buildingId
                          WHERE r.id = c.roomId AND b.ownerId = :ownerId AND b.deletedAt IS NULL
                            AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId)
                            AND (CAST(:roomId AS long) IS NULL OR c.roomId = :roomId))
              AND (CAST(:tenantId AS long) IS NULL OR EXISTS (
                  SELECT 1 FROM ContractTenant ct WHERE ct.contractId = c.id AND ct.tenantId = :tenantId))
              AND (CAST(:from AS date) IS NULL OR c.startDate >= :from)
              AND (CAST(:to AS date) IS NULL OR c.endDate <= :to)
              AND (CAST(:status AS string) IS NULL
                   OR (CAST(:status AS string) = 'TERMINATED' AND c.terminatedDate IS NOT NULL)
                   OR (CAST(:status AS string) = 'EXPIRED'
                       AND c.terminatedDate IS NULL AND c.endDate < :today)
                   OR (CAST(:status AS string) = 'ACTIVE'
                       AND c.terminatedDate IS NULL AND c.endDate >= :today))
            """, countQuery = """
            SELECT COUNT(c) FROM Contract c
            WHERE EXISTS (SELECT 1 FROM Room r JOIN Building b ON b.id = r.buildingId
                          WHERE r.id = c.roomId AND b.ownerId = :ownerId AND b.deletedAt IS NULL
                            AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId)
                            AND (CAST(:roomId AS long) IS NULL OR c.roomId = :roomId))
              AND (CAST(:tenantId AS long) IS NULL OR EXISTS (
                  SELECT 1 FROM ContractTenant ct WHERE ct.contractId = c.id AND ct.tenantId = :tenantId))
              AND (CAST(:from AS date) IS NULL OR c.startDate >= :from)
              AND (CAST(:to AS date) IS NULL OR c.endDate <= :to)
              AND (CAST(:status AS string) IS NULL
                   OR (CAST(:status AS string) = 'TERMINATED' AND c.terminatedDate IS NOT NULL)
                   OR (CAST(:status AS string) = 'EXPIRED'
                       AND c.terminatedDate IS NULL AND c.endDate < :today)
                   OR (CAST(:status AS string) = 'ACTIVE'
                       AND c.terminatedDate IS NULL AND c.endDate >= :today))
            """)
    Page<Contract> listByOwner(@Param("ownerId") Long ownerId, @Param("buildingId") Long buildingId,
            @Param("roomId") Long roomId, @Param("tenantId") Long tenantId, @Param("from") LocalDate from,
            @Param("to") LocalDate to, @Param("status") String status, @Param("today") LocalDate today,
            Pageable pageable);

    @Query(value = """
            SELECT c FROM Contract c
            WHERE EXISTS (SELECT 1 FROM ContractTenant ct JOIN Tenant t ON t.id = ct.tenantId
                          WHERE ct.contractId = c.id AND t.userId = :userId)
              AND (CAST(:from AS date) IS NULL OR c.startDate >= :from)
              AND (CAST(:to AS date) IS NULL OR c.endDate <= :to)
              AND (CAST(:status AS string) IS NULL
                   OR (CAST(:status AS string) = 'TERMINATED' AND c.terminatedDate IS NOT NULL)
                   OR (CAST(:status AS string) = 'EXPIRED'
                       AND c.terminatedDate IS NULL AND c.endDate < :today)
                   OR (CAST(:status AS string) = 'ACTIVE'
                       AND c.terminatedDate IS NULL AND c.endDate >= :today))
            """, countQuery = """
            SELECT COUNT(c) FROM Contract c
            WHERE EXISTS (SELECT 1 FROM ContractTenant ct JOIN Tenant t ON t.id = ct.tenantId
                          WHERE ct.contractId = c.id AND t.userId = :userId)
              AND (CAST(:from AS date) IS NULL OR c.startDate >= :from)
              AND (CAST(:to AS date) IS NULL OR c.endDate <= :to)
              AND (CAST(:status AS string) IS NULL
                   OR (CAST(:status AS string) = 'TERMINATED' AND c.terminatedDate IS NOT NULL)
                   OR (CAST(:status AS string) = 'EXPIRED'
                       AND c.terminatedDate IS NULL AND c.endDate < :today)
                   OR (CAST(:status AS string) = 'ACTIVE'
                       AND c.terminatedDate IS NULL AND c.endDate >= :today))
            """)
    Page<Contract> listForTenant(@Param("userId") Long userId, @Param("from") LocalDate from,
            @Param("to") LocalDate to, @Param("status") String status, @Param("today") LocalDate today,
            Pageable pageable);

    /**
     * True if any OTHER contract for the room occupies [startDate, endExclusive)
     * (half-open; endExclusive = effectiveEnd + 1 day). Mirrors the DB
     * ex_contract_room_no_overlap EXCLUDE constraint.
     */
    @Query(value = """
            SELECT COUNT(c) > 0 FROM Contract c
            WHERE c.roomId = :roomId
              AND c.id <> :excludeContractId
              AND c.startDate < :endExclusive
              AND :startDate <= COALESCE(c.terminatedDate, c.endDate)
            """)
    boolean existsRoomOverlap(@Param("roomId") Long roomId, @Param("startDate") LocalDate startDate,
            @Param("endExclusive") LocalDate endExclusive, @Param("excludeContractId") Long excludeContractId);

    /**
     * True if the tenant has any OTHER contract (as a party) whose occupied
     * period overlaps [startDate, endExclusive). Mirrors the DB
     * ex_contract_tenant_no_overlap EXCLUDE constraint on contract_tenant.
     */
    @Query(value = """
            SELECT COUNT(c) > 0 FROM Contract c
            WHERE c.id IN (SELECT ct.contractId FROM ContractTenant ct WHERE ct.tenantId = :tenantId)
              AND c.id <> :excludeContractId
              AND c.startDate < :endExclusive
              AND :startDate <= COALESCE(c.terminatedDate, c.endDate)
            """)
    boolean existsTenantOverlap(@Param("tenantId") Long tenantId, @Param("startDate") LocalDate startDate,
            @Param("endExclusive") LocalDate endExclusive, @Param("excludeContractId") Long excludeContractId);

    /**
     * Billing eligibility for a reading (Phase 4, spec sections 9/19): true when
     * the room has a NON-terminated contract whose period covers the billing
     * period. Phase 5 (invoicing) may refine this with proration; V1 only
     * decides eligibleForBilling on recording.
     */
    @Query("""
            SELECT COUNT(c) > 0 FROM Contract c
            WHERE c.roomId = :roomId
              AND c.terminatedDate IS NULL
              AND c.startDate <= :lastDay
              AND :firstDay <= c.endDate
            """)
    boolean existsActiveContractForPeriod(@Param("roomId") Long roomId, @Param("firstDay") LocalDate firstDay,
            @Param("lastDay") LocalDate lastDay);

    /**
     * Billing eligibility (Phase 5): contracts whose inclusive occupancy
     * interval [startDate, COALESCE(terminatedDate, endDate)] overlaps the
     * billing period. Date-driven, never status-driven: TERMINATED contracts
     * bill through their termination date and EXPIRED contracts remain billable
     * for overlapping historical periods. Ownership-scoped at the SQL level via
     * the room's building owner. NOTE: unlike {@link #existsActiveContractForPeriod}
     * this includes terminated contracts and uses the effective end date; the
     * metering helper intentionally keeps its own non-terminated semantics.
     */
    @Query("""
            SELECT c FROM Contract c
            WHERE c.startDate <= :lastDay
              AND COALESCE(c.terminatedDate, c.endDate) >= :firstDay
              AND EXISTS (SELECT 1 FROM Room r JOIN Building b ON b.id = r.buildingId
                          WHERE r.id = c.roomId AND b.ownerId = :ownerId AND b.deletedAt IS NULL
                            AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId))
            ORDER BY c.id
            """)
    List<Contract> findBillableForPeriod(@Param("ownerId") Long ownerId, @Param("firstDay") LocalDate firstDay,
            @Param("lastDay") LocalDate lastDay, @Param("buildingId") Long buildingId);

    /**
     * The room's active (non-terminated) contract covering the given calendar
     * period, newest active first. Used by Phase 7 maintenance-cost billing to
     * locate the contract under which the maintenance charge should be billed.
     */
    @Query("""
            SELECT c FROM Contract c
            WHERE c.roomId = :roomId
              AND c.terminatedDate IS NULL
              AND c.startDate <= :lastDay
              AND :firstDay <= c.endDate
            ORDER BY c.startDate DESC, c.id DESC
            """)
    Optional<Contract> findActiveForRoomAndPeriod(@Param("roomId") Long roomId,
            @Param("firstDay") LocalDate firstDay, @Param("lastDay") LocalDate lastDay);

    /**
     * Reading billing eligibility (Phase 5 refinement): true when the room has a
     * contract whose inclusive occupancy interval
     * [startDate, COALESCE(terminatedDate, endDate)] overlaps the billing period.
     * Mirrors {@link #findBillableForPeriod} (effective end, terminated contracts
     * included) so the stored eligibleForBilling flag always matches actual
     * invoicing — e.g. a reading in the month a contract was terminated remains
     * billable through the effective end date.
     */
    @Query("""
            SELECT COUNT(c) > 0 FROM Contract c
            WHERE c.roomId = :roomId
              AND c.startDate <= :lastDay
              AND COALESCE(c.terminatedDate, c.endDate) >= :firstDay
            """)
    boolean existsBillableContractForPeriod(@Param("roomId") Long roomId, @Param("firstDay") LocalDate firstDay,
            @Param("lastDay") LocalDate lastDay);

    /** True when the room has a non-terminated contract covering the date (occupied). */
    @Query("""
            SELECT COUNT(c) > 0 FROM Contract c
            WHERE c.roomId = :roomId
              AND c.terminatedDate IS NULL AND c.startDate <= :date AND :date <= c.endDate
            """)
    boolean existsActiveOn(@Param("roomId") Long roomId, @Param("date") LocalDate date);

    /** Room ids (of the given batch) that are occupied on the date. */
    @Query("""
            SELECT c.roomId FROM Contract c
            WHERE c.roomId IN (:roomIds)
              AND c.terminatedDate IS NULL AND c.startDate <= :date AND :date <= c.endDate
            """)
    List<Long> findActiveRoomIds(@Param("roomIds") Collection<Long> roomIds, @Param("date") LocalDate date);

    /** Rooms of a building currently occupied on the date (non-terminated contracts). */
    @Query(value = """
            SELECT COUNT(DISTINCT c.room_id) FROM contract c
            JOIN room r ON r.id = c.room_id
            WHERE r.building_id = :buildingId AND r.deleted_at IS NULL
              AND c.terminated_date IS NULL AND c.start_date <= :date AND :date <= c.end_date
            """, nativeQuery = true)
    long countActiveRoomsForBuilding(@Param("buildingId") Long buildingId, @Param("date") LocalDate date);

    /**
     * Lead tenant name per room in the given batch, for rooms occupied on the
     * date (DISTINCT ON keeps the most recent contract per room).
     */
    @Query(value = """
            SELECT DISTINCT ON (c.room_id) c.room_id AS room_id, t.full_name AS full_name
            FROM contract_tenant ct
            JOIN tenant t ON t.id = ct.tenant_id
            JOIN contract c ON c.id = ct.contract_id
            WHERE c.room_id IN (:roomIds)
              AND ct.is_lead = true
              AND c.terminated_date IS NULL
              AND c.start_date <= :today
              AND :today <= c.end_date
            ORDER BY c.room_id, c.start_date DESC, c.id DESC
            """, nativeQuery = true)
    List<Object[]> findLeadTenantNameByRoomIdsAndActiveOn(@Param("roomIds") Collection<Long> roomIds,
            @Param("today") LocalDate today);
}
