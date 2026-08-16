package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 5 invoice generation (decision 1/12): deterministic monthly generation
 * for billable contracts, idempotency, per-contract data failure reporting, and
 * cancel + replacement linked by invoice_adjustment. Real PostgreSQL 16 via
 * Testcontainers.
 */
@Transactional
class BillingGenerationIntegrationTest extends BillingIntegrationTestBase {

    private long invoiceId(JsonNode generateResponse) {
        return generateResponse.get("generated").get(0).get("id").asLong();
    }

    @Test
    void validInvoiceGenerationProducesCorrectInvoice() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-valid")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-GEN-1", "2026-08-01");
        String wtMeter = createMeter(token, roomId, "WATER", "WT-GEN-1", "2026-08-01");
        String elReading = createReading(token, elMeter, "2026-08-05", "2026-08", "100", "MANUAL");
        String wtReading = createReading(token, wtMeter, "2026-08-05", "2026-08", "20", "MANUAL");
        finalizeReading(token, elMeter, elReading);
        finalizeReading(token, wtMeter, wtReading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");
        createUtilityRate(token, buildingId, "WATER", "12000", "2026-08");

        JsonNode gen = generate(token, "2026-08", buildingId);

        assertThat(gen.get("generated")).hasSize(1);
        assertThat(gen.get("skipped")).isEmpty();
        assertThat(gen.get("failed")).isEmpty();
        long invoiceId = invoiceId(gen);
        assertThat(gen.get("generated").get(0).get("total").asText()).isEqualTo("3090000");
        assertThat(auditCount("INVOICE_GENERATE", invoiceId)).isEqualTo(1);

        mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractId").value(Integer.parseInt(contractId)))
                .andExpect(jsonPath("$.roomId").value(Integer.parseInt(roomId)))
                .andExpect(jsonPath("$.billingPeriod").value("2026-08"))
                .andExpect(jsonPath("$.issueDate").value("2026-08-01"))
                .andExpect(jsonPath("$.dueDate").value("2026-09-05"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.subtotal").value("3090000"))
                .andExpect(jsonPath("$.total").value("3090000"))
                .andExpect(jsonPath("$.lineItems", hasSize(3)))
                .andExpect(jsonPath("$.lineItems[0].type").value("RENT"))
                .andExpect(jsonPath("$.lineItems[0].quantity").value("31"))
                .andExpect(jsonPath("$.lineItems[0].rawAmount").value("2500000"))
                .andExpect(jsonPath("$.lineItems[0].amount").value("2500000"))
                .andExpect(jsonPath("$.lineItems[1].type").value("ELECTRICITY"))
                .andExpect(jsonPath("$.lineItems[1].quantity").value("100"))
                .andExpect(jsonPath("$.lineItems[1].rawAmount").value("350000"))
                .andExpect(jsonPath("$.lineItems[1].amount").value("350000"))
                .andExpect(jsonPath("$.lineItems[2].type").value("WATER"))
                .andExpect(jsonPath("$.lineItems[2].quantity").value("20"))
                .andExpect(jsonPath("$.lineItems[2].rawAmount").value("240000"))
                .andExpect(jsonPath("$.lineItems[2].amount").value("240000"));

        BigDecimal dbSubtotal = jdbcTemplate.queryForObject(
                "SELECT subtotal FROM invoice WHERE id = ?", BigDecimal.class, invoiceId);
        BigDecimal dbTotal = jdbcTemplate.queryForObject(
                "SELECT total FROM invoice WHERE id = ?", BigDecimal.class, invoiceId);
        assertThat(dbSubtotal).isEqualByComparingTo("3090000");
        assertThat(dbTotal).isEqualByComparingTo("3090000");
    }

    @Test
    void historicalExpiredContractIsBilled() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-historical")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-06-01", "2026-06-30");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-GEN-H1", "2026-06-01");
        String reading = createReading(token, elMeter, "2026-06-05", "2026-06", "80", "MANUAL");
        finalizeReading(token, elMeter, reading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-06");

        JsonNode gen = generate(token, "2026-06", buildingId);

        assertThat(gen.get("generated")).hasSize(1);
        assertThat(gen.get("generated").get(0).get("contractId").asText()).isEqualTo(contractId);
        assertThat(gen.get("failed")).isEmpty();
    }

    @Test
    void futureContractIsNotBillableForEarlierPeriod() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-future")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        createContract(token, roomId, tenantId, "2026-09-01", "2026-09-30");

        JsonNode gen = generate(token, "2026-08", buildingId);

        assertThat(gen.get("generated")).isEmpty();
        assertThat(gen.get("skipped")).isEmpty();
        assertThat(gen.get("failed")).isEmpty();
    }

    @Test
    void idempotentGenerationSkipsExistingInvoice() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-idem")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");

        JsonNode first = generate(token, "2026-08", buildingId);
        assertThat(first.get("generated")).hasSize(1);
        long invoiceId = invoiceId(first);

        JsonNode second = generate(token, "2026-08", buildingId);
        assertThat(second.get("generated")).isEmpty();
        assertThat(second.get("skipped")).hasSize(1);
        assertThat(second.get("skipped").get(0).get("contractId").asText()).isEqualTo(contractId);
        assertThat(second.get("skipped").get(0).get("reason").asText()).isEqualTo("INVOICE_ALREADY_EXISTS");

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE contract_id = ?", Integer.class, Long.parseLong(contractId));
        assertThat(count).isEqualTo(1);
        assertThat(auditCount("INVOICE_GENERATE", invoiceId)).isEqualTo(1);
    }

    @Test
    void duplicateGenerationProducesNoSecondNonCancelledInvoice() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-dup")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");

        generate(token, "2026-08", buildingId);
        generate(token, "2026-08", buildingId);

        Integer nonCancelled = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE contract_id = ? AND status <> 'CANCELLED'",
                Integer.class, Long.parseLong(contractId));
        assertThat(nonCancelled).isEqualTo(1);
    }

    @Test
    void partialGenerationFailuresAreReported() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-partial")));
        String buildingId = createBuilding(token);
        String roomA = createRoom(token, buildingId);
        String roomB = createRoom(token, buildingId, "{\"roomCode\":\"102\",\"floor\":2,\"roomType\":\"STUDIO\","
                + "\"basePrice\":\"1500000\"}");
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");
        String contractA = createContract(token, roomA, tenantA, "2026-08-01", "2026-08-31");
        String contractB = createContract(token, roomB, tenantB, "2026-08-01", "2026-08-31");

        // Room A is complete: meter + FINAL reading + rate.
        String elA = createMeter(token, roomA, "ELECTRICITY", "EL-GEN-PA", "2026-08-01");
        String readingA = createReading(token, elA, "2026-08-05", "2026-08", "50", "MANUAL");
        finalizeReading(token, elA, readingA);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");

        // Room B has a meter but no reading for the period -> data incomplete.
        createMeter(token, roomB, "ELECTRICITY", "EL-GEN-PB", "2026-08-01");

        JsonNode gen = generate(token, "2026-08", buildingId);

        assertThat(gen.get("generated")).hasSize(1);
        assertThat(gen.get("generated").get(0).get("contractId").asText()).isEqualTo(contractA);
        assertThat(gen.get("skipped")).isEmpty();
        assertThat(gen.get("failed")).hasSize(1);
        assertThat(gen.get("failed").get(0).get("contractId").asText()).isEqualTo(contractB);
        assertThat(gen.get("failed").get(0).get("code").asText()).isEqualTo("BILLING_DATA_INCOMPLETE");
        assertThat(gen.get("failed").get(0).get("message").asText()).contains("Missing");
    }

    @Test
    void cancelledInvoiceIsReplacedWithAdjustment() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("gen-replace")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");

        JsonNode first = generate(token, "2026-08", buildingId);
        long originalId = invoiceId(first);
        assertThat(auditCount("INVOICE_GENERATE", originalId)).isEqualTo(1);

        mockMvc.perform(post("/api/v1/invoices/" + originalId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"rent adjusted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        JsonNode second = generate(token, "2026-08", buildingId);
        assertThat(second.get("generated")).hasSize(1);
        long replacementId = invoiceId(second);
        assertThat(replacementId).isNotEqualTo(originalId);

        Integer invoices = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE contract_id = ?", Integer.class, Long.parseLong(contractId));
        assertThat(invoices).isEqualTo(2);

        Long adjustmentId = jdbcTemplate.queryForObject(
                "SELECT id FROM invoice_adjustment WHERE original_invoice_id = ? AND replacement_invoice_id = ?",
                Long.class, originalId, replacementId);
        assertThat(adjustmentId).isNotNull();
        assertThat(auditCount("INVOICE_ADJUSTMENT_CREATE", adjustmentId)).isEqualTo(1);

        mockMvc.perform(get("/api/v1/invoices/" + originalId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}