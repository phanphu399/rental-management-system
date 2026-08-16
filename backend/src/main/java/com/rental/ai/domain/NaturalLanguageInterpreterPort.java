package com.rental.ai.domain;

/**
 * Translates a free-text question into a closed-set {@link Interpretation}.
 * The deterministic V1 provider never calls an external model and never
 * receives prompt text back; the port exists so an LLM adapter could be wired
 * behind {@code app.ai.provider=llm} in a later phase.
 */
public interface NaturalLanguageInterpreterPort {

    Interpretation interpret(String message);
}