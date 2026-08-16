package com.rental.billing.infrastructure;

import java.time.YearMonth;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rental.billing.domain.UtilityRate;
import com.rental.metering.domain.MeterType;

/**
 * Utility rate repository. Rates are append-only per (building, type,
 * effectiveFrom); the rate applicable to a billing period is the latest
 * effectiveFrom &lt;= period. List reads are ownership-scoped through the
 * building's owner.
 */
public interface UtilityRateRepository extends JpaRepository<UtilityRate, Long> {

    boolean existsByBuildingIdAndMeterTypeAndEffectiveFrom(Long buildingId, MeterType meterType,
            YearMonth effectiveFrom);

    /** The rate applicable to a period: latest effectiveFrom &lt;= period. */
    Optional<UtilityRate> findTopByBuildingIdAndMeterTypeAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
            Long buildingId, MeterType meterType, YearMonth period);

    @Query(value = """
            SELECT ur FROM UtilityRate ur
            WHERE EXISTS (SELECT 1 FROM Building b WHERE b.id = ur.buildingId
                          AND b.ownerId = :ownerId AND b.deletedAt IS NULL)
              AND (CAST(:buildingId AS long) IS NULL OR ur.buildingId = :buildingId)
              AND (:type IS NULL OR ur.meterType = :type)
            """, countQuery = """
            SELECT COUNT(ur) FROM UtilityRate ur
            WHERE EXISTS (SELECT 1 FROM Building b WHERE b.id = ur.buildingId
                          AND b.ownerId = :ownerId AND b.deletedAt IS NULL)
              AND (CAST(:buildingId AS long) IS NULL OR ur.buildingId = :buildingId)
              AND (:type IS NULL OR ur.meterType = :type)
            """)
    Page<UtilityRate> listByOwner(@Param("ownerId") Long ownerId, @Param("buildingId") Long buildingId,
            @Param("type") MeterType type, Pageable pageable);
}
