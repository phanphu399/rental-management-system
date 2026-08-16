package com.rental.reporting.infrastructure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.stereotype.Component;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.payment.domain.PaymentStatus;
import com.rental.room.domain.RoomStatus;

/**
 * Aggregate read-model queries for reporting (approved Phase 8 / ADR-0011).
 * Purely read-only EntityManager JPQL: figures are aggregated at the SQL level
 * (never hydrating full entity graphs) and every building scope is filtered by
 * landlord ownership ({@code b.ownerId = :ownerId}) so a client-supplied
 * buildingId can never leak another landlord's data. Results are returned as
 * scalar rows and mapped by the services.
 */
@Component
public class ReportQueries {

    /** Statuses that count as revenue and are included in debt (PAID contributes zero). */
    private static final List<InvoiceStatus> ACTIVE_STATUSES =
            List.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.PAID);

    /**
     * Ownership-scope EXISTS on the invoice alias {@code i}: invoice -> contract
     * -> room -> building -> owner, with an optional buildingId filter. Mirrors
     * the pattern in InvoiceRepository.listByOwner.
     */
    private static final String OWNER_SCOPE = """
            EXISTS (SELECT 1 FROM Contract c JOIN Room r ON r.id = c.roomId
                    JOIN Building b ON b.id = r.buildingId
                    WHERE c.id = i.contractId AND b.ownerId = :ownerId AND b.deletedAt IS NULL
                      AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId))
            """;

    private final EntityManager em;

    public ReportQueries(EntityManager em) {
        this.em = em;
    }

    /** Accrued revenue per billingPeriod within [from, to]. Rows: [YearMonth, BigDecimal]. */
    @SuppressWarnings("unchecked")
    public List<Object[]> revenueByPeriod(Long ownerId, Long buildingId, YearMonth from, YearMonth to) {
        Query q = em.createQuery("""
                SELECT i.billingPeriod, SUM(i.total)
                FROM Invoice i
                WHERE i.billingPeriod >= :from AND i.billingPeriod <= :to
                  AND i.status IN :statuses
                  AND %s
                GROUP BY i.billingPeriod
                ORDER BY i.billingPeriod
                """.formatted(OWNER_SCOPE));
        bindOwner(q, ownerId, buildingId);
        q.setParameter("from", from);
        q.setParameter("to", to);
        q.setParameter("statuses", ACTIVE_STATUSES);
        return (List<Object[]>) q.getResultList();
    }

    /** Collected KPI per billingPeriod from RECORDED payment allocations. Rows: [YearMonth, BigDecimal]. */
    @SuppressWarnings("unchecked")
    public List<Object[]> collectedByPeriod(Long ownerId, Long buildingId, YearMonth from, YearMonth to) {
        Query q = em.createQuery("""
                SELECT i.billingPeriod, SUM(pa.amount)
                FROM PaymentAllocation pa, Payment p, Invoice i
                WHERE pa.paymentId = p.id AND pa.invoiceId = i.id
                  AND p.status = :recorded
                  AND i.billingPeriod >= :from AND i.billingPeriod <= :to
                  AND %s
                GROUP BY i.billingPeriod
                ORDER BY i.billingPeriod
                """.formatted(OWNER_SCOPE));
        bindOwner(q, ownerId, buildingId);
        q.setParameter("from", from);
        q.setParameter("to", to);
        q.setParameter("recorded", PaymentStatus.RECORDED);
        return (List<Object[]>) q.getResultList();
    }

    /** Current denominator: non-RETIRED, non-deleted rooms owned by the landlord. */
    public long totalActiveRooms(Long ownerId, Long buildingId) {
        Query q = em.createQuery("""
                SELECT COUNT(r.id)
                FROM Room r JOIN Building b ON b.id = r.buildingId
                WHERE b.ownerId = :ownerId AND b.deletedAt IS NULL
                  AND r.deletedAt IS NULL AND r.status <> :retired
                  AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId)
                """);
        bindOwner(q, ownerId, buildingId);
        q.setParameter("retired", RoomStatus.RETIRED);
        return ((Number) q.getSingleResult()).longValue();
    }

    /**
     * Distinct rooms occupied during the calendar month [monthStart, monthEnd]
     * (a room is counted at most once per month).
     */
    public long occupiedRooms(Long ownerId, Long buildingId, LocalDate monthStart, LocalDate monthEnd) {
        Query q = em.createQuery("""
                SELECT COUNT(DISTINCT c.roomId)
                FROM Contract c JOIN Room r ON r.id = c.roomId JOIN Building b ON b.id = r.buildingId
                WHERE b.ownerId = :ownerId AND b.deletedAt IS NULL AND r.deletedAt IS NULL
                  AND (CAST(:buildingId AS long) IS NULL OR r.buildingId = :buildingId)
                  AND c.startDate <= :monthEnd
                  AND COALESCE(c.terminatedDate, c.endDate) >= :monthStart
                """);
        bindOwner(q, ownerId, buildingId);
        q.setParameter("monthStart", monthStart);
        q.setParameter("monthEnd", monthEnd);
        return ((Number) q.getSingleResult()).longValue();
    }

    /**
     * Debt summary for one building. Row: [invoiceCount, totalOutstanding,
     * overdueInvoiceCount, overdueAmount]. With {@code overdueOnly} the same
     * aggregates are restricted to overdue invoices only.
     */
    public Object[] debtSummary(Long ownerId, Long buildingId, boolean overdueOnly, LocalDate today) {
        String overdueFilter = overdueOnly ? "AND i.dueDate < :today AND (i.total - i.paidAmount) > 0" : "";
        Query q = em.createQuery("""
                SELECT COUNT(i.id),
                       SUM(i.total - i.paidAmount),
                       COUNT(CASE WHEN i.dueDate < :today AND (i.total - i.paidAmount) > 0 THEN 1 END),
                       SUM(CASE WHEN i.dueDate < :today AND (i.total - i.paidAmount) > 0
                                THEN (i.total - i.paidAmount) ELSE 0 END)
                FROM Invoice i
                WHERE i.status IN :statuses
                  %s
                  AND %s
                """.formatted(overdueFilter, OWNER_SCOPE));
        bindOwner(q, ownerId, buildingId);
        q.setParameter("statuses", ACTIVE_STATUSES);
        q.setParameter("today", today);
        return (Object[]) q.getSingleResult();
    }

    private void bindOwner(Query q, Long ownerId, Long buildingId) {
        q.setParameter("ownerId", ownerId);
        q.setParameter("buildingId", buildingId);
    }
}