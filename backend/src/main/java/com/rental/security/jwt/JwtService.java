package com.rental.security.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import com.rental.user.domain.Role;

/**
 * Issues and validates HS256 access tokens (decision D6). Claims are limited
 * to sub (userId), role, jti, iat, exp, iss, aud. No email, PII, tenant data or
 * secrets are placed in the token. The algorithm is pinned to HS256 regardless
 * of key size.
 */
@Service
public class JwtService {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String issueAccessToken(Long userId, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().type("JWT").and()
                .subject(userId.toString())
                .claim("role", role.name())
                .id(UUID.randomUUID().toString())
                .issuer(properties.getIssuer())
                .audience().add(properties.getAudience()).and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.getAccessTtl())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * @return the parsed identity for a structurally valid, correctly signed,
     *         unexpired token, or {@code null} for any invalid token.
     */
    public ParsedAccessToken parseAccessToken(String token) {
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.getIssuer())
                    .requireAudience(properties.getAudience())
                    .build()
                    .parseSignedClaims(token);
            Claims claims = jws.getPayload();
            Long userId = Long.valueOf(claims.getSubject());
            String role = claims.get("role", String.class);
            return new ParsedAccessToken(userId, role);
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }

    public record ParsedAccessToken(Long userId, String role) {
    }
}
