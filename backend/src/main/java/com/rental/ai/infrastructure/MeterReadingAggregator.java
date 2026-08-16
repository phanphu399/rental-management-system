package com.rental.ai.infrastructure;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import com.rental.metering.api.MeterReadingResponse;
import com.rental.metering.api.MeterResponse;
import com.rental.metering.application.MeterReadingService;
import com.rental.metering.application.MeterService;
import com.rental.metering.domain.MeterReadingStatus;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Shared deterministic aggregation over the metering read path (Phase 9). AI
 * never touches repositories directly; every figure here comes from
 * {@link MeterReadingService}/{@link MeterService}, which keep the role-aware
 * visibility rules intact. Tenants always aggregate all meters of a room (no
 * existing read path exposes meter-type filtering to tenants); landlords may
 * filter by {@link MeterType}.
 */
@Component
public class MeterReadingAggregator {

    private final MeterReadingService readingService;
    private final MeterService meterService;

    public MeterReadingAggregator(MeterReadingService readingService, MeterService meterService) {
        this.readingService = readingService;
        this.meterService = meterService;
    }

    /** Sum of FINAL-reading consumption values in [from, to] for a room. */
    public BigDecimal sumConsumption(CurrentUser caller, long roomId, YearMonth from, YearMonth to,
            MeterType meterType) {
        List<MeterReadingResponse> rows = readings(caller, roomId, from, to, meterType);
        return rows.stream().map(MeterReadingResponse::consumption).map(BigDecimal::new)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Number of FINAL readings counted for a room in [from, to]. */
    public int readingCount(CurrentUser caller, long roomId, YearMonth from, YearMonth to, MeterType meterType) {
        return readings(caller, roomId, from, to, meterType).size();
    }

    private List<MeterReadingResponse> readings(CurrentUser caller, long roomId, YearMonth from, YearMonth to,
            MeterType meterType) {
        if (caller.role() == Role.TENANT || meterType == null) {
            return readingService.listByRoom(caller, roomId, MeterReadingStatus.FINAL, from, to,
                    Pageable.unpaged()).getContent();
        }
        List<MeterResponse> meters = meterService.list(caller, roomId, meterType, null, Pageable.unpaged())
                .getContent();
        return meters.stream()
                .flatMap(meter -> readingService.list(caller, meter.id(), MeterReadingStatus.FINAL, from, to,
                        Pageable.unpaged()).getContent().stream())
                .toList();
    }

    static YearMonth defaultFrom() {
        return YearMonth.now(ZoneOffset.UTC).minusMonths(11);
    }

    static YearMonth defaultTo() {
        return YearMonth.now(ZoneOffset.UTC);
    }

    static String money(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}