package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceRegenerateInvalidException extends ApiException {

    public InvoiceRegenerateInvalidException() {
        super(HttpStatus.CONFLICT, "INVOICE_REGENERATE_INVALID",
                "Invoice cannot be regenerated: billing data is now incomplete");
    }
}
