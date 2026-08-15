package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ContractOverlapException extends ApiException {

    public ContractOverlapException() {
        super(HttpStatus.CONFLICT, "CONTRACT_OVERLAP", "The room already has a contract for the requested period");
    }
}
