package com.rental.payment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import com.rental.billing.BillingIntegrationTestBase;

/**
 * Shared helpers for Phase 6 payment integration tests (real PostgreSQL 16 via
 * Testcontainers). Deliberately NOT @Transactional here; subclasses opt into
 * transactional rollback where it is safe.
 */
public abstract class PaymentIntegrationTestBase extends BillingIntegrationTestBase {

    protected long invoiceIdOf(JsonNode gen) {
        return gen.get("generated").get(0).get("id").asLong();
    }

    protected void issue(String token, long invoiceId) throws Exception {
        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/issue")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    protected JsonNode recordPayment(String token, String body) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected JsonNode recordPayment(String token, String body, String idempotencyKey) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }
}