package com.rental.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rental.user.domain.Role;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789abcdef";

    private JwtService service() {
        return new JwtService(properties(SECRET, Duration.ofMinutes(15)));
    }

    private JwtProperties properties(String secret, Duration accessTtl) {
        JwtProperties p = new JwtProperties();
        p.setSecret(secret);
        p.setAccessTtl(accessTtl);
        p.setRefreshTtl(Duration.ofDays(30));
        p.setIssuer("rental-management");
        p.setAudience("rental-management-frontend");
        return p;
    }

    @Test
    void roundTripsUserIdAndRole() {
        JwtService service = service();
        String token = service.issueAccessToken(42L, Role.LANDLORD);
        JwtService.ParsedAccessToken parsed = service.parseAccessToken(token);
        assertThat(parsed).isNotNull();
        assertThat(parsed.userId()).isEqualTo(42L);
        assertThat(parsed.role()).isEqualTo("LANDLORD");
    }

    @Test
    void tokenHeaderIsPinnedToHs256() throws Exception {
        JwtService service = service();
        String token = service.issueAccessToken(42L, Role.LANDLORD);
        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]));
        Map<String, Object> claims = new ObjectMapper().readValue(header, new TypeReference<>() {
        });
        assertThat(claims).containsEntry("alg", "HS256");
        assertThat(claims).containsEntry("typ", "JWT");
    }

    @Test
    void rejectsExpiredToken() {
        JwtService issuer = new JwtService(properties(SECRET, Duration.ofSeconds(-1)));
        String token = issuer.issueAccessToken(42L, Role.LANDLORD);
        assertThat(service().parseAccessToken(token)).isNull();
    }

    @Test
    void rejectsTamperedToken() {
        String token = service().issueAccessToken(42L, Role.LANDLORD);
        String tampered = token.substring(0, token.length() - 4) + "tamp";
        assertThat(service().parseAccessToken(tampered)).isNull();
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        JwtService other = new JwtService(
                properties("another-secret-0123456789abcdef0123456789abcdef", Duration.ofMinutes(15)));
        String token = other.issueAccessToken(42L, Role.LANDLORD);
        assertThat(service().parseAccessToken(token)).isNull();
    }

    @Test
    void rejectsGarbage() {
        assertThat(service().parseAccessToken("not-a-jwt")).isNull();
    }

    @Test
    void rejectsTokenWithWrongAudience() {
        JwtService other = new JwtService(properties(SECRET, Duration.ofMinutes(15)));
        String token = other.issueAccessToken(42L, Role.LANDLORD);
        JwtProperties shifted = properties(SECRET, Duration.ofMinutes(15));
        shifted.setAudience("some-other-frontend");
        JwtService verifier = new JwtService(shifted);
        assertThat(verifier.parseAccessToken(token)).isNull();
    }

    @Test
    void claimsCarryNoPiiOrTenantData() throws Exception {
        JwtService service = service();
        String token = service.issueAccessToken(42L, Role.LANDLORD);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        Map<String, Object> claims = new ObjectMapper().readValue(payload, new TypeReference<>() {
        });
        List<String> names = List.of("email", "name", "fullName", "tenantId", "idNumber", "password");
        assertThat(claims).doesNotContainKeys(names.toArray(String[]::new));
    }
}
