package com.rental.room.infrastructure;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    long countByBuildingIdAndDeletedAtIsNull(Long buildingId);

    /**
     * Phase 7 maintenance scope: all room ids of the buildings owned by the
     * landlord (room -> building -> owner), soft-deleted rows excluded. Used to
     * seed the landlord's maintenance list.
     */
    @Query("""
            SELECT r.id FROM Room r JOIN Building b ON b.id = r.buildingId
            WHERE b.ownerId = :ownerId AND b.deletedAt IS NULL AND r.deletedAt IS NULL
            ORDER BY r.id
            """)
    List<Long> findIdsByBuildingOwner(@Param("ownerId") Long ownerId);
}
