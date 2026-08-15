package com.rental.security.refresh;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.audit.AuditLogService;

/**
 * Revokes an entire refresh-token family when reuse of a revoked token is
 * detected (decision D8). Runs in its own transaction so the revocation
 * commits even though the request fails with 401.
 */
@Component
public class RefreshTokenRevoker {

    private final RefreshTokenRepository repository;
    private final AuditLogService auditLogService;

    public RefreshTokenRevoker(RefreshTokenRepository repository, AuditLogService auditLogService) {
        this.repository = repository;
        this.auditLogService = auditLogService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeFamilyWithAudit(Long userId) {
        List<RefreshToken> tokens = repository.findByUserId(userId);
        Instant now = Instant.now();
        for (RefreshToken token : tokens) {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(now);
            }
        }
        repository.saveAll(tokens);
        auditLogService.record(null, "REFRESH_TOKEN_FAMILY_REVOKED", "refresh_token", userId, null, null);
    }
}
