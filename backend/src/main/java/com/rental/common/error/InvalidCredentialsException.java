package com.rental.common.error;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Uniform authentication failure. Unknown email, wrong password and locked
 * account all surface as this exception so the externally visible 401 body is
 * identical (no account-enumeration oracle).
 */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
    }

    public InvalidCredentialsException(List<ErrorResponse.FieldError> errors) {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password", errors);
    }
}
