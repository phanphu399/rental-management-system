package com.rental.common.error;

import java.util.List;

/**
 * Global error envelope (spec section 21).
 * <pre>{@code
 * { "requestId": "...", "code": "...", "message": "...", "errors": [ { "field": "...", "message": "..." } ] }
 * }</pre>
 * Internal details (stack traces, class names, SQL) are never included.
 */
public record ErrorResponse(String requestId, String code, String message, List<FieldError> errors) {

    public static ErrorResponse of(String requestId, String code, String message) {
        return new ErrorResponse(requestId, code, message, List.of());
    }

    public static ErrorResponse validation(String requestId, String message, List<FieldError> errors) {
        return new ErrorResponse(requestId, "VALIDATION_FAILED", message, errors);
    }

    public record FieldError(String field, String message) {
    }
}
