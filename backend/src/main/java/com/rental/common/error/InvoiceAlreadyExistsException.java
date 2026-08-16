package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceAlreadyExistsException extends ApiException {

    public InvoiceAlreadyExistsException() {
        super(HttpStatus.CONFLICT, "INVOICE_ALREADY_EXISTS", "An invoice already exists for this contract and period");
    }
}
