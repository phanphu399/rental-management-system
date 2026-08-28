package com.rental.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.rental.payment.PaymentIntegrationTestBase;
import com.rental.user.domain.User;

/**
 * Phase 7 maintenance integration tests (approved decisions 3/4/5/11/13/14;
 * spec section 13/19). Covers the strict workflow, authorization isolation,
 * cancellation rules, cost/charge validation, charge_to_tenant billing (both
 * the completion-time reconcile on an existing DRAFT invoice and the
 * generation-time composer path), exactly-once under regeneration, and the
 * in-app notification triggers. Real PostgreSQL 16 via Testcontainers.
 */
class MaintenanceFlowIntegrationTest extends PaymentIntegrationTestBase {

    private record Setup(String token, long landlordId, String buildingId, String roomId, String tenantId,
            String contractId, String tenantToken) {
    }

    private Setup setup(String prefix) throws Exception {
        User landlord = landlord(uniqueEmail(prefix));
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantEmail = uniqueEmail(prefix + "-user");
        JsonNode tenant = createTenantWithUser(token, "Nguyen Van A", tenantEmail);
        String tenantId = tenant.get("id").asText();
        String contractId = createContract(token, roomId, tenantId, first(), last());
        String tenantToken = tokenFor(userRepository.findByEmail(tenantEmail).orElseThrow());
        return new Setup(token, landlord.getId(), buildingId, roomId, tenantId, contractId, tenantToken);
    }

    private String month() {
        return YearMonth.now().toString();
    }

    private String first() {
        return YearMonth.now().atDay(1).toString();
    }

    private String last() {
        return YearMonth.now().atEndOfMonth().toString();
    }

    private JsonNode createMaintenance(String token, String roomId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/maintenance")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId
                                + ",\"category\":\"PLUMBING\",\"priority\":\"HIGH\",\"description\":\"Leaking pipe\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode transition(String token, String id, String action) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/maintenance/" + id + "/" + action)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode complete(String token, String id, String body) throws Exception {
        return objectMapper.readTree(mockMvc.perform(post("/api/v1/maintenance/" + id + "/complete")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void tenantSubmitsLandlordCompletesAndChargesTenant() throws Exception {
        Setup s = setup("maint-flow");
        JsonNode created = createMaintenance(s.tenantToken(), s.roomId());
        assertThat(created.get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(created.get("submittedByTenantId").asText()).isEqualTo(s.tenantId());

        mockMvc.perform(get("/api/v1/maintenance").header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)));
        mockMvc.perform(get("/api/v1/maintenance").header("Authorization", "Bearer " + s.tenantToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)));

        JsonNode assigned = transition(s.token(), created.get("id").asText(), "assign");
        assertThat(assigned.get("status").asText()).isEqualTo("ASSIGNED");
        assertThat(assigned.get("assignedTo").asLong()).isEqualTo(s.landlordId());

        JsonNode started = transition(s.token(), created.get("id").asText(), "start");
        assertThat(started.get("status").asText()).isEqualTo("IN_PROGRESS");

        JsonNode done = complete(s.token(), created.get("id").asText(),
                "{\"cost\":\"500000\",\"chargeToTenant\":true}");
        assertThat(done.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(done.get("cost").asText()).isEqualTo("500000");
        assertThat(done.get("chargeToTenant").asBoolean()).isTrue();
        assertThat(done.get("resolvedAt").asText()).isNotBlank();

        assertThat(auditRows("MAINTENANCE_CREATE", created.get("id").asLong())).isEqualTo(1);
        assertThat(auditRows("MAINTENANCE_ASSIGN", created.get("id").asLong())).isEqualTo(1);
        assertThat(auditRows("MAINTENANCE_START", created.get("id").asLong())).isEqualTo(1);
        assertThat(auditRows("MAINTENANCE_COMPLETE", created.get("id").asLong())).isEqualTo(1);

        long invoiceId = invoiceIdOf(generate(s.token(), month(), s.buildingId()));
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems", hasSize(2)))
                .andExpect(jsonPath("$.lineItems[1].type").value("OTHER"))
                .andExpect(jsonPath("$.lineItems[1].amount").value("500000"))
                .andExpect(jsonPath("$.lineItems[1].sourceMaintenanceRequestId").value(created.get("id").asLong()));

        issue(s.token(), invoiceId);
        recordPayment(s.token(), "{\"contractId\":" + s.contractId() + ",\"amount\":\"500000\",\"method\":\"CASH\","
                + "\"paymentDate\":\"" + first() + "\"}");

        mockMvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + s.tenantToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'MAINTENANCE_STATUS')]", hasSize(3)))
                .andExpect(jsonPath("$.content[?(@.type == 'INVOICE_ISSUED')]", hasSize(1)))
                .andExpect(jsonPath("$.content[?(@.type == 'PAYMENT_RECEIVED')]", hasSize(1)));
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + s.tenantToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(5));
        mockMvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'MAINTENANCE_STATUS')]", hasSize(1)));
    }

    @Test
    void completionReconcilesExistingDraftInvoiceAndRegenerationNeverDuplicates() throws Exception {
        Setup s = setup("maint-reconcile");
        long invoiceId = invoiceIdOf(generate(s.token(), month(), s.buildingId()));
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems", hasSize(1)));

        JsonNode created = createMaintenance(s.tenantToken(), s.roomId());
        transition(s.token(), created.get("id").asText(), "assign");
        transition(s.token(), created.get("id").asText(), "start");
        complete(s.token(), created.get("id").asText(), "{\"cost\":\"500000\",\"chargeToTenant\":true}");

        mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems", hasSize(2)))
                .andExpect(jsonPath("$.lineItems[1].type").value("OTHER"))
                .andExpect(jsonPath("$.lineItems[1].amount").value("500000"))
                .andExpect(jsonPath("$.lineItems[1].sourceMaintenanceRequestId").value(created.get("id").asLong()))
                .andExpect(jsonPath("$.total").value("3000000"));

        mockMvc.perform(post("/api/v1/invoices/" + invoiceId + "/regenerate")
                        .header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/invoices/" + invoiceId).header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems", hasSize(2)))
                .andExpect(jsonPath("$.total").value("3000000"));
        assertThat(lineCountByMaintenance(invoiceId, created.get("id").asLong())).isEqualTo(1);
    }

    @Test
    void invalidTransitionsAndTerminalStatesAreRejected() throws Exception {
        Setup s = setup("maint-invalid");
        JsonNode created = createMaintenance(s.tenantToken(), s.roomId());
        String id = created.get("id").asText();

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/start")
                        .header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_STATUS_TRANSITION_INVALID"));

        transition(s.token(), id, "assign");
        mockMvc.perform(post("/api/v1/maintenance/" + id + "/assign")
                        .header("Authorization", "Bearer " + s.token()))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/reject")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_REASON_REQUIRED"));

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/reject")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"No spare parts\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/cancel")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"too late\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_REQUEST_ALREADY_RESOLVED"));
    }

    @Test
    void authorizationAndCancellationAreScoped() throws Exception {
        Setup s = setup("maint-authz");
        String otherToken = tokenFor(landlord(uniqueEmail("maint-other")));
        String otherBuilding = createBuilding(otherToken);
        String otherRoom = createRoom(otherToken, otherBuilding);

        JsonNode created = createMaintenance(s.token(), s.roomId());
        String id = created.get("id").asText();

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/assign")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/maintenance")
                        .header("Authorization", "Bearer " + s.tenantToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + otherRoom
                                + ",\"category\":\"PLUMBING\",\"priority\":\"LOW\",\"description\":\"not mine\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/cancel")
                        .header("Authorization", "Bearer " + s.tenantToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"not mine to cancel\"}"))
                .andExpect(status().isForbidden());

        JsonNode own = createMaintenance(s.tenantToken(), s.roomId());
        mockMvc.perform(post("/api/v1/maintenance/" + own.get("id").asText() + "/cancel")
                        .header("Authorization", "Bearer " + s.tenantToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Fixed myself\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.statusReason").value("Fixed myself"));

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/cancel")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Duplicate request\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void completionValidatesCostAndCharge() throws Exception {
        Setup s = setup("maint-cost");
        JsonNode created = createMaintenance(s.token(), s.roomId());
        String id = created.get("id").asText();
        transition(s.token(), id, "assign");
        transition(s.token(), id, "start");

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/complete")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chargeToTenant\":true}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_CHARGE_INVALID"));

        mockMvc.perform(post("/api/v1/maintenance/" + id + "/complete")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cost\":\"500.5\",\"chargeToTenant\":true}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MAINTENANCE_COST_INVALID"));

        JsonNode done = complete(s.token(), id, "{}");
        assertThat(done.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(done.get("cost").isNull()).isTrue();
        assertThat(done.get("chargeToTenant").asBoolean()).isFalse();
    }

    @Test
    void landlordCannotAttributeRequestToUnrelatedTenant() throws Exception {
        Setup s = setup("maint-attrib");
        String strangerTenantId = createTenant(s.token(), "Stranger Tenant");

        mockMvc.perform(post("/api/v1/maintenance")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + s.roomId()
                                + ",\"category\":\"PLUMBING\",\"priority\":\"LOW\",\"description\":\"Leak\""
                                + ",\"submittedByTenantId\":" + strangerTenantId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TENANT_NOT_IN_CONTRACT"));

        JsonNode attributed = objectMapper.readTree(mockMvc.perform(post("/api/v1/maintenance")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + s.roomId()
                                + ",\"category\":\"PLUMBING\",\"priority\":\"LOW\",\"description\":\"Leak\""
                                + ",\"submittedByTenantId\":" + s.tenantId() + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(attributed.get("submittedByTenantId").asText()).isEqualTo(s.tenantId());
    }

    @Test
    void tenantCannotSubmitMaintenanceAfterContractEnded() throws Exception {
        Setup s = setup("maint-ended");

        mockMvc.perform(post("/api/v1/contracts/" + s.contractId() + "/terminate")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + first() + "\",\"reason\":\"relocation\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/maintenance")
                        .header("Authorization", "Bearer " + s.tenantToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + s.roomId()
                                + ",\"category\":\"PLUMBING\",\"priority\":\"HIGH\",\"description\":\"Leaking pipe\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NO_ACTIVE_CONTRACT"));
    }

    @Test
    void landlordStillManagesMaintenanceWhenContractHasEnded() throws Exception {
        Setup s = setup("maint-owner-ended");

        mockMvc.perform(post("/api/v1/contracts/" + s.contractId() + "/terminate")
                        .header("Authorization", "Bearer " + s.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + first() + "\",\"reason\":\"relocation\"}"))
                .andExpect(status().isOk());

        JsonNode created = createMaintenance(s.token(), s.roomId());
        assertThat(created.get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(created.get("submittedByTenantId").isNull()).isTrue();
    }

    private long auditRows(String action, long entityId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }

    private long lineCountByMaintenance(long invoiceId, long requestId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line_item WHERE invoice_id = ? AND source_maintenance_request_id = ?",
                Long.class, invoiceId, requestId);
    }
}