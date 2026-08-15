package com.rental.common.error;

import org.springframework.http.HttpStatus;

/** A User account cannot be linked because it already belongs to a tenant. */
public class UserAlreadyLinkedException extends ApiException {

    public UserAlreadyLinkedException() {
        super(HttpStatus.CONFLICT, "USER_ALREADY_LINKED", "User is already linked to a tenant");
    }
}
