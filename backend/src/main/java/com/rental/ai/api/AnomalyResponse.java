package com.rental.ai.api;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Deterministic consumption-anomaly suggestion (Phase 9). Always advisory
 * ({@code isSuggestion=true}); never drives billing or any mutation.
 * {@code ratio} = current-period consumption / trailing-3-month average,
 * {@code confidence} is a deterministic label (HIGH/MEDIUM/LOW).
 */
public record AnomalyResponse(Long roomId, String roomCode, YearMonth period, String consumption,
        String baselineAverage, BigDecimal ratio, String confidence, boolean isSuggestion, String reason) {
}