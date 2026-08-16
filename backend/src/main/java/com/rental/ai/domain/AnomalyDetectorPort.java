package com.rental.ai.domain;

import java.time.YearMonth;
import java.util.List;
import com.rental.ai.api.AnomalyResponse;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;

/**
 * Deterministic consumption-anomaly detection behind a port. Suggestions are
 * always advisory ({@code isSuggestion=true}); they never drive billing or any
 * other business mutation.
 */
public interface AnomalyDetectorPort {

    List<AnomalyResponse> detectRoom(CurrentUser caller, long roomId, YearMonth period, MeterType meterType);

    List<AnomalyResponse> detectBuilding(CurrentUser caller, long buildingId, YearMonth period,
            MeterType meterType);
}