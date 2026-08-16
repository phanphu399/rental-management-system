package com.rental.ai.infrastructure;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import com.rental.ai.api.AnomalyResponse;
import com.rental.ai.domain.AnomalyDetectorPort;
import com.rental.metering.domain.MeterType;
import com.rental.room.api.RoomResponse;
import com.rental.room.application.RoomService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Deterministic consumption-anomaly heuristic (Phase 9). A room is flagged when
 * the period's consumption is at least {@value #THRESHOLD}x its trailing
 * 3-month average. Always advisory ({@code isSuggestion=true}) and read-only;
 * never influences billing or any other business mutation.
 */
@Component
public class HeuristicAnomalyDetector implements AnomalyDetectorPort {

    private static final BigDecimal THRESHOLD = new BigDecimal("1.5");
    private static final BigDecimal HIGH = new BigDecimal("2.0");
    private static final int BASELINE_MONTHS = 3;
    private static final int RATIO_SCALE = 4;

    private final MeterReadingAggregator aggregator;
    private final RoomService roomService;

    public HeuristicAnomalyDetector(MeterReadingAggregator aggregator, RoomService roomService) {
        this.aggregator = aggregator;
        this.roomService = roomService;
    }

    @Override
    public List<AnomalyResponse> detectRoom(CurrentUser caller, long roomId, YearMonth period, MeterType meterType) {
        YearMonth effectivePeriod = period != null ? period : YearMonth.now(ZoneOffset.UTC);
        return detect(caller, roomId, null, effectivePeriod, meterType);
    }

    @Override
    public List<AnomalyResponse> detectBuilding(CurrentUser caller, long buildingId, YearMonth period,
            MeterType meterType) {
        YearMonth effectivePeriod = period != null ? period : YearMonth.now(ZoneOffset.UTC);
        List<RoomResponse> rooms = roomService.list(caller, buildingId, Pageable.unpaged()).getContent();
        List<AnomalyResponse> result = new ArrayList<>();
        for (RoomResponse room : rooms) {
            result.addAll(detect(caller, room.id(), room.roomCode(), effectivePeriod, meterType));
        }
        return result;
    }

    private List<AnomalyResponse> detect(CurrentUser caller, long roomId, String roomCode, YearMonth period,
            MeterType meterType) {
        BigDecimal current = aggregator.sumConsumption(caller, roomId, period, period, meterType);
        BigDecimal baseline = trailingAverage(caller, roomId, period, meterType);
        if (current == null || baseline == null || baseline.signum() <= 0) {
            return List.of();
        }
        BigDecimal ratio = current.divide(baseline, RATIO_SCALE, RoundingMode.HALF_UP);
        if (ratio.compareTo(THRESHOLD) < 0) {
            return List.of();
        }
        String confidence = ratio.compareTo(HIGH) >= 0 ? "HIGH" : "MEDIUM";
        if (roomCode == null && caller.role() == Role.LANDLORD) {
            roomCode = roomService.get(caller, roomId).roomCode();
        }
        String reason = String.format(
                "Tiêu thụ %s cao hơn %s lần so với trung bình %d tháng gần nhất (%s).",
                MeterReadingAggregator.money(current), ratio.stripTrailingZeros().toPlainString(),
                BASELINE_MONTHS, MeterReadingAggregator.money(baseline));
        return List.of(new AnomalyResponse(roomId, roomCode, period, MeterReadingAggregator.money(current),
                MeterReadingAggregator.money(baseline), ratio, confidence, true, reason));
    }

    private BigDecimal trailingAverage(CurrentUser caller, long roomId, YearMonth period, MeterType meterType) {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 1; i <= BASELINE_MONTHS; i++) {
            YearMonth month = period.minusMonths(i);
            BigDecimal value = aggregator.sumConsumption(caller, roomId, month, month, meterType);
            total = total.add(value != null ? value : BigDecimal.ZERO);
        }
        return total.divide(BigDecimal.valueOf(BASELINE_MONTHS), RATIO_SCALE, RoundingMode.HALF_UP);
    }
}