package com.rental.tenant.api;

import java.time.Instant;
import java.time.LocalDate;

/** Tenant read model. Never exposes internal entity details. */
public record TenantResponse(Long id, String fullName, LocalDate dob, String phone, String email,
        String idNumber, LocalDate idIssuedDate, String idIssuedPlace,
        Long userId, Long createdBy, Instant createdAt, Instant updatedAt) {
}
