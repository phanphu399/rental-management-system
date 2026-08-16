package com.rental.ai.application;

import org.springframework.http.HttpStatus;
import com.rental.common.error.ApiException;

/**
 * A recognized intent cannot be executed because a required scope is missing or
 * ambiguous (for example a landlord asking for building revenue without naming
 * a building, or a tenant with several rooms not naming one). Mapped to 422
 * AI_NEED_CLARIFICATION so clients can ask a follow-up question.
 */
public class AiNeedClarificationException extends ApiException {

    public AiNeedClarificationException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "AI_NEED_CLARIFICATION", message);
    }
}