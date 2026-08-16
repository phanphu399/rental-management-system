package com.rental.billing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import com.rental.AbstractIntegrationTest;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared wiring and helpers for Phase 5 billing integration tests (real
 * PostgreSQL 16 via Testcontainers). Deliberately NOT @Transactional here;
 * subclasses opt into transactional rollback where it is safe.
 */
@AutoConfigureMockMvc
public abstract class BillingIntegrationTestBase extends AbstractIntegrationTest {

    private static final String ROOM = "{\"roomCode\":\"101\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";
    private static final AtomicLong SEQ = new AtomicLong();
    protected static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected AuthService authService;

    @Autowired
    protected JwtService jwtService;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected EntityManager entityManager;

    protected User landlord(String email) {
        return authService.createUser(email, "Password1", Role.LANDLORD, null);
    }

    protected String tokenFor(User user) {
        return jwtService.issueAccessToken(user.getId(), user.getRole());
    }

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + SEQ.incrementAndGet() + "@example.com";
    }

    protected String createBuilding(String token) throws Exception {
        String name = "Sky Tower " + SEQ.incrementAndGet();
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/buildings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"addressLine1\":\"12 Le Loi\","
                                + "\"ward\":\"Ben Nghe\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createRoom(String token, String buildingId) throws Exception {
        return createRoom(token, buildingId, ROOM);
    }

    protected String createRoom(String token, String buildingId, String body) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createTenant(String token, String fullName) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + fullName + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected JsonNode createTenantWithUser(String token, String fullName, String email) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + fullName + "\",\"createUser\":{\"email\":\""
                                + email + "\",\"password\":\"TenantPass1\"}}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    protected String createContract(String token, String roomId, String tenantId, String start, String end)
            throws Exception {
        return createContract(token, roomId, tenantId, start, end, "2500000", "2500000", 5);
    }

    protected String createContract(String token, String roomId, String tenantId, String start, String end,
            String rent, String deposit, int paymentDay) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"startDate\":\"" + start + "\",\"endDate\":\""
                                + end + "\",\"rentAmount\":\"" + rent + "\",\"agreedDeposit\":\"" + deposit + "\","
                                + "\"paymentDay\":" + paymentDay + ",\"tenants\":[{\"tenantId\":" + tenantId
                                + ",\"lead\":true}]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createMeter(String token, String roomId, String type, String serial, String installedAt)
            throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/meters")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"meterType\":\"" + type + "\",\"serialNumber\":\""
                                + serial + "\",\"installedAt\":\"" + installedAt + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createReading(String token, String meterId, String readingDate, String period,
            String value, String source) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"readingDate\":\"" + readingDate + "\",\"billingPeriod\":\"" + period
                                + "\",\"value\":\"" + value + "\",\"source\":\"" + source + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected void finalizeReading(String token, String meterId, String readingId) throws Exception {
        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + readingId + "/finalize")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    protected String createUtilityRate(String token, String buildingId, String type, String rate,
            String effectiveFrom) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/utility-rates")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"buildingId\":" + buildingId + ",\"meterType\":\"" + type + "\",\"rate\":\""
                                + rate + "\",\"effectiveFrom\":\"" + effectiveFrom + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected JsonNode generate(String token, String period, String buildingId) throws Exception {
        String body = "{\"billingPeriod\":\"" + period + "\""
                + (buildingId == null ? "" : ",\"buildingId\":" + buildingId) + "}";
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    protected long auditCount(String action, long entityId) {
        entityManager.flush();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }

    protected String d(LocalDate date) {
        return date.format(DATE);
    }
}