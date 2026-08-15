package com.rental.metering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import com.rental.user.domain.User;

/**
 * Phase 4 authorization (spec sections 12/13, ADR-0008): landlords act only on
 * rooms in buildings they own; tenants are strictly read-only and only for
 * rooms covered by their own contracts. Mutations are rejected at the method
 * security layer (403) and cross-owner/cross-tenant reads at AccessPolicy.
 */
@Transactional
class MeteringAuthorizationIntegrationTest extends MeteringIntegrationTestBase {

    private static final LocalDate NOW = LocalDate.now();
    private static final String P0 = NOW.withDayOfMonth(1).format(DATE);
    private static final String P0_YM = NOW.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));

    private JsonNode setUpTenantInRoom(String landlordToken, String roomId, String fullName, String email)
            throws Exception {
        JsonNode tenantNode = createTenantWithUser(landlordToken, fullName, email);
        createContract(landlordToken, roomId, tenantNode.get("id").asText(), P0,
                NOW.plusMonths(1).withDayOfMonth(1).minusDays(1).format(DATE));
        return tenantNode;
    }

    @Test
    void tenantCanReadOwnRoomsMetersAndReadings() throws Exception {
        User landlord = landlord("auth-tenant@example.com");
        String token = tokenFor(landlord);
        String roomId = createRoom(token, createBuilding(token));
        JsonNode tenantNode = setUpTenantInRoom(token, roomId, "Nguyen Van A", "tenant-a@example.com");
        User tenantUser = userRepository.findById(tenantNode.get("userId").asLong()).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-6001", P0);
        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/meters")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(Integer.parseInt(meterId)));

        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/readings")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("500"));
    }

    @Test
    void tenantCannotReadRoomsOutsideTheirOwnContracts() throws Exception {
        User landlord = landlord("auth-tenant-outside@example.com");
        String token = tokenFor(landlord);
        String myRoom = createRoom(token, createBuilding(token));
        String otherRoom = createRoom(token, createBuilding(token));
        JsonNode tenantNode = setUpTenantInRoom(token, myRoom, "Nguyen Van A", "tenant-b@example.com");
        User tenantUser = userRepository.findById(tenantNode.get("userId").asLong()).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        String meterId = createMeter(token, otherRoom, "ELECTRICITY", "EL-6002", P0);

        mockMvc.perform(get("/api/v1/rooms/" + otherRoom + "/meters")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void tenantCannotCreateUpdateFinalizeCorrectOrDelete() throws Exception {
        User landlord = landlord("auth-tenant-mutate@example.com");
        String token = tokenFor(landlord);
        String roomId = createRoom(token, createBuilding(token));
        JsonNode tenantNode = setUpTenantInRoom(token, roomId, "Nguyen Van A", "tenant-c@example.com");
        User tenantUser = userRepository.findById(tenantNode.get("userId").asLong()).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-6003", P0);
        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(post("/api/v1/meters")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(meterBody(roomId, "WATER", "WT-6003", P0, null)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(P0, P0_YM, "510", "MANUAL", null)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(P0, P0_YM, "510", "MANUAL", null)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + readingId + "/finalize")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + readingId + "/correct")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedValue\":\"510\",\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/replace")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"closingReadingDate\":\"" + P0 + "\",\"closingReadingValue\":\"520\","
                                + "\"closingReadingSource\":\"MANUAL\",\"newSerialNumber\":\"EL-6004\","
                                + "\"newInstalledAt\":\"" + P0 + "\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/meters/" + meterId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void landlordCannotManageAnotherLandlordsMeters() throws Exception {
        User landlordA = landlord("auth-a@example.com");
        User landlordB = landlord("auth-b@example.com");
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String roomId = createRoom(tokenA, createBuilding(tokenA));
        String meterId = createMeter(tokenA, roomId, "ELECTRICITY", "EL-6005", P0);

        mockMvc.perform(get("/api/v1/meters/" + meterId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/meters?roomId=" + roomId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/meters/" + meterId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serialNumber\":\"EL-6005X\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void readingNotFoundReturns404Envelope() throws Exception {
        User landlord = landlord("auth-404@example.com");
        String token = tokenFor(landlord);
        String roomId = createRoom(token, createBuilding(token));
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-6006", P0);

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("METER_READING_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/meters/999999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("METER_NOT_FOUND"));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/rooms/1/meters"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
