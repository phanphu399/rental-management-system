package com.rental.metering;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Shared wiring and helpers for Phase 4 metering integration tests (real
 * PostgreSQL 16 via Testcontainers). Deliberately NOT @Transactional here;
 * subclasses opt into transactional rollback where it is safe.
 */
@AutoConfigureMockMvc
public abstract class MeteringIntegrationTestBase extends AbstractIntegrationTest {

    private static final String ROOM = "{\"roomCode\":\"101\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";
    protected static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final java.util.concurrent.atomic.AtomicLong BUILDING_SEQ =
            new java.util.concurrent.atomic.AtomicLong();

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

    protected User landlord(String email) {
        return authService.createUser(email, "Password1", Role.LANDLORD, null);
    }

    protected String tokenFor(User user) {
        return jwtService.issueAccessToken(user.getId(), user.getRole());
    }

    protected String createBuilding(String token) throws Exception {
        String name = "Sky Tower " + BUILDING_SEQ.incrementAndGet();
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/buildings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"addressLine1\":\"12 Le Loi\","
                                + "\"ward\":\"Ben Nghe\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createRoom(String token, String buildingId) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ROOM))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createTenant(String token, String fullName) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + fullName + "\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected JsonNode createTenantWithUser(String token, String fullName, String email) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + fullName + "\",\"createUser\":{\"email\":\""
                                + email + "\",\"password\":\"TenantPass1\"}}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node;
    }

    protected String createContract(String token, String roomId, String tenantId, String start, String end)
            throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"startDate\":\"" + start + "\",\"endDate\":\""
                                + end + "\",\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\","
                                + "\"paymentDay\":5,\"tenants\":[{\"tenantId\":" + tenantId + ",\"lead\":true}]}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String createMeter(String token, String roomId, String type, String serial, String installedAt)
            throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/meters")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(meterBody(roomId, type, serial, installedAt, null)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String meterBody(String roomId, String type, String serial, String installedAt, String initialValue) {
        String body = "{\"roomId\":" + roomId + ",\"meterType\":\"" + type + "\",\"serialNumber\":\"" + serial
                + "\",\"installedAt\":\"" + installedAt + "\"";
        if (initialValue != null) {
            body += ",\"initialReadingValue\":\"" + initialValue + "\"";
        }
        return body + "}";
    }

    protected String createReading(String token, String meterId, String readingDate, String period,
            String value, String source) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(readingDate, period, value, source, null)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    protected String readingBody(String readingDate, String period, String value, String source, String note) {
        String body = "{\"readingDate\":\"" + readingDate + "\",\"billingPeriod\":\"" + period
                + "\",\"value\":\"" + value + "\",\"source\":\"" + source + "\"";
        if (note != null) {
            body += ",\"note\":\"" + note + "\"";
        }
        return body + "}";
    }

    protected long auditCount(String action, long entityId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }
}
