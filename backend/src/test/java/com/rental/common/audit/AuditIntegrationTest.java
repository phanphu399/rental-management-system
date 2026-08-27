package com.rental.common.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import jakarta.servlet.http.Cookie;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;

@AutoConfigureMockMvc
@Transactional
class AuditIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AuthService authService;

    @Autowired
    JwtService jwtService;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private String landlordToken(String email) {
        User landlord = authService.createUser(email, "Password1", Role.LANDLORD, null);
        return jwtService.issueAccessToken(landlord.getId(), landlord.getRole());
    }

    private long countAudit(String action) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ?", Integer.class, action);
        return count == null ? 0 : count;
    }

    private long countAuditForEntity(String action, long entityId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }

    @Test
    void tenantCreateAndUpdateAreAudited() throws Exception {
        String token = landlordToken("landlord@example.com");
        String body = "{\"fullName\":\"Nguyen Van A\",\"phone\":\"0912345678\"}";
        String id = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        assertThat(countAuditForEntity("TENANT_CREATE", Long.parseLong(id))).isEqualTo(1);

        mockMvc.perform(put("/api/v1/tenants/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nguyen Van A (new)\",\"phone\":\"0912345678\"}"))
                .andExpect(status().isOk());

        assertThat(countAuditForEntity("TENANT_UPDATE", Long.parseLong(id))).isEqualTo(1);
        String beforeData = jdbcTemplate.queryForObject(
                "SELECT before_data::text FROM audit_log WHERE action = 'TENANT_UPDATE' AND entity_id = ?",
                String.class, Long.parseLong(id));
        assertThat(beforeData).contains("Nguyen Van A");
    }

    @Test
    void tenantUserLinkAndPasswordSetAreAudited() throws Exception {
        String token = landlordToken("landlord@example.com");
        String body = "{\"fullName\":\"Nguyen Van B\",\"email\":\"tenant@example.com\",\"createUser\":"
                + "{\"email\":\"tenant@example.com\",\"password\":\"TenantPass1\"}}";
        String id = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        long entity = Long.parseLong(id);
        assertThat(countAuditForEntity("TENANT_USER_LINK", entity)).isEqualTo(1);
        assertThat(countAudit("PASSWORD_SET")).isEqualTo(2);
        String afterData = jdbcTemplate.queryForObject(
                "SELECT after_data::text FROM audit_log WHERE action = 'TENANT_USER_LINK' AND entity_id = ?",
                String.class, entity);
        assertThat(afterData).contains("tenant@example.com");
        assertThat(afterData).doesNotContain("TenantPass1");
    }

    @Test
    void accountLockoutIsAudited() throws Exception {
        authService.createUser("landlord@example.com", "Password1", Role.LANDLORD, null);
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"landlord@example.com\",\"password\":\"WrongPass1\"}"))
                    .andExpect(status().isUnauthorized());
        }
        assertThat(countAudit("ACCOUNT_LOCKED")).isEqualTo(1);
    }

    @Test
    void refreshFamilyRevocationIsAudited() throws Exception {
        User landlord = authService.createUser("landlord@example.com", "Password1", Role.LANDLORD, null);
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"landlord@example.com\",\"password\":\"Password1\"}"))
                .andExpect(status().isOk())
                .andReturn();
        Long uid = objectMapper.readTree(login.getResponse().getContentAsString()).get("user").get("id").asLong();
        String cookieName = "refresh_token_" + uid;
        String refresh = login.getResponse().getCookie(cookieName).getValue();
        String csrf = csrfToken();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("X-User-Id", String.valueOf(uid))
                        .cookie(new Cookie(cookieName, refresh), new Cookie("XSRF-TOKEN", csrf))
                        .header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header("X-User-Id", String.valueOf(uid))
                        .cookie(new Cookie(cookieName, refresh), new Cookie("XSRF-TOKEN", csrf))
                        .header("X-XSRF-TOKEN", csrf))
                .andExpect(status().isUnauthorized());

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = 'REFRESH_TOKEN_FAMILY_REVOKED' AND entity_id = ?",
                Integer.class, landlord.getId());
        assertThat(count).isEqualTo(1);
    }

    private String csrfToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void auditNeverContainsPasswordsOrTokens() throws Exception {
        String token = landlordToken("landlord@example.com");
        String secret = "SuperSecretPass1";
        mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nguyen Van C\",\"createUser\":"
                                + "{\"email\":\"tenant@example.com\",\"password\":\"" + secret + "\"}}"))
                .andExpect(status().isOk());

        String auditContent = jdbcTemplate.queryForObject(
                "SELECT COALESCE(string_agg(COALESCE(before_data::text,'') || COALESCE(after_data::text,''), ','), '') FROM audit_log",
                String.class);
        assertThat(auditContent).doesNotContain(secret);
        assertThat(auditContent).doesNotContain("TenantPass1");
    }
}
