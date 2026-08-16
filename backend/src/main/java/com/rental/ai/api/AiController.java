package com.rental.ai.api;

import java.time.YearMonth;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.rental.ai.application.AiQueryService;
import com.rental.ai.application.AnomalyDetectionService;
import com.rental.ai.application.ConsumptionAnalysisService;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * AI API (Phase 9). Read-only: every intent resolves to an existing application
 * read service. AI never receives credentials, tokens or cookies, and no AI
 * query is audited. All endpoints are behind the authenticated filter; the
 * LANDLORD-only GET endpoints additionally require building ownership via the
 * reused services.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final AiQueryService aiQueryService;
    private final ConsumptionAnalysisService consumptionAnalysisService;
    private final AnomalyDetectionService anomalyDetectionService;

    public AiController(AiQueryService aiQueryService, ConsumptionAnalysisService consumptionAnalysisService,
            AnomalyDetectionService anomalyDetectionService) {
        this.aiQueryService = aiQueryService;
        this.consumptionAnalysisService = consumptionAnalysisService;
        this.anomalyDetectionService = anomalyDetectionService;
    }

    @PostMapping("/query")
    @PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
    public AiQueryResponse query(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody AiQueryRequest request) {
        return aiQueryService.execute(caller, request);
    }

    @GetMapping("/analysis/consumption")
    @PreAuthorize("hasRole('LANDLORD')")
    public List<ConsumptionAnalysisResponse> consumption(@CurrentUserParameter CurrentUser caller,
            @RequestParam long buildingId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth to,
            @RequestParam(required = false) MeterType meterType) {
        return consumptionAnalysisService.analyzeBuilding(caller, buildingId, from, to, meterType);
    }

    @GetMapping("/anomalies")
    @PreAuthorize("hasRole('LANDLORD')")
    public List<AnomalyResponse> anomalies(@CurrentUserParameter CurrentUser caller,
            @RequestParam long buildingId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth period,
            @RequestParam(required = false) MeterType meterType) {
        return anomalyDetectionService.detectBuilding(caller, buildingId, period, meterType);
    }
}