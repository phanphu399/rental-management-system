package com.rental.building.api;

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
import com.rental.building.application.BuildingService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Building CRUD (approved Phase 2 decisions). LANDLORD-only; ownership is
 * enforced by {@link com.rental.common.access.AccessPolicy} (currentUser.id ==
 * building.owner_id) and owner-scoped repository queries. DELETE is a soft
 * delete.
 */
@RestController
@RequestMapping("/api/v1/buildings")
@PreAuthorize("hasRole('LANDLORD')")
public class BuildingController {

    private final BuildingService buildingService;

    public BuildingController(BuildingService buildingService) {
        this.buildingService = buildingService;
    }

    @PostMapping
    public BuildingResponse create(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody CreateBuildingRequest request) {
        return buildingService.create(caller, request);
    }

    @GetMapping
    public Page<BuildingResponse> list(@CurrentUserParameter CurrentUser caller,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return buildingService.list(caller, pageable);
    }

    @GetMapping("/{id}")
    public BuildingResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return buildingService.get(caller, id);
    }

    @PutMapping("/{id}")
    public BuildingResponse update(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody UpdateBuildingRequest request) {
        return buildingService.update(caller, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        buildingService.delete(caller, id);
    }
}
