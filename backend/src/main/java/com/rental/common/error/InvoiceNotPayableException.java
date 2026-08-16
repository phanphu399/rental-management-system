package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceNotPayableException extends ApiException {

    public InvoiceNotPayableException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVOICE_NOT_PAYABLE", detail);
    }
}