package com.rental.tenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

@AutoConfigureMockMvc
@Transactional
class TenantIsolationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AuthService authService;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ObjectMapper objectMapper;

    private String tokenFor(User user) {
        return jwtService.issueAccessToken(user.getId(), user.getRole());
    }

    private User landlord(String email) {
        return authService.createUser(email, "Password1", Role.LANDLORD, null);
    }

    private User loadUser(Long userId) {
        return userRepository.findById(userId).orElseThrow();
    }

    private String createTenant(String token, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String createTenantUserId(String token, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.hasNonNull("userId") ? node.get("userId").asText() : null;
    }

    @Test
    void landlordCanCreateListGetAndUpdateTenants() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        String tenantId = createTenant(token, "{\"fullName\":\"Nguyen Van A\",\"phone\":\"0912345678\"}");

        mockMvc.perform(get("/api/v1/tenants").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fullName").value("Nguyen Van A"))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/tenants/" + tenantId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A"));

        mockMvc.perform(put("/api/v1/tenants/" + tenantId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nguyen Van A (updated)\",\"phone\":\"0987654321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nguyen Van A (updated)"))
                .andExpect(jsonPath("$.phone").value("0987654321"));
    }

    @Test
    void landlordCanCreateTenantWithLinkedLogin() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nguyen Van B\",\"createUser\":"
                                + "{\"email\":\"tenant@example.com\",\"password\":\"TenantPass1\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").isNotEmpty());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"tenant@example.com\",\"password\":\"TenantPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("TENANT"));
    }

    @Test
    void landlordCannotCreateDuplicateLoginEmail() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        createTenant(token, "{\"fullName\":\"Tenant One\",\"createUser\":"
                + "{\"email\":\"dup@example.com\",\"password\":\"TenantPass1\"}}");

        mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Tenant Two\",\"createUser\":"
                                + "{\"email\":\"dup@example.com\",\"password\":\"TenantPass1\"}}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void landlordCannotSeeAnotherLandlordsTenants() throws Exception {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String tenantId = createTenant(tokenA, "{\"fullName\":\"A's tenant\"}");

        mockMvc.perform(get("/api/v1/tenants").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));

        mockMvc.perform(get("/api/v1/tenants/" + tenantId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/tenants/" + tenantId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"stolen\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void tenantUserCannotAccessTenantEndpoints() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String tenantId = createTenant(token, "{\"fullName\":\"Linked tenant\",\"createUser\":"
                + "{\"email\":\"tenant@example.com\",\"password\":\"TenantPass1\"}}");
        String tenantUserId = createTenantUserId(token, "{\"fullName\":\"Linked tenant 2\",\"createUser\":"
                + "{\"email\":\"tenant2@example.com\",\"password\":\"TenantPass1\"}}");
        String tenantToken = tokenFor(loadUser(Long.valueOf(tenantUserId)));

        mockMvc.perform(get("/api/v1/tenants").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/tenants/" + tenantId).header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void tenantUserCanSeeOwnIdentityOnly() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String tenantUserId = createTenantUserId(token, "{\"fullName\":\"Linked tenant\",\"createUser\":"
                + "{\"email\":\"tenant@example.com\",\"password\":\"TenantPass1\"}}");

        String tenantToken = tokenFor(loadUser(Long.valueOf(tenantUserId)));

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TENANT"))
                .andExpect(jsonPath("$.email").value("tenant@example.com"));
    }

    @Test
    void offlineTenantCannotAuthenticate() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        createTenant(token, "{\"fullName\":\"Offline tenant\",\"email\":\"offline@example.com\"}");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"offline@example.com\",\"password\":\"Password1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tenantValidationErrorsUseEnvelope() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("fullName"));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/tenants"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tenantNotFoundReturns404Envelope() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        mockMvc.perform(get("/api/v1/tenants/999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_NOT_FOUND"));
    }
}
