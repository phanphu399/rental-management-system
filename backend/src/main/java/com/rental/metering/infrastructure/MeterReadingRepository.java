package com.rental.metering.infrastructure;

import java.time.YearMonth;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeterReadingStatus;

/**
 * Meter reading repository. Readings belong to a meter (never a room/contract
 * directly). All list reads are scoped by meter or by the meter's room, which
 * the service authorizes through the owning building. Nullable filters are
 * bound explicitly so Hibernate can type them; the DB unique index
 * (meter_id, billing_period) is the concurrency backstop.
 */
public interface MeterReadingRepository extends JpaRepository<MeterReading, Long> {

    Optional<MeterReading> findByMeterIdAndBillingPeriod(Long meterId, YearMonth billingPeriod);

    boolean existsByMeterIdAndBillingPeriod(Long meterId, YearMonth billingPeriod);

    boolean existsByMeterIdAndBillingPeriodAndIdNot(Long meterId, YearMonth billingPeriod, Long id);

    boolean existsByMeterId(Long meterId);

    /** Immediately preceding reading on the same meter (strictly earlier period). */
    Optional<MeterReading> findTopByMeterIdAndBillingPeriodBeforeOrderByBillingPeriodDesc(Long meterId,
            YearMonth billingPeriod);

    /** Earliest following reading on the same meter (strictly later period). */
    Optional<MeterReading> findTopByMeterIdAndBillingPeriodAfterOrderByBillingPeriodAsc(Long meterId,
            YearMonth billingPeriod);

    @Query(value = """
            SELECT mr FROM MeterReading mr
            WHERE mr.meterId = :meterId
              AND (:status IS NULL OR mr.status = :status)
              AND (CAST(:from AS date) IS NULL OR mr.billingPeriod >= :from)
              AND (CAST(:to AS date) IS NULL OR mr.billingPeriod <= :to)
            """, countQuery = """
            SELECT COUNT(mr) FROM MeterReading mr
            WHERE mr.meterId = :meterId
              AND (:status IS NULL OR mr.status = :status)
              AND (CAST(:from AS date) IS NULL OR mr.billingPeriod >= :from)
              AND (CAST(:to AS date) IS NULL OR mr.billingPeriod <= :to)
            """)
    Page<MeterReading> listByMeter(@Param("meterId") Long meterId, @Param("status") MeterReadingStatus status,
            @Param("from") YearMonth from, @Param("to") YearMonth to, Pageable pageable);

    @Query(value = """
            SELECT mr FROM MeterReading mr
            WHERE mr.meterId IN (SELECT m.id FROM Meter m WHERE m.roomId = :roomId)
              AND (:status IS NULL OR mr.status = :status)
              AND (CAST(:from AS date) IS NULL OR mr.billingPeriod >= :from)
              AND (CAST(:to AS date) IS NULL OR mr.billingPeriod <= :to)
            """, countQuery = """
            SELECT COUNT(mr) FROM MeterReading mr
            WHERE mr.meterId IN (SELECT m.id FROM Meter m WHERE m.roomId = :roomId)
              AND (:status IS NULL OR mr.status = :status)
              AND (CAST(:from AS date) IS NULL OR mr.billingPeriod >= :from)
              AND (CAST(:to AS date) IS NULL OR mr.billingPeriod <= :to)
            """)
    Page<MeterReading> listByRoom(@Param("roomId") Long roomId, @Param("status") MeterReadingStatus status,
            @Param("from") YearMonth from, @Param("to") YearMonth to, Pageable pageable);
}
