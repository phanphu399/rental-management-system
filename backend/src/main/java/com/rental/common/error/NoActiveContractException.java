package com.rental.common.error;

import org.springframework.http.HttpStatus;

/**
 * A maintenance submission requires a contract that is still in force
 * (non-terminated and covering the current date). Landlords may keep
 * maintaining their own vacant rooms, but tenant-facing maintenance only exists
 * while a lease is live.
 */
public class NoActiveContractException extends ApiException {

    public NoActiveContractException() {
        super(HttpStatus.CONFLICT, "NO_ACTIVE_CONTRACT",
                "No active contract covers this room on today's date; the contract may have ended");
    }
}