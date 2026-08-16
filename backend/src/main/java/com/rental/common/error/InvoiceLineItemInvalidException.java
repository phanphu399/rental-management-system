package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceLineItemInvalidException extends ApiException {

    public InvoiceLineItemInvalidException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVOICE_LINE_ITEM_INVALID", message);
    }
}
