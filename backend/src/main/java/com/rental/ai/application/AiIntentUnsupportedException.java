package com.rental.ai.application;

import org.springframework.http.HttpStatus;
import com.rental.common.error.ApiException;

/**
 * The question does not map to any whitelisted AI intent (closed set). Mapped
 * to 422 AI_INTENT_UNSUPPORTED so clients can prompt the user to rephrase.
 */
public class AiIntentUnsupportedException extends ApiException {

    public AiIntentUnsupportedException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "AI_INTENT_UNSUPPORTED",
                "The question is not a supported AI intent");
    }
}