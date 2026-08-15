package com.rental.common.error;

import org.springframework.http.HttpStatus;

/** Creating a user with an email that already exists (business conflict). */
public class EmailAlreadyExistsException extends ApiException {

    public EmailAlreadyExistsException() {
        super(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Email is already in use");
    }
}
