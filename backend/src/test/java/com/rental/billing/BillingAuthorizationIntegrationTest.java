package com.rental.billing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import com.rental.user.domain.User;

/**
 * Phase 5 authorization (decisions 2/12): landlords act on invoices of buildings
 * they own; tenants are strictly read-only and only for contracts where they are
 * a party. Cross-owner and cross-tenant access yields 403 ACCESS_DENIED. Real
 * PostgreSQL 16 via Testcontainers.
 */
@Transactional
class BillingAuthorizationIntegrationTest extends BillingIntegrationTestBase {

    private long invoiceId(JsonNode gen) {
        return gen.get("generated").get(0).get("id").asLong();
    }

    private JsonNode tenantWithUser(String token, String fullName, String email) throws Exception {
        return createTenantWithUser(token, fullName, email);
    }

    @Test
    void landlordOnlySeesInvoicesForOwnedBuildings() throws Exception {
        User landlordA = landlord(uniqueEmail("auth-owner-a"));
        User landlordB = landlord(uniqueEmail("auth-owner-b"));
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String buildingA = createBuilding(tokenA);
        String roomA = createRoom(tokenA, buildingA);
        String tenantA = createTenant(tokenA, "Nguyen Van A");
        createContract(tokenA, roomA, tenantA, "2026-08-01", "2026-08-31");
        long invoiceA = invoiceId(generate(tokenA, "2026-08", buildingA));

        String buildingB = createBuilding(tokenB);
        String roomB = createRoom(tokenB, buildingB);
        String tenantB = createTenant(tokenB, "Tran Thi B");
        createContract(tokenB, roomB, tenantB, "2026-08-01", "2026-08-31");
        generate(tokenB, "2026-08", buildingB);

        mockMvc.perform(get("/api/v1/invoices/" + invoiceA).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/invoices").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(org.hamcrest.Matchers.not((int) invoiceA)));
    }

    @Test
    void tenantSeesOnlyTheirOwnContractInvoices() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("auth-tenant")));
        String buildingId = createBuilding(token);
        String roomA = createRoom(token, buildingId);
        String roomB = createRoom(token, buildingId, "{\"roomCode\":\"102\",\"floor\":2,\"roomType\":\"STUDIO\","
                + "\"basePrice\":\"1500000\"}");

        JsonNode tenantA = tenantWithUser(token, "Nguyen Van A", uniqueEmail("auth-tenant-a"));
        JsonNode tenantB = tenantWithUser(token, "Tran Thi B", uniqueEmail("auth-tenant-b"));
        User userA = userRepository.findById(tenantA.get("userId").asLong()).orElseThrow();
        User userB = userRepository.findById(tenantB.get("userId").asLong()).orElseThrow();
        String tokenA = tokenFor(userA);
        String tokenB = tokenFor(userB);

        String contractA = createContract(token, roomA, tenantA.get("id").asText(), "2026-08-01", "2026-08-31");
        String contractB = createContract(token, roomB, tenantB.get("id").asText(), "2026-08-01", "2026-08-31");
        long invoiceA = invoiceId(generate(token, "2026-08", buildingId));
        generate(token, "2026-08", buildingId);
        long invoiceB = jdbcTemplate.queryForObject(
                "SELECT id FROM invoice WHERE contract_id = ?", Long.class, Long.parseLong(contractB));

        mockMvc.perform(get("/api/v1/invoices/" + invoiceA).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mockMvc.perform(get("/api/v1/invoices/" + invoiceA).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/contracts/" + contractA + "/invoices")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value((int) invoiceA));
        mockMvc.perform(get("/api/v1/contracts/" + contractB + "/invoices")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/invoices").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value((int) invoiceA));
        mockMvc.perform(get("/api/v1/invoices").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value((int) invoiceB));
    }

    @Test
    void tenantCannotMutateInvoices() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("auth-mutate")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        JsonNode tenantNode = tenantWithUser(token, "Nguyen Van A", uniqueEmail("auth-mutate-t"));
        String tenantId = tenantNode.get("id").asText();
        createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        long invoiceId = invoiceId(generate(token, "2026-08", buildingId));

        User tenantUser = userRepository.findById(tenantNode.get("userId").asLong()).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/issue")
                        .header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/cancel")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INTERNET\",\"description\":\"x\",\"amount\":\"100000\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billingPeriod\":\"2026-09\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void landlordCannotGenerateForBuildingTheyDoNotOwn() throws Exception {
        User landlordA = landlord(uniqueEmail("auth-gen-a"));
        User landlordB = landlord(uniqueEmail("auth-gen-b"));
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String buildingA = createBuilding(tokenA);
        createRoom(tokenA, buildingA);

        mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billingPeriod\":\"2026-08\",\"buildingId\":" + buildingA + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void invoiceListFilteredByBillingPeriodAndBuildingIsTyped() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("auth-period-filter")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van C");
        createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        generate(token, "2026-08", buildingId);

        mockMvc.perform(get("/api/v1/invoices")
                        .param("billingPeriod", "2026-08")
                        .param("buildingId", buildingId)
                        .param("page", "0")
                        .param("size", "100")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$.content[0].billingPeriod").value("2026-08"));
    }
}