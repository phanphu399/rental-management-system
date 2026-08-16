package com.rental.reporting.application;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import com.rental.common.error.ReportRangeInvalidException;

/**
 * Shared report conventions (approved Phase 8 / ADR-0011): bounded windows,
 * page size capped at 100, deterministic defaults and string money. Money is
 * serialized as plain strings (strip trailing zeros), never floating point.
 */
final class ReportSupport {

    /** Hard cap for page size (spec performance guidance: <= 100). */
    static final int MAX_PAGE_SIZE = 100;

    /** Bounded reporting window: at most 120 calendar months (10 years). */
    static final int MAX_RANGE_MONTHS = 120;

    private ReportSupport() {
    }

    static YearMonth defaultFrom() {
        return YearMonth.now(ZoneOffset.UTC).minusMonths(11);
    }

    static YearMonth defaultTo() {
        return YearMonth.now(ZoneOffset.UTC);
    }

    static void requireBoundedRange(YearMonth from, YearMonth to) {
        if (from.isAfter(to)) {
            throw new ReportRangeInvalidException();
        }
        if (from.until(to, ChronoUnit.MONTHS) + 1 > MAX_RANGE_MONTHS) {
            throw new ReportRangeInvalidException();
        }
    }

    static String money(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    /** In-memory pagination over a bounded, pre-ordered row list. */
    static <T> Page<T> paginate(List<T> rows, Pageable pageable) {
        int pageSize = Math.min(pageable.getPageSize(), MAX_PAGE_SIZE);
        int total = rows.size();
        int offset = (int) Math.min(pageable.getOffset(), total);
        int end = Math.min(offset + pageSize, total);
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), pageSize, pageable.getSort());
        return new PageImpl<>(rows.subList(offset, end), bounded, total);
    }
}