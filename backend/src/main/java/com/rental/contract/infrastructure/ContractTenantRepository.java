package com.rental.contract.infrastructure;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rental.contract.domain.ContractTenant;

/**
 * Contract <-> tenant join repository. The occupied_range column mirrors the
 * parent contract's effective range (half-open, inclusive calendar-day model)
 * and is maintained ONLY here via native SQL, inside the same transaction as
 * the contract mutation: rows are inserted with a range computed from the
 * contract's dates, and {@link #syncOccupiedRange(Long)} copies the contract's
 * generated occupied_range after a termination/end-date change. The tenant
 * overlap EXCLUDE constraint (ex_contract_tenant_no_overlap) is enforced by the
 * database on insert.
 */
public interface ContractTenantRepository extends JpaRepository<ContractTenant, Long> {

    List<ContractTenant> findByContractId(Long contractId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ContractTenant ct where ct.contractId = :contractId")
    void deleteByContractId(@Param("contractId") Long contractId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO contract_tenant (contract_id, tenant_id, is_lead, occupied_range)
            VALUES (:contractId, :tenantId, :isLead,
                    daterange(CAST(:startDate AS date), CAST(:endExclusive AS date)))
            """, nativeQuery = true)
    void insertTenant(@Param("contractId") Long contractId, @Param("tenantId") Long tenantId,
            @Param("isLead") boolean isLead, @Param("startDate") LocalDate startDate,
            @Param("endExclusive") LocalDate endExclusive);

    /** Copies the parent contract's generated occupied_range into its join rows. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE contract_tenant ct SET occupied_range = c.occupied_range
            FROM contract c WHERE c.id = ct.contract_id AND c.id = :contractId
            """, nativeQuery = true)
    void syncOccupiedRange(@Param("contractId") Long contractId);

    /**
     * True when the given user account (role TENANT) is linked to a tenant that
     * is a party of the contract.
     */
    @Query("""
            SELECT COUNT(ct) > 0 FROM ContractTenant ct
            JOIN Tenant t ON t.id = ct.tenantId
            WHERE ct.contractId = :contractId AND t.userId = :userId
            """)
    boolean existsByContractIdAndTenantUserId(@Param("contractId") Long contractId, @Param("userId") Long userId);

    /**
     * Tenant read visibility for metering (Phase 4): true when the user account
     * (role TENANT) is linked to a tenant that is a party of ANY contract for
     * the room. Rooms outside the tenant's own contracts are never readable.
     */
    @Query("""
            SELECT COUNT(ct) > 0 FROM ContractTenant ct
            JOIN Tenant t ON t.id = ct.tenantId
            JOIN Contract c ON c.id = ct.contractId
            WHERE c.roomId = :roomId AND t.userId = :userId
            """)
    boolean existsByRoomIdAndTenantUserId(@Param("roomId") Long roomId, @Param("userId") Long userId);

    /**
     * True when the given tenant (by tenant id) is a party of ANY contract for
     * the room. Used to validate a landlord-supplied maintenance
     * submittedByTenantId against the tenant's real relationship to the room.
     */
    @Query("""
            SELECT COUNT(ct) > 0 FROM ContractTenant ct
            JOIN Contract c ON c.id = ct.contractId
            WHERE c.roomId = :roomId AND ct.tenantId = :tenantId
            """)
    boolean existsByRoomIdAndTenantId(@Param("roomId") Long roomId, @Param("tenantId") Long tenantId);

    /**
     * True when the given user account (role TENANT) is covered at the room by a
     * contract that is still in force (non-terminated and covering the date).
     * Maintenance submissions are only valid while the tenant actually leases
     * the room on the current date.
     */
    @Query("""
            SELECT COUNT(ct) > 0 FROM ContractTenant ct
            JOIN Tenant t ON t.id = ct.tenantId
            JOIN Contract c ON c.id = ct.contractId
            WHERE c.roomId = :roomId AND t.userId = :userId
              AND c.terminatedDate IS NULL AND c.startDate <= :date AND :date <= c.endDate
            """)
    boolean existsByRoomIdAndTenantUserIdAndActiveOn(@Param("roomId") Long roomId, @Param("userId") Long userId,
            @Param("date") LocalDate date);

    /**
     * True when the given tenant (by tenant id) is covered at the room by a
     * contract still in force on the given date. Used to validate a
     * landlord-supplied maintenance submittedByTenantId: the attributed tenant
     * must currently lease the room.
     */
    @Query("""
            SELECT COUNT(ct) > 0 FROM ContractTenant ct
            JOIN Contract c ON c.id = ct.contractId
            WHERE c.roomId = :roomId AND ct.tenantId = :tenantId
              AND c.terminatedDate IS NULL AND c.startDate <= :date AND :date <= c.endDate
            """)
    boolean existsByRoomIdAndTenantIdAndActiveOn(@Param("roomId") Long roomId, @Param("tenantId") Long tenantId,
            @Param("date") LocalDate date);

    /**
     * Phase 7 notification recipients (approved decisions 6/7): the user
     * accounts linked to tenants that are parties of the contract. Offline
     * tenants (no User account, userId null) are skipped — notifications are
     * delivered only to users.
     */
    @Query("""
            SELECT t.userId FROM ContractTenant ct
            JOIN Tenant t ON t.id = ct.tenantId
            WHERE ct.contractId = :contractId AND t.userId IS NOT NULL
            """)
    List<Long> findUserIdsByContractId(@Param("contractId") Long contractId);
}
