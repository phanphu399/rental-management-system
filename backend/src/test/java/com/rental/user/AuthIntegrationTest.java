package com.rental.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.Instant;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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

    private JsonNode tokens(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    @Test
    void loginSuccessReturnsTokensAndMe() throws Exception {
        createLandlord();
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"landlord@example.com\",\"password\":\"Password1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.user.email").value("landlord@example.com"))
                .andExpect(jsonPath("$.user.role").value("LANDLORD"))
                .andReturn();
        String accessToken = tokens(result).get("accessToken").asText();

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

        JsonNode unknown = objectMapper.readTree(unknownResult.getResponse().getContentAsString());
        JsonNode wrong = objectMapper.readTree(wrongResult.getResponse().getContentAsString());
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
        JsonNode locked = objectMapper.readTree(lockedResult.getResponse().getContentAsString());
        JsonNode blocked = objectMapper.readTree(correctWhileLocked.getResponse().getContentAsString());
        assertThat(locked.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(blocked.get("code").asText()).isEqualTo(locked.get("code").asText());
        assertThat(blocked.get("message").asText()).isEqualTo(locked.get("message").asText());
    }

    @Test
    void refreshRotatesAndRevokesOldToken() throws Exception {
        createLandlord();
        JsonNode login = tokens(login("landlord@example.com", "Password1"));
        String first = login.get("refreshToken").asText();

        MvcResult refresh = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + first + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();
        String second = tokens(refresh).get("refreshToken").asText();
        assertThat(second).isNotEqualTo(first);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + first + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void reuseOfRevokedTokenRevokesWholeFamily() throws Exception {
        User landlord = authService.createUser("family@example.com", "Password1", Role.LANDLORD, null);
        JsonNode login = tokens(login("family@example.com", "Password1"));
        String first = login.get("refreshToken").asText();

        MvcResult refresh = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + first + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String second = tokens(refresh).get("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + first + "\"}"))
                .andExpect(status().isUnauthorized());

        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, landlord.getId());
        assertThat(active).isZero();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + second + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesPresentedRefreshTokenAndIsIdempotent() throws Exception {
        createLandlord();
        JsonNode login = tokens(login("landlord@example.com", "Password1"));
        String refresh = login.get("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isNoContent());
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

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + raw + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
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
