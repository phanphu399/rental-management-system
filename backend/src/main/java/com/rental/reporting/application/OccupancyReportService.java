package com.rental.reporting.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.reporting.api.OccupancyReportResponse;
import com.rental.reporting.infrastructure.ReportQueries;
import com.rental.security.usercontext.CurrentUser;

/**
 * Occupancy report (approved Phase 8 / ADR-0011). Monthly snapshot: a room is
 * occupied for month M iff startDate <= monthEnd AND effectiveEndDate >=
 * monthStart (effectiveEndDate = COALESCE(terminatedDate, endDate), the same
 * predicate as ContractRepository.findBillableForPeriod). Each room is counted
 * at most once per month; the denominator is the current set of non-RETIRED,
 * non-deleted rooms (historical room-status changes are not stored). The
 * denominator is queried once and every month in the bounded range is returned
 * (zero-filled). Read-only.
 */
@Service
public class OccupancyReportService {

    private static final int RATE_SCALE = 4;

    private final ReportingAccess reportingAccess;
    private final ReportQueries reportQueries;

    public OccupancyReportService(ReportingAccess reportingAccess, ReportQueries reportQueries) {
        this.reportingAccess = reportingAccess;
        this.reportQueries = reportQueries;
    }

    @Transactional(readOnly = true)
    public Page<OccupancyReportResponse> occupancy(CurrentUser caller, Long buildingId, YearMonth from, YearMonth to,
            Pageable pageable) {
        if (buildingId != null) {
            reportingAccess.requireBuildingManagedByLandlord(caller, buildingId);
        }
        YearMonth effectiveFrom = from != null ? from : ReportSupport.defaultFrom();
        YearMonth effectiveTo = to != null ? to : ReportSupport.defaultTo();
        ReportSupport.requireBoundedRange(effectiveFrom, effectiveTo);

        long totalRooms = reportQueries.totalActiveRooms(caller.id(), buildingId);
        List<OccupancyReportResponse> rows = new ArrayList<>();
        for (YearMonth month = effectiveFrom; !month.isAfter(effectiveTo); month = month.plusMonths(1)) {
            LocalDate monthStart = month.atDay(1);
            LocalDate monthEnd = month.atEndOfMonth();
            long occupied = reportQueries.occupiedRooms(caller.id(), buildingId, monthStart, monthEnd);
            rows.add(new OccupancyReportResponse(month, occupied, totalRooms, rate(occupied, totalRooms)));
        }
        return ReportSupport.paginate(rows, pageable);
    }

    private BigDecimal rate(long occupied, long total) {
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(occupied).divide(BigDecimal.valueOf(total), RATE_SCALE, RoundingMode.HALF_UP);
    }
}