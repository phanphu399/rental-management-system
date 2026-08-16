package com.rental.ai.api;

import java.time.YearMonth;

/**
 * Consumption read-model row for a room (Phase 9). Aggregates FINAL meter
 * readings through the existing metering read path; consumption is the sum of
 * per-meter consumption values (strings, never floating point).
 */
public record ConsumptionAnalysisResponse(Long roomId, String roomCode, YearMonth from, YearMonth to,
        String totalConsumption, int readingCount) {
}