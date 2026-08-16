package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 5 invoice lifecycle (decisions 11/14): DRAFT manual-line add/update/
 * delete, manual types restricted to INTERNET/OTHER, regeneration recomputes
 * auto lines while keeping manual lines, ISSUED invoices are immutable, and
 * cancellation requires a reason and is allowed once. Real PostgreSQL 16 via
 * Testcontainers.
 */
@Transactional
class InvoiceLifecycleIntegrationTest extends BillingIntegrationTestBase {

    private long invoiceId(JsonNode gen) {
        return gen.get("generated").get(0).get("id").asLong();
    }

    private String setupInvoice(String email) throws Exception {
        String token = tokenFor(landlord(uniqueEmail(email)));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        long invoiceId = invoiceId(generate(token, "2026-08", buildingId));
        return token + "|" + invoiceId;
    }

    private String[] parts(String key) {
        return key.split("\\|");
    }

    @Test
    void manualLineAddUpdateDeleteRecalculatesTotals() throws Exception {
        String key = setupInvoice("lifecycle-lines");
        String token = parts(key)[0];
        long invoiceId = Long.parseLong(parts(key)[1]);

        String add = mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INTERNET\",\"description\":\"Internet 100M\",\"amount\":\"150499\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lineItems", hasSize(2)))
                .andExpect(jsonPath("$.lineItems[1].type").value("INTERNET"))
                .andExpect(jsonPath("$.lineItems[1].rawAmount").value("150499"))
                .andExpect(jsonPath("$.lineItems[1].amount").value("150000"))
                .andExpect(jsonPath("$.subtotal").value("2650499"))
                .andExpect(jsonPath("$.total").value("2650000"))
                .andReturn().getResponse().getContentAsString();
        long lineItemId = objectMapper.readTree(add).get("lineItems").get(1).get("id").asLong();
        assertThat(auditCount("INVOICE_LINE_ITEM_CREATE", lineItemId)).isEqualTo(1);

        mockMvc.perform(put("/api/v1/invoices/" + invoiceId + "/line-items/" + lineItemId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Internet upgrade\",\"amount\":\"200999\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems[1].description").value("Internet upgrade"))
                .andExpect(jsonPath("$.lineItems[1].rawAmount").value("200999"))
                .andExpect(jsonPath("$.lineItems[1].amount").value("201000"))
                .andExpect(jsonPath("$.subtotal").value("2700999"))
                .andExpect(jsonPath("$.total").value("2701000"));
        assertThat(auditCount("INVOICE_LINE_ITEM_UPDATE", lineItemId)).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/invoices/" + invoiceId + "/line-items/" + lineItemId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems", hasSize(1)))
                .andExpect(jsonPath("$.subtotal").value("2500000"))
                .andExpect(jsonPath("$.total").value("2500000"));
        assertThat(auditCount("INVOICE_LINE_ITEM_DELETE", lineItemId)).isEqualTo(1);
    }

    @Test
    void manualTypeRestrictedToInternetOrOther() throws Exception {
        String key = setupInvoice("lifecycle-types");
        String token = parts(key)[0];
        long invoiceId = Long.parseLong(parts(key)[1]);

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ELECTRICITY\",\"description\":\"tamper\",\"amount\":\"100000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVOICE_LINE_ITEM_INVALID"));
        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"RENT\",\"description\":\"tamper\",\"amount\":\"100000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVOICE_LINE_ITEM_INVALID"));
    }

    @Test
    void autoGeneratedLinesAreNotEditable() throws Exception {
        String key = setupInvoice("lifecycle-auto");
        String token = parts(key)[0];
        long invoiceId = Long.parseLong(parts(key)[1]);
        long rentLineId = invoiceRentLineId(token, invoiceId);

        mockMvc.perform(put("/api/v1/invoices/" + invoiceId + "/line-items/" + rentLineId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"tamper\",\"amount\":\"1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVOICE_LINE_ITEM_INVALID"));
        mockMvc.perform(delete("/api/v1/invoices/" + invoiceId + "/line-items/" + rentLineId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVOICE_LINE_ITEM_INVALID"));
    }

    @Test
    void regenerateKeepsManualLinesAndRecomputesAutoLines() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("lifecycle-regenerate")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-REGEN-1", "2026-08-01");
        String reading = createReading(token, elMeter, "2026-08-05", "2026-08", "100", "MANUAL");
        finalizeReading(token, elMeter, reading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");
        long invoiceId = invoiceId(generate(token, "2026-08", buildingId));

        // Add a manual INTERNET line that must survive regeneration.
        String add = mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INTERNET\",\"description\":\"Internet 100M\",\"amount\":\"100000\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode added = objectMapper.readTree(add);
        long internetId = 0;
        for (JsonNode line : added.get("lineItems")) {
            if ("INTERNET".equals(line.get("type").asText())) {
                internetId = line.get("id").asLong();
                break;
            }
        }
        assertThat(internetId).isNotZero();

        // Correct the electricity reading 100 -> 600 so regeneration sees 600 kWh.
        mockMvc.perform(post("/api/v1/meters/" + elMeter + "/readings/" + reading + "/correct")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedValue\":\"600\",\"reason\":\"transcription error\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/regenerate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems", hasSize(3)))
                .andExpect(jsonPath("$.lineItems[0].type").value("INTERNET"))
                .andExpect(jsonPath("$.lineItems[0].amount").value("100000"))
                .andExpect(jsonPath("$.lineItems[1].type").value("RENT"))
                .andExpect(jsonPath("$.lineItems[2].type").value("ELECTRICITY"))
                .andExpect(jsonPath("$.lineItems[2].quantity").value("600"))
                .andExpect(jsonPath("$.lineItems[2].rawAmount").value("2100000"))
                .andExpect(jsonPath("$.subtotal").value("4700000"))
                .andExpect(jsonPath("$.total").value("4700000"));
        assertThat(auditCount("INVOICE_REGENERATE", invoiceId)).isEqualTo(1);

        // Manual INTERNET line still present with its original id.
        JsonNode invoice = objectMapper.readTree(mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .get("/api/v1/invoices/" + invoiceId)
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        JsonNode internet = null;
        for (JsonNode line : invoice.get("lineItems")) {
            if (line.get("id").asLong() == internetId) {
                internet = line;
                break;
            }
        }
        assertThat(internet).isNotNull();
        assertThat(internet.get("type").asText()).isEqualTo("INTERNET");
        assertThat(internet.get("amount").asText()).isEqualTo("100000");
    }

    @Test
    void issueMakesInvoiceImmutableAndSetsFinalizedAt() throws Exception {
        String key = setupInvoice("lifecycle-issue");
        String token = parts(key)[0];
        long invoiceId = Long.parseLong(parts(key)[1]);

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/issue")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andExpect(jsonPath("$.finalizedAt").isNotEmpty())
                .andExpect(jsonPath("$.dueDate").value("2026-09-05"));
        assertThat(auditCount("INVOICE_ISSUE", invoiceId)).isEqualTo(1);

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INTERNET\",\"description\":\"late\",\"amount\":\"100000\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVOICE_NOT_EDITABLE"));
        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/regenerate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVOICE_NOT_EDITABLE"));
    }

    @Test
    void cancelRequiresReasonAndIsAllowedOnce() throws Exception {
        String key = setupInvoice("lifecycle-cancel");
        String token = parts(key)[0];
        long invoiceId = Long.parseLong(parts(key)[1]);

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"tenant moved out\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("tenant moved out"));
        assertThat(auditCount("INVOICE_CANCEL", invoiceId)).isEqualTo(1);

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"again\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVOICE_CANCEL_NOT_ALLOWED"));
    }

    private long invoiceRentLineId(String token, long invoiceId) throws Exception {
        JsonNode invoice = objectMapper.readTree(mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .get("/api/v1/invoices/" + invoiceId)
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return invoice.get("lineItems").get(0).get("id").asLong();
    }
}