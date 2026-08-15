package com.rental.user.domain;

/** Permanent account lifecycle. Temporary lockout is derived from login_attempt rows. */
public enum UserStatus {
    ACTIVE,
    DISABLED
}
