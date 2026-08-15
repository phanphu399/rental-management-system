package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ContractAlreadyTerminatedException extends ApiException {

    public ContractAlreadyTerminatedException() {
        super(HttpStatus.CONFLICT, "CONTRACT_ALREADY_TERMINATED", "Contract is already terminated");
    }
}
