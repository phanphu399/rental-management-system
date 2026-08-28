package com.rental.metering.infrastructure;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import com.rental.metering.domain.Meter;
import com.rental.metering.domain.MeterStatus;
import com.rental.metering.domain.MeterType;

/**
 * Meter repository. Meters are always queried under a validated, owned room
 * (ownership asserted by the service/AccessPolicy). serial_number is globally
 * unique; the DB partial unique indexes enforce one ACTIVE meter per room/type
 * as the concurrency backstop.
 */
public interface MeterRepository extends JpaRepository<Meter, Long> {

    Page<Meter> findByRoomId(Long roomId, Pageable pageable);

    @Query(value = """
            SELECT m FROM Meter m
            WHERE m.roomId = :roomId
              AND (:type IS NULL OR m.meterType = :type)
              AND (:status IS NULL OR m.status = :status)
            """, countQuery = """
            SELECT COUNT(m) FROM Meter m
            WHERE m.roomId = :roomId
              AND (:type IS NULL OR m.meterType = :type)
              AND (:status IS NULL OR m.status = :status)
            """)
    Page<Meter> listByRoom(@Param("roomId") Long roomId, @Param("type") MeterType type,
            @Param("status") MeterStatus status, Pageable pageable);

    boolean existsByRoomIdAndMeterTypeAndStatus(Long roomId, MeterType meterType, MeterStatus status);

    boolean existsBySerialNumber(String serialNumber);

    boolean existsBySerialNumberAndIdNot(String serialNumber, Long id);

    /**
     * Pessimistic row lock on the meter during replacement so two concurrent
     * replacements of the same room/type serialize deterministically.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Meter m WHERE m.id = :id")
    Optional<Meter> findByIdForUpdate(@Param("id") Long id);

    /**
     * Billing input (Phase 5): the meters of a room/type whose installed window
     * overlaps the billing period [firstDay, lastDay]. Used to decide which
     * readings are required for billing and to sum consumption across meters
     * (e.g. a meter replaced mid-period contributes its closing reading and the
     * new meter contributes its opening reading).
     */
    @Query("""
            SELECT m FROM Meter m
            WHERE m.roomId = :roomId AND m.meterType = :type
              AND m.installedAt <= :lastDay
              AND (m.removedAt IS NULL OR m.removedAt >= :firstDay)
            ORDER BY m.installedAt, m.id
            """)
    List<Meter> findBillableForPeriod(@Param("roomId") Long roomId, @Param("type") MeterType type,
            @Param("firstDay") java.time.LocalDate firstDay, @Param("lastDay") java.time.LocalDate lastDay);

    /**
     * Bulk monthly recording scope: meters still installed (never replaced) on
     * the landlord's rooms, optionally restricted to one building. Ownership is
     * resolved at the SQL level via room -> building -> owner.
     */
    @Query("""
            SELECT m FROM Meter m, Room r, Building b
            WHERE r.id = m.roomId AND b.id = r.buildingId
              AND b.ownerId = :ownerId AND b.deletedAt IS NULL AND r.deletedAt IS NULL
              AND m.removedAt IS NULL
              AND (:buildingId IS NULL OR r.buildingId = :buildingId)
            ORDER BY r.roomCode, m.meterType, m.id
            """)
    List<Meter> listActiveForLandlord(@Param("ownerId") Long ownerId, @Param("buildingId") Long buildingId);
}
