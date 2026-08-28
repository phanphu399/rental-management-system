package com.rental.metering.api;

import java.time.YearMonth;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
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
import com.rental.metering.application.MeterReadingService;
import com.rental.metering.application.MeteringAccess;
import com.rental.metering.domain.MeterReadingStatus;
import com.rental.metering.domain.MeterStatus;
import com.rental.metering.domain.MeterType;
import com.rental.metering.infrastructure.MeterRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Reading API (spec sections 9/19, ADR-0008). Available to LANDLORD (owning
 * building) and TENANT (rooms covered by own contracts); all mutations are
 * LANDLORD-only. Meter-scoped reads authorize through the meter's room;
 * GET /rooms/{roomId}/readings and GET /rooms/{roomId}/meters give tenants a
 * scoped entry point. billingPeriod query params use ISO "yyyy-MM".
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
public class MeterReadingController {

    private final MeterReadingService readingService;
    private final MeterRepository meterRepository;
    private final MeteringAccess meteringAccess;

    public MeterReadingController(MeterReadingService readingService,
            MeterRepository meterRepository, MeteringAccess meteringAccess) {
        this.readingService = readingService;
        this.meterRepository = meterRepository;
        this.meteringAccess = meteringAccess;
    }

    @PostMapping("/meters/{meterId}/readings")
    @PreAuthorize("hasRole('LANDLORD')")
    public MeterReadingResponse create(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @Valid @RequestBody CreateMeterReadingRequest request) {
        return readingService.create(caller, meterId, request);
    }

    @GetMapping("/meters/{meterId}/readings")
    public Page<MeterReadingResponse> list(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @RequestParam(required = false) MeterReadingStatus status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth to,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return readingService.list(caller, meterId, status, from, to, pageable);
    }

    @GetMapping("/meters/{meterId}/readings/{id}")
    public MeterReadingResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @PathVariable long id) {
        return readingService.get(caller, id);
    }

    @PutMapping("/meters/{meterId}/readings/{id}")
    @PreAuthorize("hasRole('LANDLORD')")
    public MeterReadingResponse update(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @PathVariable long id, @Valid @RequestBody UpdateMeterReadingRequest request) {
        return readingService.update(caller, id, request);
    }

    @PostMapping("/meters/{meterId}/readings/{id}/finalize")
    @PreAuthorize("hasRole('LANDLORD')")
    public MeterReadingResponse finalize(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @PathVariable long id) {
        return readingService.finalize(caller, id);
    }

    @PostMapping("/meters/{meterId}/readings/{id}/correct")
    @PreAuthorize("hasRole('LANDLORD')")
    public MeterReadingResponse correct(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @PathVariable long id, @Valid @RequestBody CorrectMeterReadingRequest request) {
        return readingService.correct(caller, id, request);
    }

    @DeleteMapping("/meters/{meterId}/readings/{id}")
    @PreAuthorize("hasRole('LANDLORD')")
    public void delete(@CurrentUserParameter CurrentUser caller, @PathVariable long meterId,
            @PathVariable long id) {
        readingService.delete(caller, id);
    }

    @GetMapping("/meters/{meterId}/readings/{id}/corrections")
    public List<MeterReadingResponse.CorrectionResponse> corrections(
            @CurrentUserParameter CurrentUser caller, @PathVariable long meterId, @PathVariable long id) {
        return readingService.corrections(caller, id);
    }

    @GetMapping("/rooms/{roomId}/readings")
    public Page<MeterReadingResponse> listByRoom(@CurrentUserParameter CurrentUser caller,
            @PathVariable long roomId,
            @RequestParam(required = false) MeterReadingStatus status,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth to,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return readingService.listByRoom(caller, roomId, status, from, to, pageable);
    }

    @GetMapping("/rooms/{roomId}/meters")
    public List<MeterResponse> metersByRoom(@CurrentUserParameter CurrentUser caller, @PathVariable long roomId,
            @RequestParam(required = false) MeterType type,
            @RequestParam(required = false) MeterStatus status) {
        meteringAccess.requireRoomVisible(caller, roomId);
        return meterRepository.listByRoom(roomId, type, status,
                Pageable.unpaged()).getContent().stream().map(MeterResponseMapper::toResponse).toList();
    }

    /**
     * Bulk monthly reading grid (Phase 5): LANDLORD-only, building-scoped, rows
     * prefixing each meter with its preceding reading and any existing reading
     * for the chosen period.
     */
    @GetMapping("/metering/bulk-readings")
    @PreAuthorize("hasRole('LANDLORD')")
    public List<MeterBulkReadingsEntry> bulkReadings(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) Long buildingId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth period) {
        return readingService.bulkReadings(caller, buildingId, period);
    }
}
