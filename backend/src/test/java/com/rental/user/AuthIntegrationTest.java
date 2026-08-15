package com.rental.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.Instant;
import java.util.List;
import jakarta.servlet.http.Cookie;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.security.refresh.RefreshTokenHasher;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

@AutoConfigureMockMvc
@Transactional
class AuthIntegrationTest extends AbstractIntegrationTest {

    private static final String REFRESH_COOKIE = "refresh_token";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AuthService authService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    ObjectMapper objectMapper;

    private User createLandlord() {
        return authService.createUser("landlord@example.com", "Password1", Role.LANDLORD, null);
    }

    private MvcResult login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andReturn();
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String refreshCookieValue(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie(REFRESH_COOKIE);
        assertThat(cookie).as("refresh cookie present").isNotNull();
        return cookie.getValue();
    }

    private String csrfToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        return body(result).get("token").asText();
    }

    private ResultActions refreshWith(String rawToken, String csrfToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(new Cookie(REFRESH_COOKIE, rawToken), new Cookie(CSRF_COOKIE, csrfToken))
                .header("X-XSRF-TOKEN", csrfToken));
    }

    private ResultActions logoutWith(String rawToken, String csrfToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(new Cookie(REFRESH_COOKIE, rawToken), new Cookie(CSRF_COOKIE, csrfToken))
                .header("X-XSRF-TOKEN", csrfToken));
    }

    private String refreshCookieHeader(MvcResult result) {
        List<String> setCookies = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        return setCookies.stream()
                .filter(header -> header.startsWith(REFRESH_COOKIE + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing Set-Cookie for " + REFRESH_COOKIE));
    }

    @Test
    void loginSetsHttpOnlyRefreshCookieAndOmitsItFromBody() throws Exception {
        createLandlord();
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"landlord@example.com\",\"password\":\"Password1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.user.email").value("landlord@example.com"))
                .andExpect(jsonPath("$.user.role").value("LANDLORD"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        String setCookie = refreshCookieHeader(result);
        assertThat(setCookie)
                .startsWith(REFRESH_COOKIE + "=")
                .contains("HttpOnly")
                .contains("SameSite=Strict")
                .contains("Path=/api/v1/auth")
                .contains("Max-Age=2592000");
        assertThat(setCookie).doesNotContain("Secure");

        String accessToken = body(result).get("accessToken").asText();
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("landlord@example.com"))
                .andExpect(jsonPath("$.role").value("LANDLORD"));
    }

    @Test
    void loginFailuresAreUniformAndRevealNothing() throws Exception {
        createLandlord();
        MvcResult unknownResult = login("nobody@example.com", "Whatever1");
        MvcResult wrongResult = login("landlord@example.com", "WrongPass1");

        assertThat(unknownResult.getResponse().getStatus()).isEqualTo(401);
        assertThat(wrongResult.getResponse().getStatus()).isEqualTo(401);

        JsonNode unknown = body(unknownResult);
        JsonNode wrong = body(wrongResult);
        assertThat(unknown.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknown.get("message").asText()).isEqualTo(wrong.get("message").asText());
        assertThat(unknown.get("errors").toString()).isEqualTo(wrong.get("errors").toString());
        assertThat(unknown.get("requestId").asText()).isNotEmpty();
    }

    @Test
    void accountLocksAfterMaxFailuresEvenWithCorrectPassword() throws Exception {
        createLandlord();
        for (int i = 0; i < 5; i++) {
            login("landlord@example.com", "WrongPass1");
        }
        MvcResult lockedResult = login("landlord@example.com", "WrongPass1");
        assertThat(lockedResult.getResponse().getStatus()).isEqualTo(401);

        MvcResult correctWhileLocked = login("landlord@example.com", "Password1");
        assertThat(correctWhileLocked.getResponse().getStatus()).isEqualTo(401);
        JsonNode locked = body(lockedResult);
        JsonNode blocked = body(correctWhileLocked);
        assertThat(locked.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(blocked.get("code").asText()).isEqualTo(locked.get("code").asText());
        assertThat(blocked.get("message").asText()).isEqualTo(locked.get("message").asText());
    }

    @Test
    void refreshReadsCookieRotatesItAndOmitsTokenFromBody() throws Exception {
        createLandlord();
        String first = refreshCookieValue(login("landlord@example.com", "Password1"));
        String csrf = csrfToken();

        MvcResult refresh = refreshWith(first, csrf)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();
        String second = refreshCookieValue(refresh);
        assertThat(second).isNotEqualTo(first);

        refreshWith(first, csrf)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void reuseOfRevokedTokenRevokesWholeFamily() throws Exception {
        User landlord = authService.createUser("family@example.com", "Password1", Role.LANDLORD, null);
        String first = refreshCookieValue(login("family@example.com", "Password1"));
        String csrf = csrfToken();

        String second = refreshCookieValue(refreshWith(first, csrf).andExpect(status().isOk()).andReturn());

        refreshWith(first, csrf).andExpect(status().isUnauthorized());

        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, landlord.getId());
        assertThat(active).isZero();

        refreshWith(second, csrf).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesCookieAndIsIdempotent() throws Exception {
        createLandlord();
        String refresh = refreshCookieValue(login("landlord@example.com", "Password1"));
        String csrf = csrfToken();

        MvcResult logout = logoutWith(refresh, csrf).andExpect(status().isNoContent()).andReturn();
        assertThat(refreshCookieHeader(logout)).contains("Max-Age=0");

        refreshWith(refresh, csrf).andExpect(status().isUnauthorized());

        logoutWith(refresh, csrf).andExpect(status().isNoContent());
    }

    @Test
    void expiredRefreshTokenIsRejected() throws Exception {
        User landlord = createLandlord();
        String raw = "expired-raw-refresh-token";
        Instant now = Instant.now();
        jdbcTemplate.update(
                "INSERT INTO refresh_tokens (user_id, token_hash, expires_at, created_at) VALUES (?, ?, ?, ?)",
                landlord.getId(), RefreshTokenHasher.hash(raw),
                java.sql.Timestamp.from(now.minusSeconds(60)),
                java.sql.Timestamp.from(now.minusSeconds(120)));

        refreshWith(raw, csrfToken())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void refreshWithoutCookieIsRejectedWith401Envelope() throws Exception {
        createLandlord();
        String csrf = csrfToken();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(CSRF_COOKIE, csrf))
                        .header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void csrfProtectsRefreshAndLogout() throws Exception {
        createLandlord();
        String refresh = refreshCookieValue(login("landlord@example.com", "Password1"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE, refresh)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new Cookie(REFRESH_COOKIE, refresh)))
                .andExpect(status().isForbidden());

        String csrf = csrfToken();
        refreshWith(refresh, csrf).andExpect(status().isOk());
        logoutWith(refresh, csrf).andExpect(status().isNoContent());
    }

    @Test
    void corsAllowsConfiguredOriginWithCredentials() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type,x-xsrf-token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string("Access-Control-Allow-Headers", containsStringIgnoringCase("X-XSRF-TOKEN")));
    }

    @Test
    void corsRejectsDisallowedOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                        .header("Origin", "http://evil.example.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingTamperedAndInvalidTokensAreRejectedWith401Envelope() throws Exception {
        createLandlord();
        String valid = authService.login(new com.rental.user.api.LoginRequest("landlord@example.com", "Password1"))
                .accessToken();
        String tampered = valid.substring(0, valid.length() - 4) + "tamp";

        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.requestId").isNotEmpty());

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void disabledUserCannotAuthenticateWithPreviouslyValidToken() throws Exception {
        User landlord = createLandlord();
        String accessToken = authService.login(
                new com.rental.user.api.LoginRequest("landlord@example.com", "Password1")).accessToken();

        landlord.disable();
        userRepository.save(landlord);

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
    }
}
