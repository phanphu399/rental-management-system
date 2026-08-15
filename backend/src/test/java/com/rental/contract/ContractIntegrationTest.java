package com.rental.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Phase 3 contract integration tests (approved decisions): lifecycle,
 * occupancy overlap protection (room + tenant), inclusive calendar-day model,
 * derived status, authorization (landlord/building + tenant-as-party), audit
 * and DB EXCLUDE backstop. Real PostgreSQL 16 via Testcontainers.
 */
@AutoConfigureMockMvc
@Transactional
class ContractIntegrationTest extends AbstractIntegrationTest {

    private static final String BUILDING = "{\"name\":\"Sky Tower\",\"addressLine1\":\"12 Le Loi\","
            + "\"ward\":\"Ben Nghe\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}";
    private static final String ROOM = "{\"roomCode\":\"101\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AuthService authService;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private User landlord(String email) {
        return authService.createUser(email, "Password1", Role.LANDLORD, null);
    }

    private User tenantUser(String email, long createdBy) {
        return authService.createUser(email, "Password1", Role.TENANT, createdBy);
    }

    private String tokenFor(User user) {
        return jwtService.issueAccessToken(user.getId(), user.getRole());
    }

    private String createBuilding(String token) throws Exception {
        return createBuilding(token, BUILDING);
    }

    private String createBuilding(String token, String body) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/buildings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    private String createRoom(String token, String buildingId) throws Exception {
        return createRoom(token, buildingId, ROOM);
    }

    private String createRoom(String token, String buildingId, String body) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    private String createTenant(String token, String fullName) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + fullName + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    private String createContract(String token, String roomId, String tenantId, String start, String end)
            throws Exception {
        return createContract(token, roomId, tenantId, start, end, "2500000", "2500000", "5");
    }

    private String createContract(String token, String roomId, String tenantId, String start, String end,
            String rent, String deposit, String paymentDay) throws Exception {
        return createContractBody(token, contractBody(roomId, tenantId, start, end, rent, deposit, paymentDay, true));
    }

    private String createContractBody(String token, String body) throws Exception {
        JsonNode node = objectMapper.readTree(mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return node.get("id").asText();
    }

    private String contractBody(String roomId, String tenantId, String start, String end, String rent,
            String deposit, String paymentDay, boolean lead) {
        return "{\"roomId\":" + roomId + ",\"startDate\":\"" + start + "\",\"endDate\":\"" + end + "\","
                + "\"rentAmount\":\"" + rent + "\",\"agreedDeposit\":\"" + deposit + "\","
                + "\"paymentDay\":" + paymentDay + ",\"tenants\":[{\"tenantId\":" + tenantId
                + ",\"lead\":" + lead + "}]}";
    }

    private String d(LocalDate date) {
        return date.format(DATE);
    }

    private long auditCount(String action, long entityId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }

    // ---- creation & lifecycle ----

    @Test
    void landlordCanCreateGetAndListOwnContract() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));

        mockMvc.perform(get("/api/v1/contracts/" + contractId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(Integer.parseInt(roomId)))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.rentAmount").value("2500000"))
                .andExpect(jsonPath("$.tenants[0].tenantId").value(Integer.parseInt(tenantId)))
                .andExpect(jsonPath("$.tenants[0].lead").value(true));

        mockMvc.perform(get("/api/v1/contracts?roomId=" + roomId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(Integer.parseInt(contractId)));

        assertThat(auditCount("CONTRACT_CREATE", Long.parseLong(contractId))).isEqualTo(1);
    }

    @Test
    void createRejectsEndBeforeStart() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String start = d(LocalDate.now().plusMonths(1));
        String end = d(LocalDate.now());

        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contractBody(roomId, tenantId, start, end, "2500000", "2500000", "5", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONTRACT_DATE_INVALID"));
    }

    @Test
    void createRejectsRoomOverlapButAllowsDayAfter() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(1).minusDays(1);
        String contractId = createContract(token, roomId, tenantA, d(start), d(end));

        // Overlapping second contract for the same room is rejected.
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contractBody(roomId, tenantB, d(start), d(end), "2500000", "2500000", "5", true)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_AVAILABLE"));

        // Inclusive model: the day after the end date is free (no overlap).
        String nextId = createContract(token, roomId, tenantB, d(end.plusDays(1)), d(end.plusDays(30)));
        assertThat(nextId).isNotBlank();

        // The tenant must not be double-booked; the first contract still occupies the room until its end.
        mockMvc.perform(get("/api/v1/contracts/" + contractId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void sameDayBoundaryIsRejectedAsOverlap() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(1).minusDays(1);
        createContract(token, roomId, tenantA, d(start), d(end));

        // Same-day boundary: new contract starting on the existing end date overlaps.
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contractBody(roomId, tenantB, d(end), d(end.plusDays(30)), "2500000", "2500000", "5", true)))
                .andExpect(status().isConflict());
    }

    @Test
    void createRejectsTenantDoubleBookingAcrossRooms() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingA = createBuilding(token);
        String buildingB = createBuilding(token, "{\"name\":\"Ocean View\",\"addressLine1\":\"1 Tran Hung Dao\","
                + "\"ward\":\"Pham Ngu Lao\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}");
        String roomA = createRoom(token, buildingA);
        String roomB = createRoom(token, buildingB);
        String tenantId = createTenant(token, "Nguyen Van A");

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(1).minusDays(1);
        createContract(token, roomA, tenantId, d(start), d(end));

        // The same tenant cannot hold a second, overlapping contract even in another room.
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contractBody(roomB, tenantId, d(start.plusDays(5)), d(end.plusDays(5)),
                                "2500000", "2500000", "5", true)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TENANT_CONTRACT_OVERLAP"));

        // Non-overlapping second contract for the same tenant is allowed.
        String second = createContract(token, roomB, tenantId, d(end.plusDays(1)), d(end.plusDays(30)));
        assertThat(second).isNotBlank();
    }

    @Test
    void createRequiresAtLeastOneTenant() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);

        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"startDate\":\"" + d(LocalDate.now())
                                + "\",\"endDate\":\"" + d(LocalDate.now().plusMonths(1))
                                + "\",\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\","
                                + "\"paymentDay\":5,\"tenants\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONTRACT_TENANT"));
    }

    @Test
    void createRequiresExactlyOneLeadTenant() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        String body = "{\"roomId\":" + roomId + ",\"startDate\":\"" + d(LocalDate.now()) + "\",\"endDate\":\""
                + d(LocalDate.now().plusMonths(1)) + "\",\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\","
                + "\"paymentDay\":5,\"tenants\":[{\"tenantId\":" + tenantA + ",\"lead\":true},"
                + "{\"tenantId\":" + tenantB + ",\"lead\":true}]}";
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONTRACT_TENANT"));

        String noLead = "{\"roomId\":" + roomId + ",\"startDate\":\"" + d(LocalDate.now()) + "\",\"endDate\":\""
                + d(LocalDate.now().plusMonths(1)) + "\",\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\","
                + "\"paymentDay\":5,\"tenants\":[{\"tenantId\":" + tenantA + ",\"lead\":false}]}";
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(noLead))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONTRACT_TENANT"));
    }

    @Test
    void createRejectsDuplicateTenant() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        String body = "{\"roomId\":" + roomId + ",\"startDate\":\"" + d(LocalDate.now()) + "\",\"endDate\":\""
                + d(LocalDate.now().plusMonths(1)) + "\",\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\","
                + "\"paymentDay\":5,\"tenants\":[{\"tenantId\":" + tenantA + ",\"lead\":true},"
                + "{\"tenantId\":" + tenantA + ",\"lead\":false}]}";
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DUPLICATE_CONTRACT_TENANT"));

        assertThat(tenantB).isNotBlank();
    }

    @Test
    void pastDatedContractIsAllowedAndReadsAsExpired() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId,
                d(LocalDate.now().minusDays(20)), d(LocalDate.now().minusDays(10)));

        mockMvc.perform(get("/api/v1/contracts/" + contractId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test
    void statusFilterTranslatesToDatePredicates() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomA = createRoom(token, buildingId);
        String roomB = createRoom(token, buildingId, "{\"roomCode\":\"102\",\"floor\":2,\"roomType\":\"STUDIO\","
                + "\"basePrice\":\"1500000\"}");
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        createContract(token, roomA, tenantA, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));
        createContract(token, roomB, tenantB, d(LocalDate.now().minusDays(20)), d(LocalDate.now().minusDays(10)));

        mockMvc.perform(get("/api/v1/contracts?status=ACTIVE").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/contracts?status=EXPIRED").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    // ---- editing ----

    @Test
    void landlordCanUpdateActiveContract() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));

        mockMvc.perform(put("/api/v1/contracts/" + contractId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"3000000\",\"agreedDeposit\":\"2000000\",\"paymentDay\":10,"
                                + "\"endDate\":\"" + d(LocalDate.now().plusMonths(2)) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rentAmount").value("3000000"))
                .andExpect(jsonPath("$.paymentDay").value(10));

        assertThat(auditCount("CONTRACT_UPDATE", Long.parseLong(contractId))).isEqualTo(1);
    }

    @Test
    void updateRejectsEndBeforeTodayAndBeforeStart() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));

        mockMvc.perform(put("/api/v1/contracts/" + contractId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"3000000\",\"agreedDeposit\":\"2000000\",\"paymentDay\":10,"
                                + "\"endDate\":\"" + d(LocalDate.now().minusDays(1)) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONTRACT_DATE_INVALID"));
    }

    @Test
    void updateRechecksRoomOverlap() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        String first = createContract(token, roomId, tenantA, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));
        String second = createContract(token, roomId, tenantB, d(LocalDate.now().plusMonths(1).plusDays(1)),
                d(LocalDate.now().plusMonths(2)));

        // Extending the first contract into the second contract's period must be rejected.
        mockMvc.perform(put("/api/v1/contracts/" + first)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\",\"paymentDay\":5,"
                                + "\"endDate\":\"" + d(LocalDate.now().plusMonths(1).plusDays(1)) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONTRACT_OVERLAP"));
        assertThat(second).isNotBlank();
    }

    @Test
    void updateRechecksTenantOverlap() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingA = createBuilding(token);
        String buildingB = createBuilding(token, "{\"name\":\"Ocean View\",\"addressLine1\":\"1 Tran Hung Dao\","
                + "\"ward\":\"Pham Ngu Lao\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}");
        String roomA = createRoom(token, buildingA);
        String roomB = createRoom(token, buildingB);
        String tenantId = createTenant(token, "Nguyen Van A");

        LocalDate start = LocalDate.now();
        String first = createContract(token, roomA, tenantId, d(start), d(start.plusMonths(1).minusDays(1)));
        String second = createContract(token, roomB, tenantId, d(start.plusMonths(1).plusDays(1)),
                d(start.plusMonths(2)));

        // Extending the first contract to overlap the second violates the tenant rule.
        mockMvc.perform(put("/api/v1/contracts/" + first)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\",\"paymentDay\":5,"
                                + "\"endDate\":\"" + d(start.plusMonths(1).plusDays(1)) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TENANT_CONTRACT_OVERLAP"));
        assertThat(second).isNotBlank();
    }

    @Test
    void expiredContractCannotBeEdited() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId,
                d(LocalDate.now().minusDays(20)), d(LocalDate.now().minusDays(10)));

        mockMvc.perform(put("/api/v1/contracts/" + contractId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"3000000\",\"agreedDeposit\":\"2000000\",\"paymentDay\":10,"
                                + "\"endDate\":\"" + d(LocalDate.now().plusMonths(1)) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_CONTRACT_STATUS"));
    }

    @Test
    void terminatedContractCannotBeEdited() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));
        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(LocalDate.now().plusDays(5)) + "\","
                                + "\"reason\":\"relocation\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/contracts/" + contractId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"3000000\",\"agreedDeposit\":\"2000000\",\"paymentDay\":10,"
                                + "\"endDate\":\"" + d(LocalDate.now().plusMonths(1)) + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_CONTRACT_STATUS"));
    }

    // ---- termination ----

    @Test
    void landlordCanTerminateActiveContract() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));

        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(LocalDate.now().plusDays(5)) + "\","
                                + "\"reason\":\"relocation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TERMINATED"))
                .andExpect(jsonPath("$.terminationReason").value("relocation"))
                .andExpect(jsonPath("$.terminatedDate").value(d(LocalDate.now().plusDays(5))));

        assertThat(auditCount("CONTRACT_TERMINATE", Long.parseLong(contractId))).isEqualTo(1);
    }

    @Test
    void secondTerminateIsRejected() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));
        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(LocalDate.now().plusDays(5)) + "\","
                                + "\"reason\":\"relocation\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(LocalDate.now().plusDays(6)) + "\","
                                + "\"reason\":\"second\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONTRACT_ALREADY_TERMINATED"));
    }

    @Test
    void terminationDateMustFallWithinContractPeriod() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        LocalDate start = LocalDate.now();
        String contractId = createContract(token, roomId, tenantId, d(start), d(start.plusMonths(1)));

        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(start.minusDays(1)) + "\","
                                + "\"reason\":\"before start\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONTRACT_DATE_INVALID"));

        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(start.plusMonths(1).plusDays(1)) + "\","
                                + "\"reason\":\"after end\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONTRACT_DATE_INVALID"));
    }

    @Test
    void terminationShrinksOccupancyAndRoomBecomesRentableDayAfter() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        LocalDate start = LocalDate.now();
        String terminated = createContract(token, roomId, tenantA, d(start), d(start.plusMonths(2)));
        LocalDate terminationDate = start.plusDays(7);

        mockMvc.perform(post("/api/v1/contracts/" + terminated + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(terminationDate) + "\","
                                + "\"reason\":\"relocation\"}"))
                .andExpect(status().isOk());

        // Same-day still overlaps (terminationDate is the last occupied day).
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contractBody(roomId, tenantB, d(terminationDate), d(terminationDate.plusDays(30)),
                                "2500000", "2500000", "5", true)))
                .andExpect(status().isConflict());

        // Day after termination is free.
        String next = createContract(token, roomId, tenantB, d(terminationDate.plusDays(1)),
                d(terminationDate.plusDays(30)));
        assertThat(next).isNotBlank();
    }

    @Test
    void expiredContractCannotBeTerminated() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");

        String contractId = createContract(token, roomId, tenantId,
                d(LocalDate.now().minusDays(20)), d(LocalDate.now().minusDays(10)));

        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(LocalDate.now().minusDays(15)) + "\","
                                + "\"reason\":\"relocation\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONTRACT_ALREADY_EXPIRED"));
    }

    // ---- authorization & isolation ----

    @Test
    void landlordBCannotAccessLandlordAsContract() throws Exception {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String buildingId = createBuilding(tokenA);
        String roomId = createRoom(tokenA, buildingId);
        String tenantId = createTenant(tokenA, "Nguyen Van A");
        String contractId = createContract(tokenA, roomId, tenantId, d(LocalDate.now()),
                d(LocalDate.now().plusMonths(1)));

        mockMvc.perform(get("/api/v1/contracts/" + contractId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/contracts").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void tenantCanOnlySeeContractsWhereTheyAreAParty() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomA = createRoom(token, buildingId);
        String roomB = createRoom(token, buildingId, "{\"roomCode\":\"102\",\"floor\":2,\"roomType\":\"STUDIO\","
                + "\"basePrice\":\"1500000\"}");

        JsonNode tenantNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nguyen Van A\",\"createUser\":{\"email\":\"tenant@example.com\","
                                + "\"password\":\"TenantPass1\"}}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        String tenantId = tenantNode.get("id").asText();
        User tenantUser = userRepository.findById(tenantNode.get("userId").asLong()).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        String mine = createContract(token, roomA, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));
        String otherTenant = createTenant(token, "Tran Thi B");
        String notMine = createContract(token, roomB, otherTenant, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));

        mockMvc.perform(get("/api/v1/contracts/" + mine).header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(Integer.parseInt(mine)));

        mockMvc.perform(get("/api/v1/contracts/" + notMine).header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/contracts").header("Authorization", "Bearer " + tenantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void tenantCannotCreateOrModifyContracts() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));

        JsonNode tenantNode = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Le Van C\",\"createUser\":{\"email\":\"tenant2@example.com\","
                                + "\"password\":\"TenantPass1\"}}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        User tenantUser = userRepository.findById(tenantNode.get("userId").asLong()).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contractBody(roomId, tenantId, d(LocalDate.now()),
                                d(LocalDate.now().plusMonths(1)), "2500000", "2500000", "5", true)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/contracts/" + contractId)
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rentAmount\":\"3000000\",\"agreedDeposit\":\"2000000\",\"paymentDay\":10,"
                                + "\"endDate\":\"" + d(LocalDate.now().plusMonths(1)) + "\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + d(LocalDate.now().plusDays(1)) + "\","
                                + "\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void contractNotFoundReturns404Envelope() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        mockMvc.perform(get("/api/v1/contracts/999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CONTRACT_NOT_FOUND"));
    }

    @Test
    void filtersByBuildingAndTenantAndDateRange() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingA = createBuilding(token);
        String buildingB = createBuilding(token, "{\"name\":\"Ocean View\",\"addressLine1\":\"1 Tran Hung Dao\","
                + "\"ward\":\"Pham Ngu Lao\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}");
        String roomA = createRoom(token, buildingA);
        String roomB = createRoom(token, buildingB);
        String tenantA = createTenant(token, "Nguyen Van A");
        String tenantB = createTenant(token, "Tran Thi B");

        createContract(token, roomA, tenantA, d(LocalDate.now()), d(LocalDate.now().plusMonths(1)));
        createContract(token, roomB, tenantB, d(LocalDate.now().plusMonths(2)), d(LocalDate.now().plusMonths(3)));

        mockMvc.perform(get("/api/v1/contracts?buildingId=" + buildingA).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/contracts?tenantId=" + tenantB).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/contracts?from=" + d(LocalDate.now().plusMonths(1).plusDays(1))
                        + "&to=" + d(LocalDate.now().plusMonths(3))).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/contracts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    // ---- database backstop ----

    @Test
    void databaseRejectsRoomOverlapDirectly() throws Exception {
        User landlord = landlord("landlord@example.com");
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sky Tower', '12 Le Loi', 'Ben Nghe', 'District 1', 'Ho Chi Minh')", landlord.getId());
        Long buildingId = jdbcTemplate.queryForObject(
                "SELECT id FROM building WHERE owner_id = ?", Long.class, landlord.getId());
        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '101', 1, 'BEDROOM', 2500000)", buildingId);
        Long roomId = jdbcTemplate.queryForObject(
                "SELECT id FROM room WHERE building_id = ?", Long.class, buildingId);
        jdbcTemplate.update("INSERT INTO tenant (full_name, created_by) VALUES ('Nguyen Van A', ?)", landlord.getId());
        Long tenantId = jdbcTemplate.queryForObject(
                "SELECT id FROM tenant WHERE created_by = ?", Long.class, landlord.getId());

        jdbcTemplate.update("INSERT INTO contract (room_id, start_date, end_date, rent_amount, agreed_deposit, "
                + "payment_day, created_by) VALUES (?, DATE '2026-08-01', DATE '2026-08-31', 2500000, 2500000, 5, ?)",
                roomId, landlord.getId());
        jdbcTemplate.update("INSERT INTO contract_tenant (contract_id, tenant_id, is_lead, occupied_range) "
                + "VALUES ((SELECT MAX(id) FROM contract), ?, TRUE, daterange(DATE '2026-08-01', DATE '2026-09-01'))",
                tenantId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO contract (room_id, start_date, end_date, rent_amount, agreed_deposit, payment_day, "
                        + "created_by) VALUES (?, DATE '2026-08-15', DATE '2026-09-15', 2500000, 2500000, 5, ?)",
                roomId, landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsTenantOverlapDirectly() throws Exception {
        User landlord = landlord("landlord@example.com");
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sky Tower', '12 Le Loi', 'Ben Nghe', 'District 1', 'Ho Chi Minh')", landlord.getId());
        Long buildingId = jdbcTemplate.queryForObject(
                "SELECT id FROM building WHERE owner_id = ?", Long.class, landlord.getId());
        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '101', 1, 'BEDROOM', 2500000)", buildingId);
        Long roomId = jdbcTemplate.queryForObject(
                "SELECT id FROM room WHERE building_id = ?", Long.class, buildingId);
        jdbcTemplate.update("INSERT INTO tenant (full_name, created_by) VALUES ('Nguyen Van A', ?)", landlord.getId());
        Long tenantId = jdbcTemplate.queryForObject(
                "SELECT id FROM tenant WHERE created_by = ?", Long.class, landlord.getId());

        jdbcTemplate.update("INSERT INTO contract (room_id, start_date, end_date, rent_amount, agreed_deposit, "
                + "payment_day, created_by) VALUES (?, DATE '2026-08-01', DATE '2026-08-31', 2500000, 2500000, 5, ?)",
                roomId, landlord.getId());
        Long contractA = jdbcTemplate.queryForObject("SELECT MAX(id) FROM contract", Long.class);
        jdbcTemplate.update("INSERT INTO contract_tenant (contract_id, tenant_id, is_lead, occupied_range) "
                + "VALUES (?, ?, TRUE, daterange(DATE '2026-08-01', DATE '2026-09-01'))", contractA, tenantId);

        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '102', 2, 'STUDIO', 1500000)", buildingId);
        Long roomB = jdbcTemplate.queryForObject(
                "SELECT id FROM room WHERE room_code = '102'", Long.class);
        jdbcTemplate.update("INSERT INTO contract (room_id, start_date, end_date, rent_amount, agreed_deposit, "
                + "payment_day, created_by) VALUES (?, DATE '2026-08-10', DATE '2026-09-10', 1500000, 1500000, 5, ?)",
                roomB, landlord.getId());
        Long contractB = jdbcTemplate.queryForObject("SELECT MAX(id) FROM contract", Long.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO contract_tenant (contract_id, tenant_id, is_lead, occupied_range) "
                        + "VALUES (?, ?, TRUE, daterange(DATE '2026-08-10', DATE '2026-09-11'))",
                contractB, tenantId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
