package com.rental.metering.infrastructure;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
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
}
