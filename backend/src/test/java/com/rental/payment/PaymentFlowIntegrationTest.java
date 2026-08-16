package com.rental.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Phase 6 payment flow (approved decisions): contract-scoped recording, default
 * oldest-debt-first waterfall, subset waterfall (no spill), exact explicit
 * allocations, overpayment rejection, whole-VND money, payment-date rules,
 * idempotent replay + conflict, reversal restoring invoice balances, the cancel
 * guard on live allocations, ownership authorization, derived debt queries and
 * the append-only payment ledger. Real PostgreSQL 16 via Testcontainers.
 */
class PaymentFlowIntegrationTest extends PaymentIntegrationTestBase {

    private String[] setupTwoInvoices(String email, String endDate) throws Exception {
        String token = tokenFor(landlord(uniqueEmail(email)));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", endDate);
        long aug = invoiceIdOf(generate(token, "2026-08", buildingId));
        long sep = invoiceIdOf(generate(token, "2026-09", buildingId));
        issue(token, aug);
        issue(token, sep);
        return new String[] { token, buildingId, roomId, contractId, String.valueOf(aug), String.valueOf(sep) };
    }

    private String body(String contractId, String amount, String invoiceIds, String allocations) {
        return "{\"contractId\":" + contractId + ",\"amount\":\"" + amount + "\",\"method\":\"CASH\","
                + "\"paymentDate\":\"2026-08-15\"" + (invoiceIds == null ? "" : ",\"invoiceIds\":[" + invoiceIds + "]")
                + (allocations == null ? "" : ",\"allocations\":" + allocations) + "}";
    }

    private long auditRows(String action, long entityId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }

    @Test
    void defaultWaterfallAllocatesOldestFirst() throws Exception {
        String[] ids = setupTwoInvoices("pay-waterfall", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);
        long sep = Long.parseLong(ids[5]);

        JsonNode payment = recordPayment(token, body(contractId, "3000000", null, null));

        assertThat(payment.get("amount").asText()).isEqualTo("3000000");
        assertThat(payment.get("status").asText()).isEqualTo("RECORDED");
        assertThat(payment.get("allocations")).hasSize(2);
        JsonNode allocations = payment.get("allocations");
        assertThat(allocations.get(0).get("invoiceId").asLong()).isEqualTo(aug);
        assertThat(allocations.get(0).get("amount").asText()).isEqualTo("2500000");
        assertThat(allocations.get(1).get("invoiceId").asLong()).isEqualTo(sep);
        assertThat(allocations.get(1).get("amount").asText()).isEqualTo("500000");

        mockMvc.perform(get("/api/v1/invoices/" + aug).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paid").value("2500000"))
                .andExpect(jsonPath("$.outstanding").value("0"));
        mockMvc.perform(get("/api/v1/invoices/" + sep).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.paid").value("500000"))
                .andExpect(jsonPath("$.outstanding").value("2000000"));
    }

    @Test
    void subsetWaterfallRestrictsToGivenInvoicesWithoutSpill() throws Exception {
        String[] ids = setupTwoInvoices("pay-subset", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);
        long sep = Long.parseLong(ids[5]);

        JsonNode payment = recordPayment(token, body(contractId, "1000000", String.valueOf(sep), null));

        assertThat(payment.get("allocations")).hasSize(1);
        assertThat(payment.get("allocations").get(0).get("invoiceId").asLong()).isEqualTo(sep);
        assertThat(payment.get("allocations").get(0).get("amount").asText()).isEqualTo("1000000");
        mockMvc.perform(get("/api/v1/invoices/" + aug).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value("0"))
                .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    @Test
    void subsetOverpaymentDoesNotSpillAndIsRejected() throws Exception {
        String[] ids = setupTwoInvoices("pay-subover", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "3000000", String.valueOf(aug), null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_OUTSTANDING"));
    }

    @Test
    void explicitAllocationsAreRestrictedExactly() throws Exception {
        String[] ids = setupTwoInvoices("pay-explicit", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);
        long sep = Long.parseLong(ids[5]);
        String allocations = "[{\"invoiceId\":" + aug + ",\"amount\":\"1500000\"},"
                + "{\"invoiceId\":" + sep + ",\"amount\":\"1000000\"}]";

        JsonNode payment = recordPayment(token, body(contractId, "2500000", null, allocations));

        assertThat(payment.get("allocations")).hasSize(2);
        mockMvc.perform(get("/api/v1/invoices/" + aug).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value("1500000"))
                .andExpect(jsonPath("$.status").value("PARTIALLY_PAID"));
    }

    @Test
    void explicitAllocationSumMustEqualPaymentAmount() throws Exception {
        String[] ids = setupTwoInvoices("pay-sum", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);
        String allocations = "[{\"invoiceId\":" + aug + ",\"amount\":\"1500000\"}]";

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "2500000", null, allocations)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_ALLOCATION_INVALID"));
    }

    @Test
    void explicitAllocationBeyondOutstandingIsRejected() throws Exception {
        String[] ids = setupTwoInvoices("pay-allocover", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);
        String allocations = "[{\"invoiceId\":" + aug + ",\"amount\":\"3000000\"}]";

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "3000000", null, allocations)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_OUTSTANDING"));
    }

    @Test
    void overpaymentAcrossAllOutstandingIsRejected() throws Exception {
        String[] ids = setupTwoInvoices("pay-overall", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "5000001", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_OUTSTANDING"));
    }

    @Test
    void fractionalAmountAndFutureDateAreRejected() throws Exception {
        String[] ids = setupTwoInvoices("pay-valid", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contractId\":" + contractId + ",\"amount\":\"100.5\",\"method\":\"CASH\","
                                + "\"paymentDate\":\"2026-08-15\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_AMOUNT_INVALID"));

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contractId\":" + contractId + ",\"amount\":\"100000\",\"method\":\"CASH\","
                                + "\"paymentDate\":\"2999-12-31\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_DATE_INVALID"));
    }

    @Test
    void idempotentReplayReturnsStoredPaymentWithoutDoubleAllocation() throws Exception {
        String[] ids = setupTwoInvoices("pay-replay", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        String key = UUID.randomUUID().toString();

        JsonNode first = recordPayment(token, body(contractId, "1000000", null, null), key);
        long paymentId = first.get("id").asLong();

        JsonNode replay = objectMapper.readTree(mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "1000000", null, null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());

        assertThat(replay.get("id").asLong()).isEqualTo(paymentId);
        Integer payments = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment WHERE contract_id = ?", Integer.class, Long.parseLong(contractId));
        assertThat(payments).isEqualTo(1);
        Integer allocations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment_allocation WHERE payment_id = ?", Integer.class, paymentId);
        assertThat(allocations).isEqualTo(1);
        assertThat(auditRows("PAYMENT_CREATE", paymentId)).isEqualTo(1);
    }

    @Test
    void idempotencyKeyReusedWithDifferentPayloadConflicts() throws Exception {
        String[] ids = setupTwoInvoices("pay-conflict", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        String key = UUID.randomUUID().toString();

        recordPayment(token, body(contractId, "1000000", null, null), key);
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "2000000", null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_IDEMPOTENCY_CONFLICT"));
    }

    @Test
    void malformedIdempotencyKeyIsRejected() throws Exception {
        String[] ids = setupTwoInvoices("pay-badkey", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", "not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "1000000", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_INVALID"));
    }

    @Test
    void reversalRestoresInvoiceBalancesAndIsAudited() throws Exception {
        String[] ids = setupTwoInvoices("pay-reverse", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);

        JsonNode payment = recordPayment(token, body(contractId, "2500000", null, null));
        long paymentId = payment.get("id").asLong();
        mockMvc.perform(get("/api/v1/invoices/" + aug).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        JsonNode reversed = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/payments/" + paymentId + "/reverse")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"duplicate entry\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(reversed.get("status").asText()).isEqualTo("REVERSED");
        assertThat(reversed.get("reversalReason").asText()).isEqualTo("duplicate entry");
        assertThat(auditRows("PAYMENT_REVERSE", paymentId)).isEqualTo(1);

        mockMvc.perform(get("/api/v1/invoices/" + aug).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andExpect(jsonPath("$.paid").value("0"))
                .andExpect(jsonPath("$.outstanding").value("2500000"));

        // Allocations are preserved as an append-only ledger, even after reversal.
        Integer allocations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment_allocation WHERE payment_id = ?", Integer.class, paymentId);
        assertThat(allocations).isEqualTo(1);

        // Reversing again or without a reason fails.
        mockMvc.perform(post("/api/v1/payments/" + paymentId + "/reverse")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"again\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_ALREADY_REVERSED"));
        JsonNode second = recordPayment(token, body(contractId, "1000000", null, null));
        // Blank reason is rejected by bean validation before the service backstop.
        mockMvc.perform(post("/api/v1/payments/" + second.get("id").asLong() + "/reverse")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void cancelledInvoiceCannotReceivePayment() throws Exception {
        String[] ids = setupTwoInvoices("pay-cancelled", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);
        long sep = Long.parseLong(ids[5]);

        mockMvc.perform(post("/api/v1/invoices/" + aug + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"tenant dispute\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "1000000", String.valueOf(aug), null)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVOICE_CANCELLED"));

        // Default waterfall ignores the cancelled invoice and allocates to the payable one.
        JsonNode payment = recordPayment(token, body(contractId, "1000000", null, null));
        assertThat(payment.get("allocations").get(0).get("invoiceId").asLong()).isEqualTo(sep);
    }

    @Test
    void draftInvoiceCannotReceivePayment() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("pay-draft")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        long invoiceId = invoiceIdOf(generate(token, "2026-08", buildingId));

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "1000000", String.valueOf(invoiceId), null)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVOICE_NOT_PAYABLE"));
    }

    @Test
    void invoiceWithLiveAllocationsCannotBeCancelled() throws Exception {
        String[] ids = setupTwoInvoices("pay-cancelguard", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);

        recordPayment(token, body(contractId, "1000000", null, null));
        mockMvc.perform(post("/api/v1/invoices/" + aug + "/cancel")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"dispute\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVOICE_HAS_ALLOCATIONS"));
    }

    @Test
    void landlordCannotPayAnotherLandlordsContract() throws Exception {
        String[] ids = setupTwoInvoices("pay-owner", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];

        String otherToken = tokenFor(landlord(uniqueEmail("pay-owner-other")));
        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "1000000", null, null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void tenantCanReadOwnPaymentsButCannotRecordOrReverse() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("pay-tenant")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantEmail = uniqueEmail("pay-tenant-user");
        // The tenant-with-user must be the contract party so the linked user can read it.
        JsonNode tenant = createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        String contractId = createContract(token, roomId, tenant.get("id").asText(), "2026-08-01", "2026-08-31");
        long invoiceId = invoiceIdOf(generate(token, "2026-08", buildingId));
        issue(token, invoiceId);

        JsonNode payment = recordPayment(token, body(contractId, "1000000", null, null));
        long paymentId = payment.get("id").asLong();

        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());

        mockMvc.perform(get("/api/v1/payments/" + paymentId).header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paymentId));
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId + "/payments").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(post("/api/v1/payments")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(contractId, "1000000", null, null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/payments/" + paymentId + "/reverse")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"no\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void debtQueriesReturnDerivedOutstandingAndOverdue() throws Exception {
        String[] ids = setupTwoInvoices("pay-debt", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long aug = Long.parseLong(ids[4]);

        recordPayment(token, body(contractId, "1000000", null, null));

        mockMvc.perform(get("/api/v1/debt/contracts/" + contractId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOutstanding").value("4000000"))
                .andExpect(jsonPath("$.overdueAmount").value("0"))
                .andExpect(jsonPath("$.invoices", hasSize(2)));

        // Force an overdue state by backdating the due date (after issue date,
        // before today) and re-reading.
        jdbcTemplate.update("UPDATE invoice SET due_date = DATE '2026-08-05' WHERE id = ?", aug);
        mockMvc.perform(get("/api/v1/debt/contracts/" + contractId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueAmount").value("1500000"));

        mockMvc.perform(get("/api/v1/debt").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void invoicePaymentsAndContractPaymentsListLedger() throws Exception {
        String[] ids = setupTwoInvoices("pay-ledger", "2026-10-31");
        String token = ids[0];
        String contractId = ids[3];
        long sep = Long.parseLong(ids[5]);

        JsonNode first = recordPayment(token, body(contractId, "1000000", String.valueOf(sep), null));
        long firstId = first.get("id").asLong();
        JsonNode second = recordPayment(token, body(contractId, "500000", String.valueOf(sep), null));

        mockMvc.perform(get("/api/v1/invoices/" + sep + "/payments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(second.get("id").asLong()))
                .andExpect(jsonPath("$[1].id").value(firstId));
        mockMvc.perform(get("/api/v1/contracts/" + contractId + "/payments")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }
}