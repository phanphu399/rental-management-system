package com.rental.contract.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import com.rental.contract.domain.ContractStatus;

/**
 * Contract read model. Money is serialized as a string (spec section 10);
 * status is the effective status derived from dates and termination data.
 */
public record ContractResponse(Long id, Long roomId, LocalDate startDate, LocalDate endDate,
        String rentAmount, String agreedDeposit, int paymentDay, ContractStatus status,
        LocalDate terminatedDate, String terminationReason, List<ContractTenantResponse> tenants,
        Instant createdAt, Instant updatedAt) {

    public record ContractTenantResponse(Long tenantId, boolean lead) {
    }
}
