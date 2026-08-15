package com.rental.common.error;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Base class for business exceptions mapped to the global error envelope
 * (spec section 21). Status/code/message are decided here; the
 * {@link GlobalExceptionHandler} converts them without exposing internals.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final List<ErrorResponse.FieldError> errors;

    protected ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }

    protected ApiException(HttpStatus status, String code, String message,
            List<ErrorResponse.FieldError> errors) {
        super(message);
        this.status = status;
        this.code = code;
        this.errors = errors;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public List<ErrorResponse.FieldError> getErrors() {
        return errors;
    }
}
