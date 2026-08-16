package com.rental.ai.domain;

import java.time.YearMonth;
import java.util.List;
import com.rental.ai.api.ConsumptionAnalysisResponse;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;

/**
 * Consumption analysis behind a port. Implementations aggregate FINAL readings
 * through the existing metering read path only (never repositories directly)
 * and must keep the caller's role-aware visibility rules intact.
 */
public interface ConsumptionAnalyzerPort {

    ConsumptionAnalysisResponse analyzeRoom(CurrentUser caller, long roomId, YearMonth from, YearMonth to,
            MeterType meterType);

    List<ConsumptionAnalysisResponse> analyzeBuilding(CurrentUser caller, long buildingId, YearMonth from,
            YearMonth to, MeterType meterType);
}