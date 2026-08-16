package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceNotEditableException extends ApiException {

    public InvoiceNotEditableException() {
        super(HttpStatus.CONFLICT, "INVOICE_NOT_EDITABLE", "Invoice is not editable in its current state");
    }
}
