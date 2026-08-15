package com.rental.metering.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.rental.metering.application.MeterService;
import com.rental.metering.domain.MeterStatus;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Meter API (spec sections 9/19, ADR-0008). LANDLORD-only; every operation is
 * authorized through the owning building. roomId is required to list meters
 * because a meter always belongs to exactly one room. Replacement is
 * POST /meters/{id}/replace and runs in one transaction.
 */
@RestController
@RequestMapping("/api/v1/meters")
@PreAuthorize("hasRole('LANDLORD')")
public class MeterController {

    private final MeterService meterService;

    public MeterController(MeterService meterService) {
        this.meterService = meterService;
    }

    @PostMapping
    public MeterResponse create(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody CreateMeterRequest request) {
        return meterService.create(caller, request);
    }

    @GetMapping
    public Page<MeterResponse> list(@CurrentUserParameter CurrentUser caller,
            @RequestParam Long roomId,
            @RequestParam(required = false) MeterType type,
            @RequestParam(required = false) MeterStatus status,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return meterService.list(caller, roomId, type, status, pageable);
    }

    @GetMapping("/{id}")
    public MeterResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return meterService.get(caller, id);
    }

    @PutMapping("/{id}")
    public MeterResponse update(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody UpdateMeterRequest request) {
        return meterService.update(caller, id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        meterService.delete(caller, id);
    }

    @PostMapping("/{id}/replace")
    public MeterReplacementResponse replace(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody ReplaceMeterRequest request) {
        return meterService.replace(caller, id, request);
    }
}
