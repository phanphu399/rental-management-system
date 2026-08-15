package com.rental.metering.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.MeterHasReadingsException;
import com.rental.common.error.MeterNotActiveException;
import com.rental.common.error.MeterReplacementInvalidException;
import com.rental.common.error.MeterSerialAlreadyUsedException;
import com.rental.common.error.MeterTypeConflictException;
import com.rental.metering.api.CreateMeterRequest;
import com.rental.metering.api.MeterReplacementResponse;
import com.rental.metering.api.MeterResponse;
import com.rental.metering.api.ReplaceMeterRequest;
import com.rental.metering.api.UpdateMeterRequest;
import com.rental.metering.domain.Meter;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeterStatus;
import com.rental.metering.domain.MeterType;
import com.rental.metering.domain.ReadingSource;
import com.rental.metering.infrastructure.MeterRepository;
import com.rental.metering.infrastructure.MeterReadingRepository;
import com.rental.security.usercontext.CurrentUser;

/**
 * Meter use cases (spec sections 9/19, ADR-0008). All writes are LANDLORD-only
 * and authorized through the owning building. A meter is created with at most
 * one ACTIVE per room/type and a globally unique serial; replacement is one
 * transaction (closing reading -> retire old -> new ACTIVE meter -> optional
 * opening reading). Only meters with zero readings and still ACTIVE can be
 * deleted; retired meters stay readable for history.
 */
@Service
public class MeterService {

    private final MeterRepository meterRepository;
    private final MeterReadingRepository readingRepository;
    private final MeteringAccess meteringAccess;
    private final MeterReadingRecorder readingRecorder;
    private final AuditLogService auditLogService;

    public MeterService(MeterRepository meterRepository, MeterReadingRepository readingRepository,
            MeteringAccess meteringAccess, MeterReadingRecorder readingRecorder,
            AuditLogService auditLogService) {
        this.meterRepository = meterRepository;
        this.readingRepository = readingRepository;
        this.meteringAccess = meteringAccess;
        this.readingRecorder = readingRecorder;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public MeterResponse create(CurrentUser caller, CreateMeterRequest request) {
        meteringAccess.requireRoomManagedByLandlord(caller, request.roomId());
        String serial = normalizeSerial(request.serialNumber());
        if (meterRepository.existsBySerialNumber(serial)) {
            throw new MeterSerialAlreadyUsedException();
        }
        if (meterRepository.existsByRoomIdAndMeterTypeAndStatus(request.roomId(), request.meterType(),
                MeterStatus.ACTIVE)) {
            throw new MeterTypeConflictException();
        }
        Meter meter = meterRepository.saveAndFlush(
                new Meter(request.roomId(), request.meterType(), serial, request.installedAt(), caller.id()));
        if (request.initialReadingValue() != null) {
            LocalDate initialDate = request.initialReadingDate() != null ? request.initialReadingDate()
                    : request.installedAt();
            ReadingSource initialSource = request.initialReadingSource() != null ? request.initialReadingSource()
                    : ReadingSource.MANUAL;
            readingRecorder.record(meter, initialDate, YearMonth.from(initialDate), request.initialReadingValue(),
                    initialSource, "initial reading at installation", caller.id(), true);
        }
        MeterResponse response = toResponse(meter);
        auditLogService.record(caller.id(), "METER_CREATE", "meter", meter.getId(), null, response);
        return response;
    }

    @Transactional(readOnly = true)
    public Page<MeterResponse> list(CurrentUser caller, long roomId, MeterType type, MeterStatus status,
            Pageable pageable) {
        meteringAccess.requireRoomManagedByLandlord(caller, roomId);
        return meterRepository.listByRoom(roomId, type, status, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public MeterResponse get(CurrentUser caller, long id) {
        return toResponse(meteringAccess.requireMeterManagedByLandlord(caller, id));
    }

    @Transactional
    public MeterResponse update(CurrentUser caller, long id, UpdateMeterRequest request) {
        Meter meter = meteringAccess.requireMeterManagedByLandlord(caller, id);
        String serial = normalizeSerial(request.serialNumber());
        if (meterRepository.existsBySerialNumberAndIdNot(serial, meter.getId())) {
            throw new MeterSerialAlreadyUsedException();
        }
        MeterResponse before = toResponse(meter);
        meter.updateSerialNumber(serial);
        MeterResponse after = toResponse(meterRepository.save(meter));
        auditLogService.record(caller.id(), "METER_UPDATE", "meter", meter.getId(), before, after);
        return after;
    }

    @Transactional
    public void delete(CurrentUser caller, long id) {
        Meter meter = meteringAccess.requireMeterManagedByLandlord(caller, id);
        if (!meter.isActive()) {
            throw new MeterNotActiveException();
        }
        if (readingRepository.existsByMeterId(meter.getId())) {
            throw new MeterHasReadingsException();
        }
        MeterResponse before = toResponse(meter);
        meterRepository.delete(meter);
        auditLogService.record(caller.id(), "METER_DELETE", "meter", meter.getId(), before, null);
    }

    @Transactional
    public MeterReplacementResponse replace(CurrentUser caller, long id, ReplaceMeterRequest request) {
        Meter oldMeter = meterRepository.findByIdForUpdate(id).orElseThrow(com.rental.common.error.MeterNotFoundException::new);
        meteringAccess.requireRoomManagedByLandlord(caller, oldMeter.getRoomId());
        if (!oldMeter.isActive()) {
            throw new MeterNotActiveException();
        }
        String newSerial = normalizeSerial(request.newSerialNumber());
        if (meterRepository.existsBySerialNumber(newSerial)) {
            throw new MeterSerialAlreadyUsedException();
        }
        if (request.newInstalledAt().isBefore(request.closingReadingDate())) {
            throw new MeterReplacementInvalidException();
        }
        MeterResponse oldBefore = toResponse(oldMeter);

        YearMonth closingPeriod = YearMonth.from(request.closingReadingDate());
        MeterReading closing = readingRecorder.record(oldMeter, request.closingReadingDate(), closingPeriod,
                request.closingReadingValue(), request.closingReadingSource(), "closing reading at replacement",
                caller.id(), true);
        oldMeter.retire(request.closingReadingDate());
        // Flush the retire BEFORE inserting the new ACTIVE meter so the partial
        // unique index (one ACTIVE per room/type) is not violated mid-transaction.
        meterRepository.saveAndFlush(oldMeter);

        Meter newMeter = meterRepository.saveAndFlush(new Meter(oldMeter.getRoomId(), oldMeter.getMeterType(),
                newSerial, request.newInstalledAt(), caller.id()));
        if (request.initialReadingValue() != null) {
            LocalDate initialDate = request.initialReadingDate() != null ? request.initialReadingDate()
                    : request.newInstalledAt();
            ReadingSource initialSource = request.initialReadingSource() != null ? request.initialReadingSource()
                    : ReadingSource.MANUAL;
            readingRecorder.record(newMeter, initialDate, YearMonth.from(initialDate),
                    request.initialReadingValue(), initialSource, "opening reading after replacement", caller.id(),
                    true);
        }
        MeterReplacementResponse response = new MeterReplacementResponse(toResponse(oldMeter), toResponse(newMeter),
                toReadingResponse(closing));
        auditLogService.record(caller.id(), "METER_REPLACE", "meter", newMeter.getId(), oldBefore, response);
        return response;
    }

    private String normalizeSerial(String serial) {
        return serial.trim().toUpperCase();
    }

    private MeterResponse toResponse(Meter meter) {
        return new MeterResponse(meter.getId(), meter.getRoomId(), meter.getMeterType(), meter.getSerialNumber(),
                meter.getInstalledAt(), meter.getRemovedAt(), meter.getStatus(), meter.getCreatedAt(),
                meter.getUpdatedAt());
    }

    private com.rental.metering.api.MeterReadingResponse toReadingResponse(MeterReading reading) {
        return new com.rental.metering.api.MeterReadingResponse(reading.getId(), reading.getMeterId(),
                reading.getReadingDate(), reading.getBillingPeriod(), money(reading.getValue()),
                money(reading.getPreviousValue()), money(reading.consumption()), reading.getSource(),
                reading.getStatus(), reading.isEligibleForBilling(), reading.getNote(), reading.getRecordedBy(),
                reading.getCreatedAt(), reading.getUpdatedAt(), java.util.List.of());
    }

    private String money(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
