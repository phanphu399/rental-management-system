package com.rental.contract.domain;

/**
 * Contract status (approved Phase 3 decisions). Only three values; DRAFT is
 * intentionally absent in V1. ACTIVE/EXPIRED are derived from dates on read;
 * TERMINATED is persisted via an explicit termination action.
 */
public enum ContractStatus {
    ACTIVE,
    EXPIRED,
    TERMINATED
}
