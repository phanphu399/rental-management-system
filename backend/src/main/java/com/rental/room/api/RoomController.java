package com.rental.room.api;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.rental.room.application.RoomService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Room CRUD (approved Phase 2 decisions). LANDLORD-only. Rooms are always
 * created/listed under a validated, owned building; room-by-id operations are
 * authorized through the owning building via
 * {@link com.rental.common.access.AccessPolicy}. DELETE is a soft delete.
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('LANDLORD')")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping("/buildings/{buildingId}/rooms")
    public RoomResponse create(@CurrentUserParameter CurrentUser caller, @PathVariable long buildingId,
            @Valid @RequestBody CreateRoomRequest request) {
        return roomService.create(caller, buildingId, request);
    }

    @GetMapping("/buildings/{buildingId}/rooms")
    public Page<RoomResponse> list(@CurrentUserParameter CurrentUser caller, @PathVariable long buildingId,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return roomService.list(caller, buildingId, pageable);
    }

    @GetMapping("/rooms/{id}")
    public RoomResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return roomService.get(caller, id);
    }

    @PutMapping("/rooms/{id}")
    public RoomResponse update(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody UpdateRoomRequest request) {
        return roomService.update(caller, id, request);
    }

    @DeleteMapping("/rooms/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        roomService.delete(caller, id);
    }
}
