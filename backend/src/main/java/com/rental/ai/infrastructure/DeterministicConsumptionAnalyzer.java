package com.rental.ai.infrastructure;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import com.rental.ai.api.ConsumptionAnalysisResponse;
import com.rental.ai.domain.ConsumptionAnalyzerPort;
import com.rental.metering.domain.MeterType;
import com.rental.room.api.RoomResponse;
import com.rental.room.application.RoomService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Deterministic consumption analysis (Phase 9). Rooms and readings are always
 * resolved through the existing read services, so building ownership and
 * tenant contract-membership rules stay enforced. FINAL readings only.
 */
@Component
public class DeterministicConsumptionAnalyzer implements ConsumptionAnalyzerPort {

    private final MeterReadingAggregator aggregator;
    private final RoomService roomService;

    public DeterministicConsumptionAnalyzer(MeterReadingAggregator aggregator, RoomService roomService) {
        this.aggregator = aggregator;
        this.roomService = roomService;
    }

    @Override
    public ConsumptionAnalysisResponse analyzeRoom(CurrentUser caller, long roomId, YearMonth from, YearMonth to,
            MeterType meterType) {
        YearMonth effectiveFrom = from != null ? from : MeterReadingAggregator.defaultFrom();
        YearMonth effectiveTo = to != null ? to : MeterReadingAggregator.defaultTo();
        String roomCode = caller.role() == Role.LANDLORD ? roomService.get(caller, roomId).roomCode() : null;
        return build(caller, roomId, roomCode, effectiveFrom, effectiveTo, meterType);
    }

    @Override
    public List<ConsumptionAnalysisResponse> analyzeBuilding(CurrentUser caller, long buildingId, YearMonth from,
            YearMonth to, MeterType meterType) {
        YearMonth effectiveFrom = from != null ? from : MeterReadingAggregator.defaultFrom();
        YearMonth effectiveTo = to != null ? to : MeterReadingAggregator.defaultTo();
        List<RoomResponse> rooms = roomService.list(caller, buildingId, Pageable.unpaged()).getContent();
        List<ConsumptionAnalysisResponse> result = new ArrayList<>();
        for (RoomResponse room : rooms) {
            result.add(build(caller, room.id(), room.roomCode(), effectiveFrom, effectiveTo, meterType));
        }
        return result;
    }

    private ConsumptionAnalysisResponse build(CurrentUser caller, long roomId, String roomCode, YearMonth from,
            YearMonth to, MeterType meterType) {
        return new ConsumptionAnalysisResponse(roomId, roomCode, from, to,
                MeterReadingAggregator.money(aggregator.sumConsumption(caller, roomId, from, to, meterType)),
                aggregator.readingCount(caller, roomId, from, to, meterType));
    }
}