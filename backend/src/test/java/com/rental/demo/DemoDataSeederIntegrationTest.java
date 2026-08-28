package com.rental.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.rental.AbstractIntegrationTest;
import com.rental.security.config.BootstrapProperties;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * End-to-end smoke test for {@link DemoDataSeeder}: the whole realistic dataset
 * flows through the real HTTP API, occupancy/roomCounts are exposed, the bulk
 * reading grid finds the seeded meters, invoices and maintenance exist, and a
 * second run is idempotent.
 */
@AutoConfigureMockMvc
class DemoDataSeederIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private DemoSeedProperties seedProperties;

    @Autowired
    private BootstrapProperties bootstrapProperties;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void seedsRealisticDatasetAndIsIdempotent() throws Exception {
        String email = "demo.seed." + System.nanoTime() + "@example.com";
        User owner = authService.createUser(email, "Password1", Role.LANDLORD, null);

        seedProperties.setEnabled(true);
        bootstrapProperties.setLandlordEmail(owner.getEmail());
        bootstrapProperties.setLandlordPassword("Password1");
        seeder.run(null);

        String token = jwtService.issueAccessToken(owner.getId(), owner.getRole());

        JsonNode buildings = getJson(token, "/api/v1/buildings?size=100");
        assertThat(buildings.at("/page/totalElements").asInt()).isEqualTo(1);
        JsonNode building = buildings.get("content").get(0);
        assertThat(building.path("roomCount").asInt()).isEqualTo(10);
        assertThat(building.path("occupiedCount").asInt()).isEqualTo(7);

        long buildingId = building.path("id").asLong();

        JsonNode rooms = getJson(token, "/api/v1/buildings/" + buildingId + "/rooms?size=100");
        assertThat(rooms.at("/page/totalElements").asInt()).isEqualTo(10);
        JsonNode occupied = findRoom(rooms, "101");
        assertThat(occupied.path("occupied").asBoolean()).isTrue();
        assertThat(occupied.path("currentTenantName").asText()).isEqualTo("Nguyễn Văn An");
        JsonNode expired = findRoom(rooms, "203");
        assertThat(expired.path("occupied").asBoolean()).isFalse();
        assertThat(expired.path("currentTenantName").isNull()).isTrue();
        JsonNode neverRented = findRoom(rooms, "402");
        assertThat(neverRented.path("occupied").asBoolean()).isFalse();

        JsonNode contracts = getJson(token, "/api/v1/contracts?buildingId=" + buildingId + "&size=100");
        assertThat(contracts.at("/page/totalElements").asInt()).isEqualTo(8);

        String period = YearMonth.now().toString();
        JsonNode bulk = getJson(token, "/api/v1/metering/bulk-readings?buildingId=" + buildingId + "&period=" + period);
        assertThat(bulk.size()).isEqualTo(16);
        int missing = 0;
        for (JsonNode entry : bulk) {
            if (entry.path("readingId").isNull()) {
                missing++;
                assertThat(entry.path("status").isNull()).isTrue();
            } else {
                assertThat(entry.path("status").asText()).isEqualTo("FINAL");
                assertThat(entry.path("currentValue").isTextual()).isTrue();
            }
        }
        assertThat(missing).isEqualTo(2);

        JsonNode invoices = getJson(token, "/api/v1/invoices?buildingId=" + buildingId + "&size=100");
        assertThat(invoices.at("/page/totalElements").asInt()).isGreaterThanOrEqualTo(7);

        JsonNode maintenance = getJson(token, "/api/v1/maintenance?size=100");
        assertThat(maintenance.at("/page/totalElements").asInt()).isEqualTo(1);

        seeder.run(null);
        JsonNode again = getJson(token, "/api/v1/buildings?size=100");
        assertThat(again.at("/page/totalElements").asInt()).isEqualTo(1);
        assertThat(again.get("content").get(0).path("roomCount").asInt()).isEqualTo(10);
    }

    private JsonNode findRoom(JsonNode page, String roomCode) {
        for (JsonNode room : page.get("content")) {
            if (roomCode.equals(room.path("roomCode").asText())) {
                return room;
            }
        }
        throw new AssertionError("room not found: " + roomCode);
    }

    private JsonNode getJson(String token, String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}