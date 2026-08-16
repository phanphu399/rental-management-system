package com.rental.ai.application;

import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import com.rental.ai.api.ConsumptionAnalysisResponse;
import com.rental.ai.domain.ConsumptionAnalyzerPort;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;

/**
 * Consumption analysis use cases (Phase 9). Thin wrapper over the analyzer port;
 * the deterministic implementation keeps all metering read-path rules intact.
 */
@Service
public class ConsumptionAnalysisService {

    private final ConsumptionAnalyzerPort analyzer;

    public ConsumptionAnalysisService(ConsumptionAnalyzerPort analyzer) {
        this.analyzer = analyzer;
    }

    public ConsumptionAnalysisResponse analyzeRoom(CurrentUser caller, long roomId, YearMonth from, YearMonth to,
            MeterType meterType) {
        return analyzer.analyzeRoom(caller, roomId, from, to, meterType);
    }

    public List<ConsumptionAnalysisResponse> analyzeBuilding(CurrentUser caller, long buildingId, YearMonth from,
            YearMonth to, MeterType meterType) {
        return analyzer.analyzeBuilding(caller, buildingId, from, to, meterType);
    }
}