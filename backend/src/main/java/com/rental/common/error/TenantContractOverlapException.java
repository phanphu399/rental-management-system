package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class TenantContractOverlapException extends ApiException {

    public TenantContractOverlapException() {
        super(HttpStatus.CONFLICT, "TENANT_CONTRACT_OVERLAP",
                "One of the tenants already has another contract for an overlapping period");
    }
}
