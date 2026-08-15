package com.rental.contract.application;

import java.time.LocalDate;
import com.rental.contract.domain.ContractStatus;

/**
 * Filters for GET /contracts (approved Phase 3 decisions). Landlords may use
 * room/building/tenant/status/date-range filters; tenants are always scoped to
 * their own contracts and only status/date-range apply. Status is translated
 * to date predicates by the repository (derived-status model).
 */
public record ContractListQuery(Long roomId, Long buildingId, Long tenantId, ContractStatus status,
        LocalDate from, LocalDate to) {
}
