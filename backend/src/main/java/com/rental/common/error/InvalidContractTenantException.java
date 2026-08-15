package com.rental.common.error;

import org.springframework.http.HttpStatus;

/** Raised when a contract must have at least one tenant and exactly one lead. */
public class InvalidContractTenantException extends ApiException {

    public InvalidContractTenantException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_CONTRACT_TENANT",
                "A contract requires at least one tenant and exactly one lead tenant");
    }
}
