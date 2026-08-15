package com.rental.common.error;

import org.springframework.http.HttpStatus;

/**
 * Reserved for contract operations that require a tenant to already be a party
 * to the contract (approved Phase 3 decision #8). Used when the landlord is
 * authorized to manage both entities but the operation requires membership.
 */
public class TenantNotInContractException extends ApiException {

    public TenantNotInContractException() {
        super(HttpStatus.CONFLICT, "TENANT_NOT_IN_CONTRACT", "Tenant is not part of this contract");
    }
}
