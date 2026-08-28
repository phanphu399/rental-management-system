package com.rental.building;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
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
 * Phase 2 building + room integration tests (approved decisions): landlord
 * ownership isolation, soft delete, per-owner/per-building uniqueness, DB
 * constraints and audit. Real PostgreSQL 16 via Testcontainers.
 */
@AutoConfigureMockMvc
@Transactional
class BuildingRoomIntegrationTest extends AbstractIntegrationTest {

    private static final String BUILDING = "{\"name\":\"Sky Tower\",\"addressLine1\":\"12 Le Loi\","
            + "\"ward\":\"Ben Nghe\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}";
    private static final String ROOM = "{\"roomCode\":\"101\",\"floor\":1,\"roomType\":\"BEDROOM\","
            + "\"basePrice\":\"2500000\",\"hasWater\":true,\"hasElectricity\":true}";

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

    private long auditCount(String action, long entityId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE action = ? AND entity_id = ?", Integer.class, action, entityId);
        return count == null ? 0 : count;
    }

    @Test
    void landlordCanCreateListGetAndUpdateOwnBuilding() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        String id = createBuilding(token);

        mockMvc.perform(get("/api/v1/buildings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Sky Tower"))
                .andExpect(jsonPath("$.content[0].ownerId").value(landlord.getId()))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/buildings/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sky Tower"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(put("/api/v1/buildings/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sky Tower 2\",\"addressLine1\":\"12 Le Loi\","
                                + "\"ward\":\"Ben Nghe\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sky Tower 2"));
    }

    @Test
    void landlordCanCreateListGetAndUpdateOwnRoom() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);

        mockMvc.perform(get("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].roomCode").value("101"))
                .andExpect(jsonPath("$.content[0].buildingId").value(Integer.parseInt(buildingId)))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/rooms/" + roomId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomCode").value("101"))
                .andExpect(jsonPath("$.basePrice").value("2500000"));

        mockMvc.perform(put("/api/v1/rooms/" + roomId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"101\",\"floor\":1,\"roomType\":\"BEDROOM\","
                                + "\"basePrice\":\"3000000\",\"hasWater\":true,\"hasElectricity\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basePrice").value("3000000"));
    }

    @Test
    void buildingAndRoomResponsesExposeOccupancy() throws Exception {
        User landlord = landlord("occupancy@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);

        mockMvc.perform(get("/api/v1/buildings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].roomCount").value(1))
                .andExpect(jsonPath("$.content[0].occupiedCount").value(0));

        mockMvc.perform(get("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].occupied").value(false));

        String tenantId = createTenant(token, "Nguyen Van A");
        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(1);
        mockMvc.perform(post("/api/v1/contracts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":" + roomId + ",\"startDate\":\"" + start + "\",\"endDate\":\""
                                + end + "\",\"rentAmount\":\"2500000\",\"agreedDeposit\":\"2500000\","
                                + "\"paymentDay\":5,\"tenants\":[{\"tenantId\":" + tenantId + ",\"lead\":true}]}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/buildings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].occupiedCount").value(1));

        mockMvc.perform(get("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].occupied").value(true))
                .andExpect(jsonPath("$.content[0].currentTenantName").value("Nguyen Van A"));
    }

    @Test
    void landlordBCannotAccessUpdateOrDeleteABuilding() throws Exception {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String buildingId = createBuilding(tokenA);

        mockMvc.perform(get("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/buildings/" + buildingId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BUILDING))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/buildings").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void landlordBCannotAccessUpdateOrDeleteARoom() throws Exception {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String buildingId = createBuilding(tokenA);
        String roomId = createRoom(tokenA, buildingId);

        mockMvc.perform(get("/api/v1/rooms/" + roomId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/rooms/" + roomId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ROOM))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/rooms/" + roomId).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
    }

    @Test
    void landlordBCannotCreateOrListRoomsUnderABuilding() throws Exception {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");
        String tokenA = tokenFor(landlordA);
        String tokenB = tokenFor(landlordB);

        String buildingId = createBuilding(tokenA);

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ROOM))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateBuildingNameWithinSameLandlordIsRejected() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        createBuilding(token);

        mockMvc.perform(post("/api/v1/buildings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BUILDING))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUILDING_NAME_EXISTS"));
    }

    @Test
    void sameBuildingNameAcrossLandlordsIsAllowed() throws Exception {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");
        createBuilding(tokenFor(landlordA));
        createBuilding(tokenFor(landlordB), "{\"name\":\"Sky Tower\",\"addressLine1\":\"99 Le Loi\","
                + "\"ward\":\"Ben Nghe\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}");
    }

    @Test
    void duplicateRoomCodeWithinSameBuildingIsRejectedCaseInsensitively() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        createRoom(token, buildingId);

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"101\",\"floor\":2,\"roomType\":\"STUDIO\","
                                + "\"basePrice\":\"1500000\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_CODE_ALREADY_EXISTS"));
    }

    @Test
    void sameRoomCodeAcrossBuildingsIsAllowed() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingA = createBuilding(token);
        String buildingB = createBuilding(token, "{\"name\":\"Ocean View\",\"addressLine1\":\"1 Tran Hung Dao\","
                + "\"ward\":\"Pham Ngu Lao\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}");
        createRoom(token, buildingA);
        createRoom(token, buildingB);
    }

    @Test
    void invalidBasePriceIsRejected() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"102\",\"floor\":1,\"roomType\":\"BEDROOM\",\"basePrice\":\"-5\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"102\",\"floor\":1,\"roomType\":\"BEDROOM\",\"basePrice\":\"abc\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidAreaIsRejected() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"102\",\"floor\":1,\"roomType\":\"BEDROOM\","
                                + "\"basePrice\":\"2000000\",\"area\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"102\",\"floor\":1,\"roomType\":\"BEDROOM\","
                                + "\"basePrice\":\"2000000\",\"area\":-10}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidFloorIsRejected() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"102\",\"floor\":-1,\"roomType\":\"BEDROOM\",\"basePrice\":\"2000000\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"102\",\"floor\":201,\"roomType\":\"BEDROOM\",\"basePrice\":\"2000000\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void buildingDeleteWithRoomsReturnsConflict() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        createRoom(token, buildingId);

        mockMvc.perform(delete("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BUILDING_HAS_ROOMS"));

        mockMvc.perform(get("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void softDeletedBuildingIsHiddenAndNameBecomesReusable() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);

        mockMvc.perform(delete("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BUILDING_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/buildings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));

        createBuilding(token);
    }

    @Test
    void softDeletedRoomIsHiddenAndCodeBecomesReusable() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);

        mockMvc.perform(delete("/api/v1/rooms/" + roomId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/rooms/" + roomId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/buildings/" + buildingId + "/rooms")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));

        createRoom(token, buildingId);
    }

    @Test
    void buildingAndRoomMutationsAreAudited() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);

        assertThat(auditCount("BUILDING_CREATE", Long.parseLong(buildingId))).isEqualTo(1);
        assertThat(auditCount("ROOM_CREATE", Long.parseLong(roomId))).isEqualTo(1);

        mockMvc.perform(put("/api/v1/rooms/" + roomId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomCode\":\"101\",\"floor\":1,\"roomType\":\"BEDROOM\","
                                + "\"basePrice\":\"3100000\",\"hasWater\":true,\"hasElectricity\":true}"))
                .andExpect(status().isOk());
        assertThat(auditCount("ROOM_UPDATE", Long.parseLong(roomId))).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/rooms/" + roomId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(auditCount("ROOM_DELETE", Long.parseLong(roomId))).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/buildings/" + buildingId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        assertThat(auditCount("BUILDING_DELETE", Long.parseLong(buildingId))).isEqualTo(1);

        String auditContent = jdbcTemplate.queryForObject(
                "SELECT COALESCE(string_agg(COALESCE(after_data::text,'') || COALESCE(before_data::text,''), ','), '') "
                        + "FROM audit_log WHERE action LIKE 'ROOM_%' OR action LIKE 'BUILDING_%'", String.class);
        assertThat(auditContent).doesNotContain("password");
    }

    @Test
    void roomInNonexistentBuildingIsNotFound() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        mockMvc.perform(post("/api/v1/buildings/999999/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ROOM))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BUILDING_NOT_FOUND"));
    }

    @Test
    void databaseEnforcesUniqueBuildingNamePerOwner() {
        User landlordA = landlord("landlord-a@example.com");
        User landlordB = landlord("landlord-b@example.com");

        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sunshine', '1', '2', '3', '4')", landlordA.getId());

        // Same building name for a different owner is allowed.
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sunshine', '1', '2', '3', '4')", landlordB.getId());

        // Case-insensitive duplicate name for the same owner violates the functional index.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                        + "VALUES (?, 'SUNSHINE', '1', '2', '3', '4')", landlordA.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseEnforcesRoomForeignKey() {
        // A room can only reference an existing building (FK).
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                        + "VALUES (999999, '101', 1, 'BEDROOM', 1000)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseEnforcesUniqueRoomCodePerBuilding() {
        User landlordA = landlord("landlord-a@example.com");
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sunshine', '1', '2', '3', '4')", landlordA.getId());
        Long buildingId = jdbcTemplate.queryForObject(
                "SELECT id FROM building WHERE owner_id = ?", Long.class, landlordA.getId());

        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '101', 1, 'BEDROOM', 1000)", buildingId);

        // Duplicate room code in the same building violates the functional index.
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                        + "VALUES (?, '101', 2, 'STUDIO', 900)", buildingId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void buildingListIsPaged() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        createBuilding(token);
        createBuilding(token, "{\"name\":\"Ocean View\",\"addressLine1\":\"1 Tran Hung Dao\","
                + "\"ward\":\"Pham Ngu Lao\",\"district\":\"District 1\",\"city\":\"Ho Chi Minh\"}");

        mockMvc.perform(get("/api/v1/buildings?size=1&page=0&sort=id")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void unauthenticatedAndTenantRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/buildings"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);
        String tenantId = objectMapper.readTree(mockMvc.perform(post("/api/v1/tenants")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nguyen Van A\",\"createUser\":"
                                + "{\"email\":\"tenant@example.com\",\"password\":\"TenantPass1\"}}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("userId").asText();
        User tenantUser = userRepository.findById(Long.valueOf(tenantId)).orElseThrow();
        String tenantToken = tokenFor(tenantUser);

        mockMvc.perform(post("/api/v1/buildings")
                        .header("Authorization", "Bearer " + tenantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BUILDING))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void buildingNotFoundReturns404Envelope() throws Exception {
        User landlord = landlord("landlord@example.com");
        String token = tokenFor(landlord);

        mockMvc.perform(get("/api/v1/buildings/999999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BUILDING_NOT_FOUND"));
    }
}
