package com.rental.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import com.rental.payment.PaymentIntegrationTestBase;

/**
 * Phase 8 revenue report golden numbers (ADR-0011): accrual by billingPeriod,
 * ISSUED/PARTIALLY_PAID/PAID included, DRAFT and CANCELLED excluded,
 * totalCollected as a separate KPI, building isolation and tenant 403. Real
 * PostgreSQL 16 via Testcontainers.
 */
class RevenueReportIntegrationTest extends PaymentIntegrationTestBase {

    private String[] setupBuildingWithInvoices(String email, String endDate) throws Exception {
        String token = tokenFor(landlord(uniqueEmail(email)));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", endDate);
        return new String[] { token, buildingId, contractId };
    }

    private String paymentBody(String contractId, String amount) {
        return "{\"contractId\":" + contractId + ",\"amount\":\"" + amount + "\",\"method\":\"CASH\","
                + "\"paymentDate\":\"2026-08-15\"}";
    }

    @Test
    void revenueExcludesDraftAndCancelledAndBucketsByBillingPeriod() throws Exception {
        String[] ids = setupBuildingWithInvoices("report-revenue", "2026-12-31");
        String token = ids[0];
        String buildingId = ids[1];
        String contractId = ids[2];

        long aug = invoiceIdOf(generate(token, "2026-08", buildingId));
        long sep = invoiceIdOf(generate(token, "2026-09", buildingId));
        long oct = invoiceIdOf(generate(token, "2026-10", buildingId));
        issue(token, aug);
        issue(token, sep);
        issue(token, oct);
        // 2026-11 stays DRAFT (never issued).
        generate(token, "2026-11", buildingId);
        // 2026-10 is cancelled.
        mockMvc.perform(post("/api/v1/invoices/" + oct + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"tenant dispute\"}"))
                .andExpect(status().isOk());

        // Aug fully paid (PAID), Sep partially paid (PARTIALLY_PAID).
        JsonNode first = recordPayment(token, paymentBody(contractId, "2500000"));
        assertThatPayment(first, aug, "2500000");
        JsonNode second = recordPayment(token, paymentBody(contractId, "1000000"));
        assertThatPayment(second, sep, "1000000");

        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("from", "2026-08")
                        .param("to", "2026-11")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].billingPeriod").value("2026-08"))
                .andExpect(jsonPath("$.content[0].totalInvoiced").value("2500000"))
                .andExpect(jsonPath("$.content[0].totalCollected").value("2500000"))
                .andExpect(jsonPath("$.content[1].billingPeriod").value("2026-09"))
                .andExpect(jsonPath("$.content[1].totalInvoiced").value("2500000"))
                .andExpect(jsonPath("$.content[1].totalCollected").value("1000000"))
                .andExpect(jsonPath("$.content[2].billingPeriod").value("2026-10"))
                .andExpect(jsonPath("$.content[2].totalInvoiced").value("0"))
                .andExpect(jsonPath("$.content[3].billingPeriod").value("2026-11"))
                .andExpect(jsonPath("$.content[3].totalInvoiced").value("0"));

        // Pagination is honored over the bounded month rows.
        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("from", "2026-08")
                        .param("to", "2026-11")
                        .param("page", "0")
                        .param("size", "2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(4))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void buildingFilterScopesRevenueAndForeignBuildingIsForbidden() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-revenue-owner")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        long aug = invoiceIdOf(generate(token, "2026-08", buildingId));
        issue(token, aug);
        recordPayment(token, paymentBody(contractId, "2500000"));

        // A second building owned by the same landlord has no invoices.
        String otherBuilding = createBuilding(token);
        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("buildingId", otherBuilding)
                        .param("from", "2026-08")
                        .param("to", "2026-08")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].totalInvoiced").value("0"));

        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("buildingId", buildingId)
                        .param("from", "2026-08")
                        .param("to", "2026-08")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].totalInvoiced").value("2500000"))
                .andExpect(jsonPath("$.content[0].totalCollected").value("2500000"));

        // A different landlord's building is rejected with 403, never leaked.
        String otherToken = tokenFor(landlord(uniqueEmail("report-revenue-other")));
        String foreignBuilding = createBuilding(otherToken);
        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("buildingId", foreignBuilding)
                        .param("from", "2026-08")
                        .param("to", "2026-08")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void tenantGetsForbiddenOnAllReportEndpoints() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-revenue-tenant")));
        String buildingId = createBuilding(token);
        String tenantEmail = uniqueEmail("report-revenue-tenant-user");
        createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());

        mockMvc.perform(get("/api/v1/reports/revenue").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/occupancy").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/debt").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/revenue").param("buildingId", buildingId)
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidRangeIsBadRequest() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("report-revenue-range")));
        createBuilding(token);

        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("from", "2026-11")
                        .param("to", "2026-08")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REPORT_RANGE_INVALID"));

        // Range wider than the 120-month bounded window is rejected.
        mockMvc.perform(get("/api/v1/reports/revenue")
                        .param("from", "2020-01")
                        .param("to", "2030-12")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REPORT_RANGE_INVALID"));

        mockMvc.perform(get("/api/v1/reports/occupancy")
                        .param("from", "2026-11")
                        .param("to", "2026-08")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REPORT_RANGE_INVALID"));
    }

    private void assertThatPayment(JsonNode payment, long invoiceId, String amount) {
        JsonNode allocation = null;
        for (JsonNode a : payment.get("allocations")) {
            if (a.get("invoiceId").asLong() == invoiceId) {
                allocation = a;
            }
        }
        if (allocation == null) {
            throw new AssertionError("Expected allocation for invoice " + invoiceId);
        }
        assertThat(allocation.get("amount").asText()).isEqualTo(amount);
    }
}