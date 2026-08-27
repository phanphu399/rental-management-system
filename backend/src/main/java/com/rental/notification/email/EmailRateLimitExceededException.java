package com.rental.notification.email;

import org.springframework.http.HttpStatus;
import com.rental.common.error.ApiException;

/** The caller exceeded the per-window email send limit. */
public class EmailRateLimitExceededException extends ApiException {

    public EmailRateLimitExceededException() {
        super(HttpStatus.TOO_MANY_REQUESTS, "EMAIL_RATE_LIMIT_EXCEEDED",
                "Too many emails sent, please try again later");
    }
}