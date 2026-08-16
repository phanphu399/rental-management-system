package com.rental.ai.api;

import com.rental.ai.domain.Intent;

/**
 * AI chat response (approved Phase 9 shape). {@code intent} is null when the
 * request needs clarification; {@code data} carries the typed execution result
 * for the matched intent; {@code aiGenerated} is always true in V1 (deterministic
 * providers). No raw prompt or model text is ever persisted or logged.
 */
public record AiQueryResponse(Intent intent, String answer, Object data, boolean aiGenerated,
        boolean needsClarification) {
}