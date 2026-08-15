package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ContractAlreadyExpiredException extends ApiException {

    public ContractAlreadyExpiredException() {
        super(HttpStatus.CONFLICT, "CONTRACT_ALREADY_EXPIRED", "Contract period has already ended");
    }
}
