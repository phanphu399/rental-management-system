package com.rental.common.error;

import org.springframework.http.HttpStatus;

/**
 * A report query range is invalid: {@code from} after {@code to}, or the range
 * spans more than the bounded reporting window (approved Phase 8 decisions).
 */
public class ReportRangeInvalidException extends ApiException {

    public ReportRangeInvalidException() {
        super(HttpStatus.BAD_REQUEST, "REPORT_RANGE_INVALID",
                "Report range is invalid or exceeds the maximum window");
    }
}