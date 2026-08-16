package com.rental.billing.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.rental.billing.application.UtilityRateService;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Utility rate API (decision 3). LANDLORD-only, append-only, per building.
 */
@RestController
@RequestMapping("/api/v1/utility-rates")
@PreAuthorize("hasRole('LANDLORD')")
public class UtilityRateController {

    private final UtilityRateService utilityRateService;

    public UtilityRateController(UtilityRateService utilityRateService) {
        this.utilityRateService = utilityRateService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UtilityRateResponse create(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody CreateUtilityRateRequest request) {
        return utilityRateService.create(caller, request);
    }

    @GetMapping
    public Page<UtilityRateResponse> list(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) MeterType meterType,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return utilityRateService.list(caller, buildingId, meterType, pageable);
    }

    @GetMapping("/{id}")
    public UtilityRateResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return utilityRateService.get(caller, id);
    }
}
