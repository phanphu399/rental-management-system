package com.rental.billing.application;

import java.math.BigDecimal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.billing.api.CreateUtilityRateRequest;
import com.rental.billing.api.UtilityRateResponse;
import com.rental.billing.domain.UtilityRate;
import com.rental.billing.infrastructure.UtilityRateRepository;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.UtilityRateConflictException;
import com.rental.common.error.UtilityRateNotFoundException;
import com.rental.metering.domain.MeterType;
import com.rental.security.usercontext.CurrentUser;

/**
 * Utility rate use cases (decision 3). Rates are per-building and append-only:
 * the rate applicable to a billing period is the latest effectiveFrom &lt;=
 * period; a later rate change starts a new version and never mutates existing
 * invoices (which snapshot unitPrice + sourceUtilityRateId).
 */
@Service
public class UtilityRateService {

    private final UtilityRateRepository rateRepository;
    private final BillingAccess billingAccess;
    private final AuditLogService auditLogService;

    public UtilityRateService(UtilityRateRepository rateRepository, BillingAccess billingAccess,
            AuditLogService auditLogService) {
        this.rateRepository = rateRepository;
        this.billingAccess = billingAccess;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public UtilityRateResponse create(CurrentUser caller, CreateUtilityRateRequest request) {
        billingAccess.requireBuildingManagedByLandlord(caller, request.buildingId());
        if (rateRepository.existsByBuildingIdAndMeterTypeAndEffectiveFrom(request.buildingId(),
                request.meterType(), request.effectiveFrom())) {
            throw new UtilityRateConflictException("A rate already exists for this building, type and effective month");
        }
        UtilityRate rate = rateRepository.save(new UtilityRate(request.buildingId(), request.meterType(),
                money(request.rate()), request.effectiveFrom(), caller.id()));
        UtilityRateResponse response = toResponse(rate);
        auditLogService.record(caller.id(), "UTILITY_RATE_CREATE", "utility_rate", rate.getId(), null, response);
        return response;
    }

    @Transactional(readOnly = true)
    public Page<UtilityRateResponse> list(CurrentUser caller, Long buildingId, MeterType meterType,
            Pageable pageable) {
        if (buildingId != null) {
            billingAccess.requireBuildingManagedByLandlord(caller, buildingId);
        }
        return rateRepository.listByOwner(caller.id(), buildingId, meterType, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public UtilityRateResponse get(CurrentUser caller, long id) {
        UtilityRate rate = rateRepository.findById(id).orElseThrow(UtilityRateNotFoundException::new);
        billingAccess.requireBuildingManagedByLandlord(caller, rate.getBuildingId());
        return toResponse(rate);
    }

    private BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private UtilityRateResponse toResponse(UtilityRate rate) {
        return new UtilityRateResponse(rate.getId(), rate.getBuildingId(), rate.getMeterType(),
                rate.getRate().stripTrailingZeros().toPlainString(), rate.getEffectiveFrom(), rate.getCreatedBy(),
                rate.getCreatedAt());
    }
}
