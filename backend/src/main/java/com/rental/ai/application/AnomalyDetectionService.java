package com.rental.ai.application;

import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import com.rental.ai.api.AnomalyResponse;
import com.rental.ai.domain.AnomalyDetectorPort;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;

/**
 * Anomaly detection use cases (Phase 9). Thin wrapper over the detector port;
 * results are always advisory suggestions, never business decisions.
 */
@Service
public class AnomalyDetectionService {

    private final AnomalyDetectorPort detector;

    public AnomalyDetectionService(AnomalyDetectorPort detector) {
        this.detector = detector;
    }

    public List<AnomalyResponse> detectRoom(CurrentUser caller, long roomId, YearMonth period, MeterType meterType) {
        return detector.detectRoom(caller, roomId, period, meterType);
    }

    public List<AnomalyResponse> detectBuilding(CurrentUser caller, long buildingId, YearMonth period,
            MeterType meterType) {
        return detector.detectBuilding(caller, buildingId, period, meterType);
    }
}