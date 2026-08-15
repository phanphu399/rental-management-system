package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvalidContractStatusException extends ApiException {

    public InvalidContractStatusException() {
        super(HttpStatus.CONFLICT, "INVALID_CONTRACT_STATUS",
                "Operation is not allowed for the current contract status");
    }
}
