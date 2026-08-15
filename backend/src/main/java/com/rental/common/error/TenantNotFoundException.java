package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class TenantNotFoundException extends ApiException {

    public TenantNotFoundException() {
        super(HttpStatus.NOT_FOUND, "TENANT_NOT_FOUND", "Tenant not found");
    }
}
