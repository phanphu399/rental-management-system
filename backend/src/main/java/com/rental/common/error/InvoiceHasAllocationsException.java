package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceHasAllocationsException extends ApiException {

    public InvoiceHasAllocationsException() {
        super(HttpStatus.CONFLICT, "INVOICE_HAS_ALLOCATIONS",
                "Invoice has live payment allocations and cannot be cancelled");
    }
}