package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceLineItemNotFoundException extends ApiException {

    public InvoiceLineItemNotFoundException() {
        super(HttpStatus.NOT_FOUND, "INVOICE_LINE_ITEM_NOT_FOUND", "Invoice line item not found");
    }
}
