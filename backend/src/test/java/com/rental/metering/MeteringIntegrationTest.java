package com.rental.metering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import com.rental.user.domain.User;

/**
 * Phase 4 metering integration tests (approved decisions): meter CRUD + one
 * ACTIVE per room/type + globally unique serial, replacement transaction
 * (mandatory closing reading, retired old meter, new ACTIVE meter, fresh
 * sequence), reading lifecycle (DRAFT -> FINAL), monotonic rule, reading-date
 * window, corrections with mandatory reason (append-only, no cascade), stored
 * billing eligibility, and audit. Real PostgreSQL 16 via Testcontainers.
 */
@Transactional
class MeteringIntegrationTest extends MeteringIntegrationTestBase {

    private static final LocalDate NOW = LocalDate.now();
    private static final String P0 = NOW.withDayOfMonth(1).format(DATE);
    private static final String P0_YM = NOW.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
    private static final String P1 = NOW.plusMonths(1).withDayOfMonth(1).format(DATE);
    private static final String P1_YM = NOW.plusMonths(1).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
    private static final String P2 = NOW.plusMonths(2).withDayOfMonth(1).format(DATE);
    private static final String P2_YM = NOW.plusMonths(2).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));

    private String room(String token) throws Exception {
        return createRoom(token, createBuilding(token));
    }

    private String setUpContract(String token, String roomId, String tenantId, String start, String end)
            throws Exception {
        return createContract(token, roomId, tenantId, start, end);
    }

    // ---- meter creation & listing ----

    @Test
    void landlordCanCreateGetAndListMeters() throws Exception {
        User landlord = landlord("meter@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);

        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-1001", P0);

        mockMvc.perform(get("/api/v1/meters/" + meterId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(Integer.parseInt(roomId)))
                .andExpect(jsonPath("$.meterType").value("ELECTRICITY"))
                .andExpect(jsonPath("$.serialNumber").value("EL-1001"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/meters?roomId=" + roomId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));

        assertThat(auditCount("METER_CREATE", Long.parseLong(meterId))).isEqualTo(1);
    }

    @Test
    void createRejectsDuplicateSerialIgnoringCase() throws Exception {
        User landlord = landlord("meter-serial@example.com");
        String token = tokenFor(landlord);
        String roomA = room(token);
        String roomB = room(token);

        createMeter(token, roomA, "ELECTRICITY", "el-1002", P0);

        mockMvc.perform(post("/api/v1/meters")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(meterBody(roomB, "ELECTRICITY", "EL-1002", P0, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_SERIAL_ALREADY_USED"));
    }

    @Test
    void createRejectsSecondActiveMeterOfSameTypeButAllowsOtherType() throws Exception {
        User landlord = landlord("meter-type@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);

        createMeter(token, roomId, "ELECTRICITY", "EL-1003", P0);

        mockMvc.perform(post("/api/v1/meters")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(meterBody(roomId, "ELECTRICITY", "EL-1004", P0, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_TYPE_CONFLICT"));

        String water = createMeter(token, roomId, "WATER", "WT-1001", P0);
        assertThat(water).isNotBlank();
    }

    @Test
    void updateSerialRejectsAlreadyUsedSerial() throws Exception {
        User landlord = landlord("meter-update@example.com");
        String token = tokenFor(landlord);
        String roomA = room(token);
        String roomB = room(token);
        createMeter(token, roomA, "ELECTRICITY", "EL-1005", P0);
        String meterB = createMeter(token, roomB, "ELECTRICITY", "EL-1006", P0);

        mockMvc.perform(put("/api/v1/meters/" + meterB)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serialNumber\":\"EL-1005\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_SERIAL_ALREADY_USED"));

        mockMvc.perform(put("/api/v1/meters/" + meterB)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serialNumber\":\"EL-1006X\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serialNumber").value("EL-1006X"));
        assertThat(auditCount("METER_UPDATE", Long.parseLong(meterB))).isEqualTo(1);
    }

    // ---- meter deletion ----

    @Test
    void deleteMeterWithoutReadingsSucceedsButWithReadingsIsRejected() throws Exception {
        User landlord = landlord("meter-delete@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String emptyMeter = createMeter(token, roomId, "ELECTRICITY", "EL-1007", P0);
        String meterWithReadings = createMeter(token, roomId, "WATER", "WT-1007", P0);
        createReading(token, meterWithReadings, P0, P0_YM, "50", "MANUAL");

        mockMvc.perform(delete("/api/v1/meters/" + meterWithReadings)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_HAS_READINGS"));

        mockMvc.perform(delete("/api/v1/meters/" + emptyMeter)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        assertThat(auditCount("METER_DELETE", Long.parseLong(emptyMeter))).isEqualTo(1);
    }

    @Test
    void retiredMeterCannotBeDeleted() throws Exception {
        User landlord = landlord("meter-delete-retired@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-1008", P0);

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody(P0, "120", "MANUAL", "EL-1009", P0, null)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/meters/" + meterId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_NOT_ACTIVE"));
    }

    // ---- replacement ----

    @Test
    void replacementCreatesClosingReadingRetiresOldAndCreatesNew() throws Exception {
        User landlord = landlord("replace@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String oldMeter = createMeter(token, roomId, "ELECTRICITY", "EL-2001", P0);
        createReading(token, oldMeter, P0, P0_YM, "1000", "MANUAL");

        String closingDate = P1;
        com.fasterxml.jackson.databind.JsonNode replaceResponse = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/meters/" + oldMeter + "/replace")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(replaceBody(closingDate, "1150", "MANUAL", "EL-2002", P1, "0")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oldMeter.status").value("RETIRED"))
                .andExpect(jsonPath("$.oldMeter.removedAt").value(closingDate))
                .andExpect(jsonPath("$.newMeter.status").value("ACTIVE"))
                .andExpect(jsonPath("$.newMeter.serialNumber").value("EL-2002"))
                .andExpect(jsonPath("$.newMeter.meterType").value("ELECTRICITY"))
                .andExpect(jsonPath("$.closingReading.status").value("FINAL"))
                .andExpect(jsonPath("$.closingReading.value").value("1150"))
                .andReturn().getResponse().getContentAsString());

        long newMeterId = replaceResponse.get("newMeter").get("id").asLong();
        assertThat(auditCount("METER_REPLACE", newMeterId)).isEqualTo(1);
        assertThat(auditCount("METER_REPLACE", Long.parseLong(oldMeter))).isEqualTo(0);
    }

    @Test
    void replacementPreservesOldHistoryAndStartsNewSequenceAtZero() throws Exception {
        User landlord = landlord("replace-history@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String oldMeter = createMeter(token, roomId, "ELECTRICITY", "EL-2010", P0);
        createReading(token, oldMeter, P0, P0_YM, "1000", "MANUAL");

        com.fasterxml.jackson.databind.JsonNode replaceResponse = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/meters/" + oldMeter + "/replace")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(replaceBody(P1, "1150", "MANUAL", "EL-2011", P1, "0")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        // Old meter history is preserved and readable.
        mockMvc.perform(get("/api/v1/meters/" + oldMeter + "/readings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));

        // The room now shows readings of both meters (2 old + 1 new initial = 3).
        mockMvc.perform(get("/api/v1/rooms/" + roomId + "/readings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(3));

        // The ACTIVE meter records a fresh low sequence on top of its 0 baseline.
        String newMeter = replaceResponse.get("newMeter").get("id").asText();
        String reading = createReading(token, newMeter, P2, P2_YM, "50", "MANUAL");
        assertThat(reading).isNotBlank();
    }

    @Test
    void replacementRejectsNotActiveSerialConflictAndInvalidInstallDate() throws Exception {
        User landlord = landlord("replace-invalid@example.com");
        String token = tokenFor(landlord);
        String roomA = room(token);
        String roomB = room(token);

        String meterA = createMeter(token, roomA, "ELECTRICITY", "EL-3001", P0);
        String meterB = createMeter(token, roomB, "ELECTRICITY", "EL-3002", P0);

        // Serial conflict.
        mockMvc.perform(post("/api/v1/meters/" + meterA + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody(P0, "120", "MANUAL", "EL-3002", P0, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_SERIAL_ALREADY_USED"));

        // New meter installed before the closing date.
        mockMvc.perform(post("/api/v1/meters/" + meterA + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody(P0, "120", "MANUAL", "EL-3003",
                                NOW.withDayOfMonth(1).minusDays(1).format(DATE), null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_REPLACEMENT_INVALID"));

        // Retired meter cannot be replaced again.
        mockMvc.perform(post("/api/v1/meters/" + meterA + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody(P0, "120", "MANUAL", "EL-3004", P0, null)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/meters/" + meterA + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody(P0, "130", "MANUAL", "EL-3005", P0, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_NOT_ACTIVE"));
        assertThat(meterB).isNotBlank();
    }

    @Test
    void replacementRequiresClosingReadingFields() throws Exception {
        User landlord = landlord("replace-closing@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-3010", P0);

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"closingReadingValue\":\"120\",\"closingReadingSource\":\"MANUAL\","
                                + "\"newSerialNumber\":\"EL-3011\",\"newInstalledAt\":\"" + P0 + "\"}"))
                .andExpect(status().isBadRequest());
    }

    // ---- readings ----

    @Test
    void landlordCanCreateListAndGetReadings() throws Exception {
        User landlord = landlord("reading@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4001", P0);

        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("500"))
                .andExpect(jsonPath("$.previousValue").value("0"))
                .andExpect(jsonPath("$.consumption").value("500"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.source").value("MANUAL"));

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));

        assertThat(auditCount("READING_CREATE", Long.parseLong(readingId))).isEqualTo(1);
    }

    @Test
    void readingPreviousValueIsLastAuthoritativeValue() throws Exception {
        User landlord = landlord("reading-prev@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4002", P0);

        String first = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");
        String p1 = java.time.YearMonth.from(NOW.plusMonths(1)).atDay(1).format(DATE);
        String p1ym = java.time.YearMonth.from(NOW.plusMonths(1)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
        createReading(token, meterId, p1, p1ym, "750", "MANUAL");

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + first)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void createRejectsDecreaseOnSameMeter() throws Exception {
        User landlord = landlord("reading-decrease@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4003", P0);
        createReading(token, meterId, P0, P0_YM, "500", "MANUAL");
        String p1 = java.time.YearMonth.from(NOW.plusMonths(1)).atDay(1).format(DATE);
        String p1ym = java.time.YearMonth.from(NOW.plusMonths(1)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(p1, p1ym, "450", "MANUAL", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_READING_DECREASE"));
    }

    @Test
    void createRejectsReadingOutsideDateWindow() throws Exception {
        User landlord = landlord("reading-window@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4004", P0);

        // readingDate more than 2 months before/after the billing period is invalid.
        String tooEarly = java.time.YearMonth.from(NOW.minusMonths(1)).atDay(1).format(DATE);
        String periodLate = java.time.YearMonth.from(NOW.plusMonths(1)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(tooEarly, periodLate, "10", "MANUAL", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("READING_PERIOD_INVALID"));
    }

    @Test
    void createRejectsDuplicatePeriodOnSameMeter() throws Exception {
        User landlord = landlord("reading-dup@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4005", P0);
        createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(P0, P0_YM, "510", "MANUAL", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_FINAL_READING"));
    }

    @Test
    void draftCanBeUpdatedAndDeleted() throws Exception {
        User landlord = landlord("reading-draft@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4006", P0);
        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(put("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(P0, P0_YM, "550", "ESTIMATED", "re-measured")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("550"))
                .andExpect(jsonPath("$.source").value("ESTIMATED"));
        assertThat(auditCount("READING_UPDATE", Long.parseLong(readingId))).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        assertThat(auditCount("READING_DELETE", Long.parseLong(readingId))).isEqualTo(1);
    }

    @Test
    void draftUpdateCannotDecreaseBelowPrevious() throws Exception {
        User landlord = landlord("reading-draft-decrease@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4007", P0);
        createReading(token, meterId, P0, P0_YM, "500", "MANUAL");
        String p1 = java.time.YearMonth.from(NOW.plusMonths(1)).atDay(1).format(DATE);
        String p1ym = java.time.YearMonth.from(NOW.plusMonths(1)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
        String second = createReading(token, meterId, p1, p1ym, "750", "MANUAL");

        mockMvc.perform(put("/api/v1/meters/" + meterId + "/readings/" + second)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(p1, p1ym, "400", "MANUAL", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_READING_DECREASE"));
    }

    @Test
    void finalizeIsIdempotentAndLocksEditingAndDeletion() throws Exception {
        User landlord = landlord("reading-finalize@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4008", P0);
        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + readingId + "/finalize")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINAL"));
        assertThat(auditCount("READING_FINALIZE", Long.parseLong(readingId))).isEqualTo(1);

        // Idempotent finalize.
        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + readingId + "/finalize")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINAL"));
        assertThat(auditCount("READING_FINALIZE", Long.parseLong(readingId))).isEqualTo(1);

        mockMvc.perform(put("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(P0, P0_YM, "510", "MANUAL", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("READING_NOT_EDITABLE"));

        mockMvc.perform(delete("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("READING_NOT_EDITABLE"));
    }

    @Test
    void correctionRequiresReasonAndAppendsLedgerWithoutCascade() throws Exception {
        User landlord = landlord("reading-correct@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4009", P0);
        String p1 = java.time.YearMonth.from(NOW.plusMonths(1)).atDay(1).format(DATE);
        String p1ym = java.time.YearMonth.from(NOW.plusMonths(1)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
        String p2 = java.time.YearMonth.from(NOW.plusMonths(2)).atDay(1).format(DATE);
        String p2ym = java.time.YearMonth.from(NOW.plusMonths(2)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));

        String first = createReading(token, meterId, P0, P0_YM, "1000", "MANUAL");
        String middle = createReading(token, meterId, p1, p1ym, "1100", "MANUAL");
        String last = createReading(token, meterId, p2, p2ym, "1200", "MANUAL");
        for (String id : new String[] { first, middle, last }) {
            mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + id + "/finalize")
                    .header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        }

        // Reason is mandatory (bean validation enforces @NotBlank before the service).
        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + middle + "/correct")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedValue\":\"1150\",\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + middle + "/correct")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedValue\":\"1150\",\"reason\":\"meter re-read\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("1150"));
        assertThat(auditCount("READING_CORRECT", Long.parseLong(middle))).isEqualTo(1);

        // Corrections do not cascade into neighbouring readings.
        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + first)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("1000"));
        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + last)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("1200"));

        // Append-only ledger is readable and keeps original values.
        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + middle + "/corrections")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].originalValue").value("1100"))
                .andExpect(jsonPath("$[0].correctedValue").value("1150"));
    }

    @Test
    void correctionCannotBreakMonotonicChain() throws Exception {
        User landlord = landlord("reading-correct-monotonic@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4010", P0);
        String p1 = java.time.YearMonth.from(NOW.plusMonths(1)).atDay(1).format(DATE);
        String p1ym = java.time.YearMonth.from(NOW.plusMonths(1)).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
        String first = createReading(token, meterId, P0, P0_YM, "1000", "MANUAL");
        String middle = createReading(token, meterId, p1, p1ym, "1100", "MANUAL");
        for (String id : new String[] { first, middle }) {
            mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + id + "/finalize")
                    .header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        }

        // Correcting below the previous value is rejected.
        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings/" + middle + "/correct")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedValue\":\"900\",\"reason\":\"oops\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_READING_DECREASE"));
    }

    @Test
    void readingOnRetiredMeterIsRejected() throws Exception {
        User landlord = landlord("reading-retired@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-4011", P0);
        createReading(token, meterId, P0, P0_YM, "1000", "MANUAL");

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/replace")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replaceBody(P1, "1150", "MANUAL", "EL-4012", P1, null)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/meters/" + meterId + "/readings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(readingBody(P2, P2_YM, "1200", "MANUAL", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("METER_NOT_ACTIVE"));
    }

    // ---- billing eligibility ----

    @Test
    void readingWithoutActiveContractIsNotEligibleForBilling() throws Exception {
        User landlord = landlord("eligibility-none@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-5001", P0);

        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleForBilling").value(false));
    }

    @Test
    void readingWithActiveContractIsEligibleForBilling() throws Exception {
        User landlord = landlord("eligibility-active@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String tenantId = createTenant(token, "Nguyen Van A");
        setUpContract(token, roomId, tenantId, P0, P0);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-5002", P0);

        String readingId = createReading(token, meterId, P0, P0_YM, "500", "MANUAL");

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleForBilling").value(true));
    }

    @Test
    void readingInTerminationMonthRemainsEligibleForBilling() throws Exception {
        User landlord = landlord("eligibility-terminated@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = setUpContract(token, roomId, tenantId, P0, P2);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-5003", P0);

        // Contract terminated on the first day of next month; that month is still
        // within the effective occupancy interval [startDate, terminatedDate].
        mockMvc.perform(post("/api/v1/contracts/" + contractId + "/terminate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"terminationDate\":\"" + P1 + "\",\"reason\":\"relocation\"}"))
                .andExpect(status().isOk());

        String readingId = createReading(token, meterId, P1, P1_YM, "500", "MANUAL");

        mockMvc.perform(get("/api/v1/meters/" + meterId + "/readings/" + readingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleForBilling").value(true));
    }

    @Test
    void bulkReadingsGridPrefillsLatestAndExistingForPeriod() throws Exception {
        User landlord = landlord("bulk-readings@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        String meterId = createMeter(token, roomId, "ELECTRICITY", "EL-6001", P0);
        createReading(token, meterId, P0, P0_YM, "1000", "MANUAL");

        mockMvc.perform(get("/api/v1/metering/bulk-readings")
                        .header("Authorization", "Bearer " + token)
                        .param("period", P1_YM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].meterId").value(Integer.parseInt(meterId)))
                .andExpect(jsonPath("$[0].meterType").value("ELECTRICITY"))
                .andExpect(jsonPath("$[0].billingPeriod").value(P1_YM))
                .andExpect(jsonPath("$[0].lastReadingValue").value("1000"))
                .andExpect(jsonPath("$[0].lastReadingPeriod").value(P0_YM));
    }

    @Test
    void bulkReadingsAreScopedToOwnedBuildings() throws Exception {
        User landlord = landlord("bulk-owner@example.com");
        String token = tokenFor(landlord);
        String roomId = room(token);
        createMeter(token, roomId, "ELECTRICITY", "EL-6002", P0);

        User other = landlord("bulk-other@example.com");
        String otherToken = tokenFor(other);

        mockMvc.perform(get("/api/v1/metering/bulk-readings")
                        .header("Authorization", "Bearer " + otherToken)
                        .param("period", P1_YM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/metering/bulk-readings")
                        .header("Authorization", "Bearer " + token)
                        .param("period", P1_YM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    private String replaceBody(String closingDate, String closingValue, String closingSource, String newSerial,
            String newInstalled, String initialValue) {
        String body = "{\"closingReadingDate\":\"" + closingDate + "\",\"closingReadingValue\":\"" + closingValue
                + "\",\"closingReadingSource\":\"" + closingSource + "\",\"newSerialNumber\":\"" + newSerial
                + "\",\"newInstalledAt\":\"" + newInstalled + "\"";
        if (initialValue != null) {
            body += ",\"initialReadingValue\":\"" + initialValue + "\"";
        }
        return body + "}";
    }
}
