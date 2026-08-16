package com.rental.reporting.application;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.reporting.api.RevenueReportResponse;
import com.rental.reporting.infrastructure.ReportQueries;
import com.rental.security.usercontext.CurrentUser;

/**
 * Revenue report (approved Phase 8 / ADR-0011). Accrual-based and bucketed by
 * invoice.billingPeriod for status ISSUED/PARTIALLY_PAID/PAID; DRAFT and
 * CANCELLED are excluded; payment_date is never a revenue bucket. totalCollected
 * is a separate KPI from RECORDED payment allocations. Every month in the
 * bounded range is returned (zero-filled), read-only.
 */
@Service
public class RevenueReportService {

    private final ReportingAccess reportingAccess;
    private final ReportQueries reportQueries;

    public RevenueReportService(ReportingAccess reportingAccess, ReportQueries reportQueries) {
        this.reportingAccess = reportingAccess;
        this.reportQueries = reportQueries;
    }

    @Transactional(readOnly = true)
    public Page<RevenueReportResponse> revenue(CurrentUser caller, Long buildingId, YearMonth from, YearMonth to,
            Pageable pageable) {
        if (buildingId != null) {
            reportingAccess.requireBuildingManagedByLandlord(caller, buildingId);
        }
        YearMonth effectiveFrom = from != null ? from : ReportSupport.defaultFrom();
        YearMonth effectiveTo = to != null ? to : ReportSupport.defaultTo();
        ReportSupport.requireBoundedRange(effectiveFrom, effectiveTo);

        Map<YearMonth, BigDecimal> invoiced = toMap(reportQueries.revenueByPeriod(caller.id(), buildingId,
                effectiveFrom, effectiveTo));
        Map<YearMonth, BigDecimal> collected = toMap(reportQueries.collectedByPeriod(caller.id(), buildingId,
                effectiveFrom, effectiveTo));

        List<RevenueReportResponse> rows = new ArrayList<>();
        for (YearMonth month = effectiveFrom; !month.isAfter(effectiveTo); month = month.plusMonths(1)) {
            rows.add(new RevenueReportResponse(month,
                    ReportSupport.money(invoiced.getOrDefault(month, BigDecimal.ZERO)),
                    ReportSupport.money(collected.getOrDefault(month, BigDecimal.ZERO))));
        }
        return ReportSupport.paginate(rows, pageable);
    }

    private Map<YearMonth, BigDecimal> toMap(List<Object[]> rows) {
        Map<YearMonth, BigDecimal> map = new HashMap<>();
        for (Object[] row : rows) {
            YearMonth period = (YearMonth) row[0];
            BigDecimal value = (BigDecimal) row[1];
            map.put(period, value == null ? BigDecimal.ZERO : value);
        }
        return map;
    }
}