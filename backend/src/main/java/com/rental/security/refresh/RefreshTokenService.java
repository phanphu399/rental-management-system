package com.rental.security.refresh;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.error.InvalidRefreshTokenException;
import com.rental.security.jwt.JwtProperties;

/**
 * Opaque, rotating, revocable refresh tokens (decision D8). Raw tokens are
 * cryptographically random, returned once, and only SHA-256 hashes are stored.
 */
@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final JwtProperties jwtProperties;
    private final RefreshTokenRevoker revoker;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties jwtProperties,
            RefreshTokenRevoker revoker) {
        this.repository = repository;
        this.jwtProperties = jwtProperties;
        this.revoker = revoker;
    }

    @Transactional
    public String createForUser(Long userId) {
        String raw = newToken();
        repository.save(new RefreshToken(userId, RefreshTokenHasher.hash(raw),
                Instant.now().plus(jwtProperties.getRefreshTtl())));
        return raw;
    }

    /**
     * Rotates the presented refresh token: revokes it and issues a replacement.
     * Reuse of a revoked token revokes the whole family and is reported as a
     * generic 401. Expired tokens are rejected.
     */
    @Transactional
    public Rotation rotate(String rawToken) {
        RefreshToken current = repository.findByTokenHash(RefreshTokenHasher.hash(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);
        if (current.getRevokedAt() != null) {
            revoker.revokeFamilyWithAudit(current.getUserId());
            throw new InvalidRefreshTokenException();
        }
        if (current.getExpiresAt().isBefore(Instant.now())) {
            current.setRevokedAt(Instant.now());
            throw new InvalidRefreshTokenException();
        }
        current.setRevokedAt(Instant.now());
        repository.save(current);
        String nextRaw = createForUser(current.getUserId());
        return new Rotation(current.getUserId(), nextRaw);
    }

    /**
     * Idempotent revocation (logout). Returns the owning user id when a name
     * token was found and revoked, empty otherwise, so the caller can clear
     * the correct per-user cookie instead of trusting a client header.
     */
    @Transactional
    public Optional<Long> revoke(String rawToken) {
        Optional<RefreshToken> token = repository.findByTokenHash(RefreshTokenHasher.hash(rawToken));
        if (token.isEmpty() || token.get().getRevokedAt() != null) {
            return Optional.empty();
        }
        token.get().setRevokedAt(Instant.now());
        repository.save(token.get());
        return Optional.of(token.get().getUserId());
    }

    /** Revokes all tokens for a user (e.g., password change). */
    @Transactional
    public void revokeAllForUser(Long userId) {
        List<RefreshToken> tokens = repository.findByUserId(userId);
        Instant now = Instant.now();
        for (RefreshToken token : tokens) {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(now);
            }
        }
        repository.saveAll(tokens);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record Rotation(Long userId, String refreshToken) {
    }
}
