package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;
import com.rental.user.domain.User;

/**
 * Phase 5 audit coverage (spec section 23): every billing mutation writes an
 * audit_log row with the acting user, action, entity type/id, and before/after
 * snapshots. Individual actions are asserted elsewhere; this test verifies the
 * actor identity and the JSONB snapshots end-to-end. Real PostgreSQL 16 via
 * Testcontainers.
 */
@Transactional
class BillingAuditIntegrationTest extends BillingIntegrationTestBase {

    private long invoiceId(com.fasterxml.jackson.databind.JsonNode gen) {
        return gen.get("generated").get(0).get("id").asLong();
    }

    private String beforeData(String action, long entityId) {
        return jdbcTemplate.queryForObject(
                "SELECT before_data::text FROM audit_log WHERE action = ? AND entity_id = ? ORDER BY id DESC LIMIT 1",
                String.class, action, entityId);
    }

    private String afterData(String action, long entityId) {
        return jdbcTemplate.queryForObject(
                "SELECT after_data::text FROM audit_log WHERE action = ? AND entity_id = ? ORDER BY id DESC LIMIT 1",
                String.class, action, entityId);
    }

    @Test
    void billingMutationsAreAuditedWithActorAndSnapshots() throws Exception {
        User landlord = landlord(uniqueEmail("audit"));
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-AUDIT-1", "2026-08-01");
        String reading = createReading(token, elMeter, "2026-08-05", "2026-08", "100", "MANUAL");
        finalizeReading(token, elMeter, reading);
        long rateId = Long.parseLong(createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08"));

        assertThat(auditCount("UTILITY_RATE_CREATE", rateId)).isEqualTo(1);
        String rateAfter = afterData("UTILITY_RATE_CREATE", rateId);
        assertThat(rateAfter).contains("\"rate\"");
        assertThat(rateAfter).contains("\"ELECTRICITY\"");
        Integer actorOk = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = 'UTILITY_RATE_CREATE' AND entity_id = ? "
                        + "AND actor_user_id = ?", Integer.class, rateId, landlord.getId());
        assertThat(actorOk).isEqualTo(1);

        long invoiceId = invoiceId(generate(token, "2026-08", buildingId));
        assertThat(auditCount("INVOICE_GENERATE", invoiceId)).isEqualTo(1);
        String genAfter = afterData("INVOICE_GENERATE", invoiceId);
        assertThat(genAfter).contains("2850000");

        String add = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INTERNET\",\"description\":\"Internet\",\"amount\":\"150000\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long lineItemId = 0;
        for (com.fasterxml.jackson.databind.JsonNode line : objectMapper.readTree(add).get("lineItems")) {
            if ("INTERNET".equals(line.get("type").asText())) {
                lineItemId = line.get("id").asLong();
                break;
            }
        }
        assertThat(lineItemId).isNotZero();
        assertThat(auditCount("INVOICE_LINE_ITEM_CREATE", lineItemId)).isEqualTo(1);
        assertThat(afterData("INVOICE_LINE_ITEM_CREATE", lineItemId)).contains("INTERNET");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/invoices/" + invoiceId + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"billing error\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        assertThat(auditCount("INVOICE_CANCEL", invoiceId)).isEqualTo(1);
        assertThat(beforeData("INVOICE_CANCEL", invoiceId)).contains("DRAFT");
        assertThat(afterData("INVOICE_CANCEL", invoiceId)).contains("CANCELLED");
    }
}