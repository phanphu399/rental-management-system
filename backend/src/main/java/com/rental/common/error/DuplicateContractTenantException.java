package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class DuplicateContractTenantException extends ApiException {

    public DuplicateContractTenantException() {
        super(HttpStatus.BAD_REQUEST, "DUPLICATE_CONTRACT_TENANT",
                "The same tenant cannot be added twice to a contract");
    }
}
