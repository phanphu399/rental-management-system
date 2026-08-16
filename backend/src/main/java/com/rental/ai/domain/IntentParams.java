package com.rental.ai.domain;

import java.time.YearMonth;
import com.rental.metering.domain.MeterType;

/**
 * Optional, validated parameters extracted from a natural-language question.
 * Any may be null; the AI query service resolves role-aware defaults or asks
 * for clarification before executing.
 */
public record IntentParams(Long buildingId, Long roomId, YearMonth from, YearMonth to, YearMonth period,
        MeterType meterType) {

    public static IntentParams empty() {
        return new IntentParams(null, null, null, null, null, null);
    }
}
