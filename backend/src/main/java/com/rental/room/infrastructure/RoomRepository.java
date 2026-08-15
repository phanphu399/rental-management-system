package com.rental.room.infrastructure;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.room.domain.Room;

/**
 * Room repository. Rooms are always queried under a validated, owned building
 * (building ownership is asserted by the service/AccessPolicy before any room
 * operation). Soft-deleted rows are excluded everywhere.
 */
public interface RoomRepository extends JpaRepository<Room, Long> {

    Page<Room> findByBuildingIdAndDeletedAtIsNull(Long buildingId, Pageable pageable);

    Optional<Room> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByBuildingIdAndRoomCodeIgnoreCaseAndDeletedAtIsNull(Long buildingId, String roomCode);

    boolean existsByBuildingIdAndDeletedAtIsNull(Long buildingId);
}
