package com.rental.reporting.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.reporting.api.DebtReportResponse;
import com.rental.reporting.infrastructure.ReportQueries;
import com.rental.security.usercontext.CurrentUser;

/**
 * Debt report (approved Phase 8 / ADR-0011). Reuses the authoritative DebtService
 * derivation: outstanding = total - paidAmount for status
 * ISSUED/PARTIALLY_PAID/PAID (CANCELLED excluded, PAID contributes zero);
 * overdue = dueDate < current UTC date AND outstanding > 0. One row per
 * building (or the single validated building when buildingId is given).
 * Read-only, aggregated at the SQL level.
 */
@Service
public class DebtReportService {

    private final ReportingAccess reportingAccess;
    private final ReportQueries reportQueries;

    public DebtReportService(ReportingAccess reportingAccess, ReportQueries reportQueries) {
        this.reportingAccess = reportingAccess;
        this.reportQueries = reportQueries;
    }

    @Transactional(readOnly = true)
    public List<DebtReportResponse> debt(CurrentUser caller, Long buildingId, boolean overdueOnly,
            Pageable pageable) {
        List<Long> buildingIds = reportingAccess.ownedBuildingIds(caller, buildingId, pageable);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<DebtReportResponse> rows = new ArrayList<>();
        for (Long id : buildingIds) {
            Object[] summary = reportQueries.debtSummary(caller.id(), id, overdueOnly, today);
            long invoiceCount = ((Number) summary[0]).longValue();
            BigDecimal outstanding = summary[1] == null ? BigDecimal.ZERO : (BigDecimal) summary[1];
            long overdueInvoiceCount = ((Number) summary[2]).longValue();
            BigDecimal overdueAmount = summary[3] == null ? BigDecimal.ZERO : (BigDecimal) summary[3];
            rows.add(new DebtReportResponse(id, ReportSupport.money(outstanding),
                    ReportSupport.money(overdueAmount), invoiceCount, overdueInvoiceCount));
        }
        return rows;
    }
}