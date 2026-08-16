package com.rental.reporting.api;

import java.time.YearMonth;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.rental.reporting.application.DebtReportService;
import com.rental.reporting.application.OccupancyReportService;
import com.rental.reporting.application.RevenueReportService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Reporting API (spec section 18, approved Phase 8 / ADR-0011). Exactly the
 * three read-only report endpoints, LANDLORD-only. Every metric is derived at
 * read time from the authoritative stored data; ownership is scoped at the SQL
 * level and a client-supplied buildingId is never trusted alone.
 */
@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasRole('LANDLORD')")
public class ReportController {

    private final RevenueReportService revenueReportService;
    private final OccupancyReportService occupancyReportService;
    private final DebtReportService debtReportService;

    public ReportController(RevenueReportService revenueReportService, OccupancyReportService occupancyReportService,
            DebtReportService debtReportService) {
        this.revenueReportService = revenueReportService;
        this.occupancyReportService = occupancyReportService;
        this.debtReportService = debtReportService;
    }

    @GetMapping("/revenue")
    public Page<RevenueReportResponse> revenue(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth to,
            @PageableDefault(size = 20) Pageable pageable) {
        return revenueReportService.revenue(caller, buildingId, from, to, pageable);
    }

    @GetMapping("/occupancy")
    public Page<OccupancyReportResponse> occupancy(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth to,
            @PageableDefault(size = 20) Pageable pageable) {
        return occupancyReportService.occupancy(caller, buildingId, from, to, pageable);
    }

    @GetMapping("/debt")
    public List<DebtReportResponse> debt(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false, defaultValue = "false") boolean overdueOnly,
            @PageableDefault(size = 20) Pageable pageable) {
        return debtReportService.debt(caller, buildingId, overdueOnly, pageable);
    }
}