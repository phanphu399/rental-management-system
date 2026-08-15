package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ContractDateInvalidException extends ApiException {

    public ContractDateInvalidException() {
        super(HttpStatus.BAD_REQUEST, "CONTRACT_DATE_INVALID", "Contract dates are invalid");
    }
}
