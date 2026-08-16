package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceCancelNotAllowedException extends ApiException {

    public InvoiceCancelNotAllowedException() {
        super(HttpStatus.CONFLICT, "INVOICE_CANCEL_NOT_ALLOWED", "Invoice cannot be cancelled in its current state");
    }
}
