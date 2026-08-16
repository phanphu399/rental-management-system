package com.rental.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import com.rental.payment.PaymentIntegrationTestBase;

/**
 * Phase 8 debt report golden numbers (ADR-0011): outstanding = total -
 * paidAmount with ISSUED/PARTIALLY_PAID/PAID and CANCELLED excluded, PAID
 * invoices counted with zero outstanding, overdue semantics relative to today
 * UTC, overdueOnly, per-building rows, landlord isolation. Real PostgreSQL 16
 * via Testcontainers.
 */
class DebtReportIntegrationTest extends PaymentIntegrationTestBase {

    private String paymentBody(String contractId, String amount) {
        return "{\"contractId\":" + contractId + ",\"amount\":\"" + amount + "\",\"method\":\"CASH\","
                + "\"paymentDate\":\"2026-08-15\"}";
    }

    @Test
    void debtDerivesOutstandingAndOverdueWithPaidIncluded() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-debt")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        // July billing: default due date is paymentDay(5) in August, before today UTC -> overdue.
        String contractId = createContract(token, roomId, tenantId, "2026-07-01", "2026-12-31");
        long jul = invoiceIdOf(generate(token, "2026-07", buildingId));
        long aug = invoiceIdOf(generate(token, "2026-08", buildingId));
        long sep = invoiceIdOf(generate(token, "2026-09", buildingId));
        issue(token, jul);
        issue(token, aug);
        issue(token, sep);
        // Pay August fully via explicit allocation: jul stays unpaid and overdue.
        recordPayment(token, paymentBody(contractId, "2500000", String.valueOf(aug)));

        mockMvc.perform(get("/api/v1/reports/debt")
                        .param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buildingId").value(Long.parseLong(buildingId)))
                .andExpect(jsonPath("$[0].totalOutstanding").value("5000000"))
                .andExpect(jsonPath("$[0].overdueAmount").value("2500000"))
                .andExpect(jsonPath("$[0].invoiceCount").value(3))
                .andExpect(jsonPath("$[0].overdueInvoiceCount").value(1));

        // overdueOnly restricts every aggregate to overdue invoices.
        mockMvc.perform(get("/api/v1/reports/debt")
                        .param("buildingId", buildingId)
                        .param("overdueOnly", "true")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalOutstanding").value("2500000"))
                .andExpect(jsonPath("$[0].overdueAmount").value("2500000"))
                .andExpect(jsonPath("$[0].invoiceCount").value(1))
                .andExpect(jsonPath("$[0].overdueInvoiceCount").value(1));

        // Cancelling sep excludes it from debt; aug (PAID) still counts.
        mockMvc.perform(post("/api/v1/invoices/" + sep + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"tenant dispute\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/reports/debt")
                        .param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalOutstanding").value("2500000"))
                .andExpect(jsonPath("$[0].overdueAmount").value("2500000"))
                .andExpect(jsonPath("$[0].invoiceCount").value(2))
                .andExpect(jsonPath("$[0].overdueInvoiceCount").value(1));
    }

    private String paymentBody(String contractId, String amount, String invoiceIds) {
        return "{\"contractId\":" + contractId + ",\"amount\":\"" + amount + "\",\"method\":\"CASH\","
                + "\"paymentDate\":\"2026-08-15\"" + (invoiceIds == null ? "" : ",\"invoiceIds\":[" + invoiceIds + "]")
                + "}";
    }

    @Test
    void debtWithoutBuildingFilterReturnsOneRowPerBuilding() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-debt-multi")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        long aug = invoiceIdOf(generate(token, "2026-08", buildingId));
        issue(token, aug);

        String secondBuilding = createBuilding(token);
        String secondRoom = createRoom(token, secondBuilding);
        String secondTenant = createTenant(token, "Tran Thi B");
        String secondContract = createContract(token, secondRoom, secondTenant, "2026-08-01", "2026-08-31");
        long secondInvoice = invoiceIdOf(generate(token, "2026-08", secondBuilding));
        issue(token, secondInvoice);
        recordPayment(token, paymentBody(secondContract, "1000000"));

        JsonNode body = objectMapper.readTree(mockMvc.perform(get("/api/v1/reports/debt")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(body).hasSize(2);
        JsonNode first = rowFor(body, Long.parseLong(buildingId));
        JsonNode second = rowFor(body, Long.parseLong(secondBuilding));
        assertThat(first.get("totalOutstanding").asText()).isEqualTo("2500000");
        assertThat(first.get("invoiceCount").asLong()).isEqualTo(1);
        assertThat(second.get("totalOutstanding").asText()).isEqualTo("1500000");
        assertThat(second.get("invoiceCount").asLong()).isEqualTo(1);
    }

    @Test
    void foreignBuildingIsForbidden() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-debt-owner")));
        createBuilding(token);
        String otherToken = tokenFor(landlord(uniqueEmail("report-debt-other")));
        String foreignBuilding = createBuilding(otherToken);

        mockMvc.perform(get("/api/v1/reports/debt")
                        .param("buildingId", foreignBuilding)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private JsonNode rowFor(JsonNode body, long buildingId) {
        for (JsonNode row : body) {
            if (row.get("buildingId").asLong() == buildingId) {
                return row;
            }
        }
        throw new AssertionError("No debt row for building " + buildingId);
    }
}