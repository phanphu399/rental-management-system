package com.rental.common.error;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Password does not satisfy the password policy (mapped to 422). */
public class InvalidPasswordException extends ApiException {

    public InvalidPasswordException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PASSWORD", message,
                List.of(new ErrorResponse.FieldError("password", message)));
    }
}
