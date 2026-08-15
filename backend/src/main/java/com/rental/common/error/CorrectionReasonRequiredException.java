package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class CorrectionReasonRequiredException extends ApiException {

    public CorrectionReasonRequiredException() {
        super(HttpStatus.BAD_REQUEST, "CORRECTION_REASON_REQUIRED", "A correction reason is required");
    }
}
