package com.rental.metering.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.CorrectionReasonRequiredException;
import com.rental.common.error.DuplicateFinalReadingException;
import com.rental.common.error.MeterNotActiveException;
import com.rental.common.error.MeterNotFoundException;
import com.rental.common.error.MeterReadingDecreaseException;
import com.rental.common.error.MeterReadingNotFoundException;
import com.rental.common.error.ReadingNotEditableException;
import com.rental.common.error.ReadingPeriodInvalidException;
import com.rental.metering.api.CorrectMeterReadingRequest;
import com.rental.metering.api.CreateMeterReadingRequest;
import com.rental.metering.api.MeterBulkReadingsEntry;
import com.rental.metering.api.MeterReadingResponse;
import com.rental.metering.api.MeterReadingResponse.CorrectionResponse;
import com.rental.metering.api.UpdateMeterReadingRequest;
import com.rental.metering.domain.Meter;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeteringRules;
import com.rental.metering.domain.MeterReadingCorrection;
import com.rental.metering.domain.MeterReadingStatus;
import com.rental.metering.infrastructure.MeterReadingCorrectionRepository;
import com.rental.metering.infrastructure.MeterReadingRepository;
import com.rental.metering.infrastructure.MeterRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;

/**
 * Reading use cases (spec sections 9/19, ADR-0008). Writes are LANDLORD-only
 * behind {@link MeteringAccess}; tenants read the history of rooms covered by
 * their own contracts. DRAFT readings are editable/deletable in place; FINAL
 * readings are immutable in place and change only through an append-only
 * correction record with a mandatory reason. The DB unique index and CHECK
 * constraints are the concurrency backstop.
 */
@Service
public class MeterReadingService {

    private final MeterReadingRepository readingRepository;
    private final MeterReadingCorrectionRepository correctionRepository;
    private final MeterRepository meterRepository;
    private final RoomRepository roomRepository;
    private final MeteringAccess meteringAccess;
    private final MeterReadingRecorder recorder;
    private final AuditLogService auditLogService;

    public MeterReadingService(MeterReadingRepository readingRepository,
            MeterReadingCorrectionRepository correctionRepository, MeterRepository meterRepository,
            RoomRepository roomRepository, MeteringAccess meteringAccess, MeterReadingRecorder recorder,
            AuditLogService auditLogService) {
        this.readingRepository = readingRepository;
        this.correctionRepository = correctionRepository;
        this.meterRepository = meterRepository;
        this.roomRepository = roomRepository;
        this.meteringAccess = meteringAccess;
        this.recorder = recorder;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public MeterReadingResponse create(CurrentUser caller, long meterId, CreateMeterReadingRequest request) {
        Meter meter = meteringAccess.requireMeterManagedByLandlord(caller, meterId);
        if (!meter.isActive()) {
            throw new MeterNotActiveException();
        }
        MeterReading reading = recorder.record(meter, request.readingDate(), request.billingPeriod(),
                request.value(), request.source(), request.note(), caller.id(), false);
        MeterReadingResponse response = toResponse(reading);
        auditLogService.record(caller.id(), "READING_CREATE", "meter_reading", reading.getId(), null, response);
        return response;
    }

    @Transactional(readOnly = true)
    public Page<MeterReadingResponse> list(CurrentUser caller, long meterId, MeterReadingStatus status,
            YearMonth from, YearMonth to, Pageable pageable) {
        meteringAccess.requireMeterVisible(caller, meterId);
        return readingRepository.listByMeter(meterId, status, from, to, pageable)
                .map(this::toListResponse);
    }

    @Transactional(readOnly = true)
    public Page<MeterReadingResponse> listByRoom(CurrentUser caller, long roomId, MeterReadingStatus status,
            YearMonth from, YearMonth to, Pageable pageable) {
        meteringAccess.requireRoomVisible(caller, roomId);
        return readingRepository.listByRoom(roomId, status, from, to, pageable)
                .map(this::toListResponse);
    }

    @Transactional(readOnly = true)
    public MeterReadingResponse get(CurrentUser caller, long id) {
        return toResponse(requireReadingVisible(caller, id));
    }

    @Transactional
    public MeterReadingResponse update(CurrentUser caller, long id, UpdateMeterReadingRequest request) {
        MeterReading reading = requireManagedReading(caller, id);
        if (!reading.isDraft()) {
            throw new ReadingNotEditableException();
        }
        if (!MeteringRules.isReadingDateInWindow(request.readingDate(), request.billingPeriod())) {
            throw new ReadingPeriodInvalidException();
        }
        Meter meter = meterRepository.findById(reading.getMeterId()).orElseThrow(MeterNotFoundException::new);
        if (readingRepository.existsByMeterIdAndBillingPeriodAndIdNot(meter.getId(), request.billingPeriod(),
                reading.getId())) {
            throw new DuplicateFinalReadingException();
        }
        BigDecimal previous = readingRepository
                .findTopByMeterIdAndBillingPeriodBeforeOrderByBillingPeriodDesc(meter.getId(),
                        request.billingPeriod())
                .map(MeterReading::getValue).orElse(BigDecimal.ZERO);
        if (!MeteringRules.isMonotonic(request.value(), previous)) {
            throw new MeterReadingDecreaseException();
        }
        Optional<MeterReading> next = readingRepository
                .findTopByMeterIdAndBillingPeriodAfterOrderByBillingPeriodAsc(meter.getId(),
                        request.billingPeriod());
        if (next.isPresent() && request.value().compareTo(next.get().getValue()) > 0) {
            throw new MeterReadingDecreaseException();
        }
        MeterReadingResponse before = toResponse(reading);
        reading.update(request.readingDate(), request.billingPeriod(), request.value(), request.source(),
                request.note());
        reading.updatePreviousValue(previous);
        readingRepository.save(reading);
        MeterReadingResponse after = toResponse(reading);
        auditLogService.record(caller.id(), "READING_UPDATE", "meter_reading", reading.getId(), before, after);
        return after;
    }

    @Transactional
    public MeterReadingResponse finalize(CurrentUser caller, long id) {
        MeterReading reading = requireManagedReading(caller, id);
        if (reading.isFinal()) {
            return toResponse(reading);
        }
        reading.finalize();
        readingRepository.save(reading);
        MeterReadingResponse after = toResponse(reading);
        auditLogService.record(caller.id(), "READING_FINALIZE", "meter_reading", reading.getId(), null, after);
        return after;
    }

    @Transactional
    public MeterReadingResponse correct(CurrentUser caller, long id, CorrectMeterReadingRequest request) {
        MeterReading reading = requireManagedReading(caller, id);
        if (!reading.isFinal()) {
            throw new ReadingNotEditableException();
        }
        String reason = request.reason().trim();
        if (reason.isBlank()) {
            throw new CorrectionReasonRequiredException();
        }
        BigDecimal corrected = request.correctedValue();
        if (corrected.signum() < 0) {
            throw new MeterReadingDecreaseException();
        }
        if (!MeteringRules.isMonotonic(corrected, reading.getPreviousValue())) {
            throw new MeterReadingDecreaseException();
        }
        Optional<MeterReading> next = readingRepository
                .findTopByMeterIdAndBillingPeriodAfterOrderByBillingPeriodAsc(reading.getMeterId(),
                        reading.getBillingPeriod());
        if (next.isPresent() && corrected.compareTo(next.get().getValue()) > 0) {
            throw new MeterReadingDecreaseException();
        }
        if (corrected.compareTo(reading.getValue()) != 0) {
            correctionRepository.save(new MeterReadingCorrection(reading.getId(), reading.getValue(), corrected,
                    reason, caller.id()));
            reading.applyCorrection(corrected);
            readingRepository.save(reading);
        }
        MeterReadingResponse after = toResponse(reading);
        auditLogService.record(caller.id(), "READING_CORRECT", "meter_reading", reading.getId(), null, after);
        return after;
    }

    @Transactional
    public void delete(CurrentUser caller, long id) {
        MeterReading reading = requireManagedReading(caller, id);
        if (!reading.isDraft()) {
            throw new ReadingNotEditableException();
        }
        MeterReadingResponse before = toResponse(reading);
        readingRepository.delete(reading);
        auditLogService.record(caller.id(), "READING_DELETE", "meter_reading", reading.getId(), before, null);
    }

    @Transactional(readOnly = true)
    public List<CorrectionResponse> corrections(CurrentUser caller, long readingId) {
        requireReadingVisible(caller, readingId);
        return correctionRepository.findByReadingIdOrderByIdAsc(readingId).stream()
                .map(this::toCorrection).toList();
    }

    /**
     * Bulk monthly recording grid (Phase 5): every driver meter still installed
     * on the landlord's rooms (optionally one building) with its preceding
     * reading and any reading already recorded for the target period. Rows are
     * prefilled so the landlord can walk the month top-to-bottom and save
     * straight from the grid.
     */
    @Transactional(readOnly = true)
    public List<MeterBulkReadingsEntry> bulkReadings(CurrentUser caller, Long buildingId, YearMonth period) {
        if (buildingId != null) {
            meteringAccess.requireBuildingManagedByLandlord(caller, buildingId);
        }
        List<Meter> meters = meterRepository.listActiveForLandlord(caller.id(), buildingId);
        if (meters.isEmpty()) {
            return List.of();
        }
        List<Long> meterIds = meters.stream().map(Meter::getId).toList();
        Map<Long, BigDecimal> lastValues = new HashMap<>();
        Map<Long, YearMonth> lastPeriods = new HashMap<>();
        for (Object[] row : readingRepository.findLatestBeforePeriod(meterIds, period.atDay(1))) {
            Long meterId = ((Number) row[1]).longValue();
            LocalDate periodDate = ((java.sql.Date) row[2]).toLocalDate();
            lastValues.put(meterId, (BigDecimal) row[3]);
            lastPeriods.put(meterId, YearMonth.from(periodDate));
        }
        Map<Long, MeterReading> existing = readingRepository.findByMeterIdInAndBillingPeriod(meterIds, period)
                .stream().collect(Collectors.toMap(MeterReading::getMeterId, m -> m));
        Map<Long, Room> rooms = roomRepository
                .findAllById(meters.stream().map(Meter::getRoomId).distinct().collect(Collectors.toList()))
                .stream().collect(Collectors.toMap(Room::getId, m -> m));

        List<MeterBulkReadingsEntry> entries = new ArrayList<>(meters.size());
        for (Meter meter : meters) {
            Room room = rooms.get(meter.getRoomId());
            BigDecimal last = lastValues.get(meter.getId());
            YearMonth lastPeriod = lastPeriods.get(meter.getId());
            MeterReading current = existing.get(meter.getId());
            entries.add(new MeterBulkReadingsEntry(meter.getId(), meter.getRoomId(),
                    room != null ? room.getRoomCode() : "?",
                    room != null ? room.getFloor() : 0,
                    room != null ? room.getRoomType().name() : "",
                    meter.getMeterType(), meter.getSerialNumber(), period.toString(),
                    last != null ? money(last) : null,
                    lastPeriod != null ? lastPeriod.toString() : null,
                    current != null ? current.getId() : null,
                    current != null ? money(current.getValue()) : null,
                    current != null ? current.getStatus() : null));
        }
        return entries;
    }

    private MeterReading requireManagedReading(CurrentUser caller, long id) {
        MeterReading reading = readingRepository.findById(id).orElseThrow(MeterReadingNotFoundException::new);
        meteringAccess.requireMeterManagedByLandlord(caller, reading.getMeterId());
        return reading;
    }

    private MeterReading requireReadingVisible(CurrentUser caller, long id) {
        MeterReading reading = readingRepository.findById(id).orElseThrow(MeterReadingNotFoundException::new);
        meteringAccess.requireMeterVisible(caller, reading.getMeterId());
        return reading;
    }

    private MeterReadingResponse toListResponse(MeterReading reading) {
        return toResponse(reading, List.of());
    }

    private MeterReadingResponse toResponse(MeterReading reading) {
        List<CorrectionResponse> corrections = correctionRepository
                .findByReadingIdOrderByIdAsc(reading.getId()).stream().map(this::toCorrection).toList();
        return toResponse(reading, corrections);
    }

    private MeterReadingResponse toResponse(MeterReading reading, List<CorrectionResponse> corrections) {
        return new MeterReadingResponse(reading.getId(), reading.getMeterId(), reading.getReadingDate(),
                reading.getBillingPeriod(), money(reading.getValue()), money(reading.getPreviousValue()),
                money(reading.consumption()), reading.getSource(), reading.getStatus(),
                reading.isEligibleForBilling(), reading.getNote(), reading.getRecordedBy(), reading.getCreatedAt(),
                reading.getUpdatedAt(), corrections);
    }

    private CorrectionResponse toCorrection(MeterReadingCorrection correction) {
        return new CorrectionResponse(correction.getId(), money(correction.getOriginalValue()),
                money(correction.getCorrectedValue()), correction.getReason(), correction.getCorrectedBy(),
                correction.getCreatedAt());
    }

    private String money(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
