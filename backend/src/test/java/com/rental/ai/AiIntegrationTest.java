package com.rental.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import com.rental.ai.config.AiProperties;
import com.rental.payment.PaymentIntegrationTestBase;

/**
 * Phase 9 AI integration and security (real PostgreSQL 16 via Testcontainers).
 * Verifies: provider=none default, closed intent whitelist, tenant intent
 * subset, ownership enforcement, authoritative debt/consumption figures, and
 * that AI queries write no audit rows. @Transactional (like MeteringIntegrationTest)
 * so user creations roll back and never disturb the shared audit-log counts.
 */
@Transactional
class AiIntegrationTest extends PaymentIntegrationTestBase {

    @Autowired
    private AiProperties aiProperties;

    private JsonNode query(String token, String message) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/ai/query")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"" + message + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void providerDefaultsToNone() {
        assertThat(aiProperties.getProvider()).isEqualTo(AiProperties.Provider.NONE);
    }

    @Test
    void tenantDebtIntentReturnsOwnDebtWithRoomEnrichment() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-tenant-debt")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantEmail = uniqueEmail("ai-tenant-debt-user");
        JsonNode tenantNode = createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        String contractId = createContract(token, roomId, tenantNode.get("id").asText(), "2026-08-01", "2026-12-31");
        long invoiceId = invoiceIdOf(generate(token, "2026-08", buildingId));
        issue(token, invoiceId);
        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());

        JsonNode response = query(tenantToken, "toi con no");

        assertThat(response.get("intent").asText()).isEqualTo("ROOM_DEBTORS");
        assertThat(response.get("aiGenerated").asBoolean()).isTrue();
        assertThat(response.get("needsClarification").asBoolean()).isFalse();
        assertThat(response.get("answer").asText()).contains("VND");
        JsonNode data = response.get("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data.size()).isGreaterThan(0);
        assertThat(data.get(0).get("roomId").asLong()).isEqualTo(Long.parseLong(roomId));
        assertThat(data.get(0).get("totalOutstanding").asText()).isEqualTo("2500000");
        assertThat(data.get(0).get("contractId").asLong()).isEqualTo(Long.parseLong(contractId));
    }

    @Test
    void tenantRevenueIntentIsForbidden() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-tenant-revenue")));
        String buildingId = createBuilding(token);
        String tenantEmail = uniqueEmail("ai-tenant-revenue-user");
        createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());

        mockMvc.perform(post("/api/v1/ai/query")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"doanh thu toa nha " + buildingId + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void unknownIntentIsUnsupported() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-unsupported")));
        createBuilding(token);

        mockMvc.perform(post("/api/v1/ai/query")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"xin chao ban\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("AI_INTENT_UNSUPPORTED"));
    }

    @Test
    void revenueWithoutBuildingAsksClarification() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-revenue-clarify")));
        createBuilding(token);

        mockMvc.perform(post("/api/v1/ai/query")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"doanh thu\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("AI_NEED_CLARIFICATION"));
    }

    @Test
    void landlordRevenueIntentReturnsAuthoritativeFigures() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-revenue")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-12-31");
        long invoiceId = invoiceIdOf(generate(token, "2026-08", buildingId));
        issue(token, invoiceId);

        JsonNode response = query(token, "doanh thu toa nha " + buildingId);

        assertThat(response.get("intent").asText()).isEqualTo("BUILDING_REVENUE");
        assertThat(response.get("answer").asText()).contains("2500000");
        JsonNode data = response.get("data");
        assertThat(data.isArray()).isTrue();
        boolean found = false;
        for (JsonNode row : data) {
            if (row.get("billingPeriod").asText().equals("2026-08")
                    && row.get("totalInvoiced").asText().equals("2500000")) {
                found = true;
            }
        }
        assertThat(found).as("revenue row for 2026-08 with invoiced 2500000").isTrue();
    }

    @Test
    void landlordCannotQueryForeignBuildingRevenue() throws Exception {
        String ownerToken = tokenFor(landlord(uniqueEmail("ai-foreign-owner")));
        String buildingId = createBuilding(ownerToken);
        String otherToken = tokenFor(landlord(uniqueEmail("ai-foreign-other")));

        mockMvc.perform(post("/api/v1/ai/query")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"doanh thu toa nha " + buildingId + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void tenantConsumptionIntentResolvesOwnRoom() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-consumption-tenant")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantEmail = uniqueEmail("ai-consumption-tenant-user");
        JsonNode tenantNode = createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        createContract(token, roomId, tenantNode.get("id").asText(), "2026-08-01", "2026-12-31");
        String meterId = createMeter(token, roomId, "ELECTRICITY", "AI-E-1", "2026-08-01");
        String readingId = createReading(token, meterId, "2026-08-15", "2026-08", "100", "MANUAL");
        finalizeReading(token, meterId, readingId);
        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());

        JsonNode response = query(tenantToken, "tieu thu dien");

        assertThat(response.get("intent").asText()).isEqualTo("ROOM_CONSUMPTION");
        JsonNode data = response.get("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data.size()).isEqualTo(1);
        assertThat(data.get(0).get("roomId").asLong()).isEqualTo(Long.parseLong(roomId));
        assertThat(data.get(0).get("totalConsumption").asText()).isEqualTo("100");
    }

    @Test
    void landlordAnomalyIntentFlagsConsumptionSpike() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-anomaly")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "AI-E-2", "2026-05-01");
        finalizeReading(token, meterId, createReading(token, meterId, "2026-05-20", "2026-05", "100", "MANUAL"));
        finalizeReading(token, meterId, createReading(token, meterId, "2026-06-20", "2026-06", "200", "MANUAL"));
        finalizeReading(token, meterId, createReading(token, meterId, "2026-07-20", "2026-07", "300", "MANUAL"));
        finalizeReading(token, meterId, createReading(token, meterId, "2026-08-15", "2026-08", "900", "MANUAL"));

        JsonNode response = query(token, "bat thuong tieu thu dien toa nha " + buildingId);

        assertThat(response.get("intent").asText()).isEqualTo("CONSUMPTION_ANOMALY");
        JsonNode data = response.get("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data.size()).isEqualTo(1);
        JsonNode anomaly = data.get(0);
        assertThat(anomaly.get("roomId").asLong()).isEqualTo(Long.parseLong(roomId));
        assertThat(anomaly.get("isSuggestion").asBoolean()).isTrue();
        assertThat(anomaly.get("consumption").asText()).isEqualTo("600");
        assertThat(anomaly.get("ratio").decimalValue().doubleValue()).isGreaterThanOrEqualTo(1.5);
    }

    @Test
    void analysisConsumptionEndpointIsLandlordOnly() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-analysis")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "AI-E-3", "2026-08-01");
        finalizeReading(token, meterId, createReading(token, meterId, "2026-08-15", "2026-08", "100", "MANUAL"));
        String tenantEmail = uniqueEmail("ai-analysis-user");
        createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());

        mockMvc.perform(get("/api/v1/ai/analysis/consumption")
                        .param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roomId").value(Long.parseLong(roomId)))
                .andExpect(jsonPath("$[0].totalConsumption").value("100"));

        mockMvc.perform(get("/api/v1/ai/analysis/consumption")
                        .param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void anomaliesEndpointIsLandlordOnlyAndOwnershipScoped() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-anomalies-ep")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "AI-E-4", "2026-05-01");
        finalizeReading(token, meterId, createReading(token, meterId, "2026-05-20", "2026-05", "100", "MANUAL"));
        finalizeReading(token, meterId, createReading(token, meterId, "2026-06-20", "2026-06", "200", "MANUAL"));
        finalizeReading(token, meterId, createReading(token, meterId, "2026-07-20", "2026-07", "300", "MANUAL"));
        finalizeReading(token, meterId, createReading(token, meterId, "2026-08-15", "2026-08", "900", "MANUAL"));

        mockMvc.perform(get("/api/v1/ai/anomalies")
                        .param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roomId").value(Long.parseLong(roomId)))
                .andExpect(jsonPath("$[0].isSuggestion").value(true));

        String foreignToken = tokenFor(landlord(uniqueEmail("ai-anomalies-foreign")));
        mockMvc.perform(get("/api/v1/ai/anomalies")
                        .param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + foreignToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void aiQueriesWriteNoAuditRows() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("ai-no-audit")));
        String buildingId = createBuilding(token);
        query(token, "doanh thu toa nha " + buildingId);
        query(token, "tieu thu dien toa nha " + buildingId);
        query(token, "bat thuong tieu thu dien toa nha " + buildingId);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = 'AI_QUERY'", Integer.class)).isZero();
    }
}