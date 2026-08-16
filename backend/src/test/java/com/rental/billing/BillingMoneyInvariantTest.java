package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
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
 * Phase 5 money invariants: every money field is serialized as a JSON string
 * (never a float), subtotal equals the sum of raw amounts, and total equals the
 * sum of rounded amounts -- verified from both the API and the database. Real
 * PostgreSQL 16 via Testcontainers.
 */
@Transactional
class BillingMoneyInvariantTest extends BillingIntegrationTestBase {

    @Test
    void moneyIsDecimalStringAndTotalsAreLineSums() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("money")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        createContract(token, roomId, tenantId, "2026-08-10", "2026-08-20", "2500000", "2500000", 5);
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-MONEY-1", "2026-08-01");
        String reading = createReading(token, elMeter, "2026-08-15", "2026-08", "100", "MANUAL");
        finalizeReading(token, elMeter, reading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");

        JsonNode gen = generate(token, "2026-08", buildingId);
        long invoiceId = gen.get("generated").get(0).get("id").asLong();

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/line-items")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INTERNET\",\"description\":\"Internet\",\"amount\":\"150499\"}"))
                .andExpect(status().isCreated());

        String body = mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").isString())
                .andExpect(jsonPath("$.total").isString())
                .andExpect(jsonPath("$.lineItems[0].quantity").isString())
                .andExpect(jsonPath("$.lineItems[0].unitPrice").isString())
                .andExpect(jsonPath("$.lineItems[0].rawAmount").isString())
                .andExpect(jsonPath("$.lineItems[0].amount").isString())
                .andReturn().getResponse().getContentAsString();
        JsonNode invoice = objectMapper.readTree(body);

        BigDecimal sumRaw = BigDecimal.ZERO;
        BigDecimal sumAmount = BigDecimal.ZERO;
        for (JsonNode line : invoice.get("lineItems")) {
            sumRaw = sumRaw.add(new BigDecimal(line.get("rawAmount").asText()));
            sumAmount = sumAmount.add(new BigDecimal(line.get("amount").asText()));
        }
        assertThat(new BigDecimal(invoice.get("subtotal").asText())).isEqualByComparingTo(sumRaw);
        assertThat(new BigDecimal(invoice.get("total").asText())).isEqualByComparingTo(sumAmount);

        // The fractional rent raw amount must survive the JSON round-trip exactly.
        assertThat(invoice.get("lineItems").get(0).get("type").asText()).isEqualTo("RENT");
        assertThat(invoice.get("lineItems").get(0).get("rawAmount").asText()).isEqualTo("887096.774194");
        assertThat(invoice.get("lineItems").get(0).get("amount").asText()).isEqualTo("887000");

        // DB agreement: invoice totals == SUM over line items. Flush the
        // persistence context first so the raw JDBC reads see JPA's pending
        // inserts/updates on the same connection.
        entityManager.flush();
        BigDecimal dbSubtotal = jdbcTemplate.queryForObject(
                "SELECT subtotal FROM invoice WHERE id = ?", BigDecimal.class, invoiceId);
        BigDecimal dbTotal = jdbcTemplate.queryForObject(
                "SELECT total FROM invoice WHERE id = ?", BigDecimal.class, invoiceId);
        BigDecimal dbSumRaw = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(raw_amount), 0) FROM invoice_line_item WHERE invoice_id = ?",
                BigDecimal.class, invoiceId);
        BigDecimal dbSumAmount = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM invoice_line_item WHERE invoice_id = ?",
                BigDecimal.class, invoiceId);
        assertThat(dbSubtotal).isEqualByComparingTo(dbSumRaw);
        assertThat(dbTotal).isEqualByComparingTo(dbSumAmount);

        // No line exceeds the 14,2 column precision silently.
        assertThat(dbSumRaw).isEqualByComparingTo(sumRaw);
        assertThat(dbSumAmount).isEqualByComparingTo(sumAmount);
    }

    @Test
    void zeroUtilityConsumptionIsBilledAtZeroNotSkipped() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("money-zero")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-ZERO-1", "2026-08-01");
        String reading = createReading(token, elMeter, "2026-08-05", "2026-08", "0", "MANUAL");
        finalizeReading(token, elMeter, reading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");

        JsonNode gen = generate(token, "2026-08", buildingId);
        long invoiceId = gen.get("generated").get(0).get("id").asLong();

        mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems[1].type").value("ELECTRICITY"))
                .andExpect(jsonPath("$.lineItems[1].quantity").value("0"))
                .andExpect(jsonPath("$.lineItems[1].amount").value("0"))
                .andExpect(jsonPath("$.total").value("2500000"));
    }
}