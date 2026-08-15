package com.rental.security.rate;

import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.audit.AuditLogService;

/**
 * DB-backed login attempt tracking and lockout. An email is locked when it has
 * reached {@code maxFailures} failed attempts within the window. The lock is
 * derived (rolling window), never a status flip, and clears on success.
 */
@Service
public class LoginAttemptService {

    private final LoginAttemptRepository repository;
    private final LockoutProperties properties;
    private final AuditLogService auditLogService;

    public LoginAttemptService(LoginAttemptRepository repository, LockoutProperties properties,
            AuditLogService auditLogService) {
        this.repository = repository;
        this.properties = properties;
        this.auditLogService = auditLogService;
    }

    public boolean isLocked(String email) {
        Instant cutoff = Instant.now().minus(properties.getWindow());
        return repository.countByEmailAndSuccessFalseAndAttemptedAtAfter(email, cutoff) >= properties.getMaxFailures();
    }

    @Transactional
    public void recordFailure(String email) {
        Instant now = Instant.now();
        repository.save(new LoginAttempt(email, false, now));
        long failures = repository.countByEmailAndSuccessFalseAndAttemptedAtAfter(
                email, now.minus(properties.getWindow()));
        if (failures == properties.getMaxFailures()) {
            auditLogService.record(null, "ACCOUNT_LOCKED", "user", null, null, null);
        }
    }

    @Transactional
    public void recordSuccess(String email) {
        repository.save(new LoginAttempt(email, true, Instant.now()));
        repository.deleteFailuresFor(email);
    }
}
