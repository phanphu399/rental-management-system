package com.rental.ai.domain;

/**
 * Renders the deterministic execution result of an intent into a human-readable
 * answer. The V1 implementation is template-based; no model output is ever
 * persisted or logged.
 */
public interface NaturalLanguageExplainerPort {

    String explain(Intent intent, Object data);
}