package com.rental.reporting.api;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Occupancy read-model row (approved Phase 8 / ADR-0011). Monthly snapshot: a
 * room is occupied for month M when a contract overlaps the month
 * (startDate <= monthEnd AND effectiveEndDate >= monthStart), counted at most
 * once per month. {@code totalRooms} is the current set of non-RETIRED,
 * non-deleted rooms; historical room-status changes are not stored (documented
 * ADR-0011 limitation). {@code occupancyRate} is the ratio occupied/total.
 */
public record OccupancyReportResponse(YearMonth billingPeriod, long occupiedRooms, long totalRooms,
        BigDecimal occupancyRate) {
}