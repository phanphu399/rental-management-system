package com.rental.contract.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Contract <-> tenant join (approved Phase 3 decisions). Exactly one lead per
 * contract (DB partial unique index), no duplicate tenant per contract
 * (uq_contract_tenant_pair). The occupied_range column mirrors the parent
 * contract's effective range and is maintained by ContractService inside the
 * same transaction (never via this entity); it is not mapped here.
 */
@Entity
@Table(name = "contract_tenant")
public class ContractTenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false)
    private Long contractId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "is_lead", nullable = false)
    private boolean lead;

    protected ContractTenant() {
    }

    public ContractTenant(Long contractId, Long tenantId, boolean lead) {
        this.contractId = contractId;
        this.tenantId = tenantId;
        this.lead = lead;
    }

    public Long getId() {
        return id;
    }

    public Long getContractId() {
        return contractId;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public boolean isLead() {
        return lead;
    }
}
