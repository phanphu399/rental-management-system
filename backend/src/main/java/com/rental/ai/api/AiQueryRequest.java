package com.rental.ai.api;

import jakarta.validation.constraints.NotBlank;

/**
 * AI chat request body (Phase 9). The message is interpreted by the
 * deterministic interpreter; no credentials, tokens or cookies are ever
 * accepted or logged.
 */
public record AiQueryRequest(@NotBlank(message = "message must not be blank") String message) {
}