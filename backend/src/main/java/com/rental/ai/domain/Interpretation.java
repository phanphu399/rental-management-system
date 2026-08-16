package com.rental.ai.domain;

/**
 * Result of a natural-language question interpretation. Always fail-closed:
 * {@link Unsupported} (not a whitelisted intent), {@link NeedsClarification}
 * (missing/ambiguous parameters), or {@link Recognized} (a validated intent
 * plus extracted parameters).
 */
public sealed interface Interpretation permits Interpretation.Recognized,
        Interpretation.NeedsClarification, Interpretation.Unsupported {

    record Recognized(Intent intent, IntentParams params) implements Interpretation {
    }

    record NeedsClarification(String message) implements Interpretation {
    }

    record Unsupported() implements Interpretation {
    }
}
