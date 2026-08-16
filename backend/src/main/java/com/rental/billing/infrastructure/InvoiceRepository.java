package com.rental.billing.infrastructure;

import java.time.YearMonth;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceStatus;

/**
 * Invoice repository. Reads are ownership-scoped at the SQL level (landlord:
 * through contract -> room -> building owner; tenant: through a linked
 * contract_tenant row). The DB partial unique index
 * uq_invoice_contract_period (non-cancelled) is the idempotency/replacement
 * backstop; the application pre-check produces friendly skips.
 */
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Page<Invoice> findByContractIdOrderByBillingPeriodDesc(Long contractId, Pageable pageable);

    Optional<Invoice> findByContractIdAndBillingPeriodAndStatusNot(Long contractId, YearMonth billingPeriod,
            InvoiceStatus status);

    boolean existsByContractIdAndBillingPeriodAndStatusNot(Long contractId, YearMonth billingPeriod,
            InvoiceStatus status);

    /** Latest cancelled predecessor for a contract/period (for adjustment linking). */
    @Query("""
            SELECT i FROM Invoice i
            WHERE i.contractId = :contractId AND i.billingPeriod = :period AND i.status = 'CANCELLED'
            ORDER BY i.cancelledAt DESC, i.id DESC
            """)
    Optional<Invoice> findLatestCancelled(@Param("contractId") Long contractId,
            @Param("period") YearMonth period);

    @Query(value = """
            SELECT i FROM Invoice i
            WHERE EXISTS (SELECT 1 FROM Contract c JOIN Room r ON r.id = c.roomId
                          JOIN Building b ON b.id = r.buildingId
                          WHERE c.id = i.contractId AND b.ownerId = :ownerId AND b.deletedAt IS NULL
                            AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId)
                            AND (CAST(:roomId AS long) IS NULL OR c.roomId = :roomId)
                            AND (CAST(:contractId AS long) IS NULL OR c.id = :contractId))
              AND (CAST(:tenantId AS long) IS NULL OR EXISTS (
                  SELECT 1 FROM ContractTenant ct WHERE ct.contractId = i.contractId AND ct.tenantId = :tenantId))
              AND (:period IS NULL OR i.billingPeriod = :period)
              AND (:status IS NULL OR i.status = :status)
            """, countQuery = """
            SELECT COUNT(i) FROM Invoice i
            WHERE EXISTS (SELECT 1 FROM Contract c JOIN Room r ON r.id = c.roomId
                          JOIN Building b ON b.id = r.buildingId
                          WHERE c.id = i.contractId AND b.ownerId = :ownerId AND b.deletedAt IS NULL
                            AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId)
                            AND (CAST(:roomId AS long) IS NULL OR c.roomId = :roomId)
                            AND (CAST(:contractId AS long) IS NULL OR c.id = :contractId))
              AND (CAST(:tenantId AS long) IS NULL OR EXISTS (
                  SELECT 1 FROM ContractTenant ct WHERE ct.contractId = i.contractId AND ct.tenantId = :tenantId))
              AND (:period IS NULL OR i.billingPeriod = :period)
              AND (:status IS NULL OR i.status = :status)
            """)
    Page<Invoice> listByOwner(@Param("ownerId") Long ownerId, @Param("buildingId") Long buildingId,
            @Param("roomId") Long roomId, @Param("contractId") Long contractId, @Param("tenantId") Long tenantId,
            @Param("period") YearMonth period, @Param("status") InvoiceStatus status, Pageable pageable);

    @Query(value = """
            SELECT i FROM Invoice i
            WHERE EXISTS (SELECT 1 FROM ContractTenant ct JOIN Tenant t ON t.id = ct.tenantId
                          WHERE ct.contractId = i.contractId AND t.userId = :userId)
              AND (:period IS NULL OR i.billingPeriod = :period)
              AND (:status IS NULL OR i.status = :status)
            """, countQuery = """
            SELECT COUNT(i) FROM Invoice i
            WHERE EXISTS (SELECT 1 FROM ContractTenant ct JOIN Tenant t ON t.id = ct.tenantId
                          WHERE ct.contractId = i.contractId AND t.userId = :userId)
              AND (:period IS NULL OR i.billingPeriod = :period)
              AND (:status IS NULL OR i.status = :status)
            """)
    Page<Invoice> listForTenant(@Param("userId") Long userId, @Param("period") YearMonth period,
            @Param("status") InvoiceStatus status, Pageable pageable);
}
