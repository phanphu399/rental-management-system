package com.rental.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import com.rental.billing.BillingIntegrationTestBase;

/**
 * Phase 8 occupancy report golden numbers (ADR-0011): monthly snapshot overlap
 * boundaries, effectiveEndDate = COALESCE(terminatedDate, endDate), a room
 * counted at most once per month (consecutive contracts), and RETIRED /
 * soft-deleted rooms excluded from the denominator. Real PostgreSQL 16 via
 * Testcontainers.
 */
class OccupancyReportIntegrationTest extends BillingIntegrationTestBase {

    private static final String ROOM_102 = "{\"roomCode\":\"102\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";
    private static final String ROOM_103 = "{\"roomCode\":\"103\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";
    private static final String ROOM_104 = "{\"roomCode\":\"104\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";

    @Test
    void occupancyIsMonthlySnapshotWithRetiredAndDeletedRoomsExcluded() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-occupancy")));
        String buildingId = createBuilding(token);
        String room1 = createRoom(token, buildingId);
        String room2 = createRoom(token, buildingId, ROOM_102);
        String room3 = createRoom(token, buildingId, ROOM_103);
        String room4 = createRoom(token, buildingId, ROOM_104);
        String tenant1 = createTenant(token, "Nguyen Van A");
        String tenant2 = createTenant(token, "Tran Thi B");

        // room1: contract A (Aug-Oct) then consecutive contract B (Nov-Dec).
        createContract(token, room1, tenant1, "2026-08-01", "2026-10-31");
        // room2: occupied Aug-Sep only (terminated 2026-09-15).
        String room2Contract = createContract(token, room2, tenant2, "2026-08-01", "2026-12-31");
        mockMvc.perform(post("/api/v1/contracts/" + room2Contract + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"2026-09-15\",\"reason\":\"room reallocated\"}"))
                .andExpect(status().isOk());
        createContract(token, room1, tenant1, "2026-11-01", "2026-12-31");

        // room3 retired and room4 soft-deleted: excluded from the denominator.
        jdbcTemplate.update("UPDATE room SET status = 'RETIRED' WHERE id = ?", Long.parseLong(room3));
        jdbcTemplate.update("UPDATE room SET deleted_at = now() WHERE id = ?", Long.parseLong(room4));

        JsonNode body = objectMapper.readTree(mockMvc.perform(get("/api/v1/reports/occupancy")
                        .param("buildingId", buildingId)
                        .param("from", "2026-08")
                        .param("to", "2026-12")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(5))
                .andReturn().getResponse().getContentAsString());

        JsonNode rows = body.get("content");
        assertRow(rows.get(0), "2026-08", 2, 2, 1.0);
        assertRow(rows.get(1), "2026-09", 2, 2, 1.0);
        assertRow(rows.get(2), "2026-10", 1, 2, 0.5);
        // room1 counted once in November via the consecutive contract B.
        assertRow(rows.get(3), "2026-11", 1, 2, 0.5);
        assertRow(rows.get(4), "2026-12", 1, 2, 0.5);
    }

    @Test
    void occupancyWithNoRoomsReturnsZeroRate() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-occupancy-empty")));
        createBuilding(token);

        mockMvc.perform(get("/api/v1/reports/occupancy")
                        .param("from", "2026-08")
                        .param("to", "2026-08")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].billingPeriod").value("2026-08"))
                .andExpect(jsonPath("$.content[0].occupiedRooms").value(0))
                .andExpect(jsonPath("$.content[0].totalRooms").value(0))
                .andExpect(jsonPath("$.content[0].occupancyRate").value(0));
    }

    private void assertRow(JsonNode row, String period, long occupied, long total, double rate) {
        assertThat(row.get("billingPeriod").asText()).isEqualTo(period);
        assertThat(row.get("occupiedRooms").asLong()).isEqualTo(occupied);
        assertThat(row.get("totalRooms").asLong()).isEqualTo(total);
        assertThat(row.get("occupancyRate").asDouble()).isEqualTo(rate);
    }
}