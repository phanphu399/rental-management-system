package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import com.rental.billing.application.InvoiceLineComposer;
import com.rental.billing.domain.InvoiceLineItem;
import com.rental.billing.domain.InvoiceLineType;
import com.rental.common.error.BillingDataIncompleteException;
import com.rental.contract.domain.Contract;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.maintenance.domain.MaintenanceCategory;
import com.rental.maintenance.domain.MaintenancePriority;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.infrastructure.MaintenanceRequestRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.user.domain.User;

/**
 * Phase 5 line-composition tests (decision 2/9): RENT proration plus
 * ELECTRICITY/WATER lines sourced from FINAL readings and the latest applicable
 * rate. Verifies consumption math, latest-effective rate selection, rejection
 * of missing/DRAFT readings and missing rates, meter replacement within a
 * billing period, and the reading/rate snapshot references. Real PostgreSQL 16
 * via Testcontainers; the composer bean runs inside the test transaction.
 */
@Transactional
class InvoiceLineComposerTest extends BillingIntegrationTestBase {

    @Autowired
    InvoiceLineComposer composer;

    @Autowired
    ContractRepository contractRepository;

    @Autowired
    RoomRepository roomRepository;

    @Autowired
    MaintenanceRequestRepository maintenanceRequestRepository;

    private Contract contract(String id) {
        return contractRepository.findById(Long.parseLong(id)).orElseThrow();
    }

    private Room room(String id) {
        return roomRepository.findById(Long.parseLong(id)).orElseThrow();
    }

    private InvoiceLineItem line(List<InvoiceLineItem> lines, InvoiceLineType type) {
        return lines.stream().filter(l -> l.getType() == type).findFirst().orElseThrow();
    }

    @Test
    void composesRentElectricityAndWaterLines() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-full")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-COMP-1", "2026-08-01");
        String wtMeter = createMeter(token, roomId, "WATER", "WT-COMP-1", "2026-08-01");
        String elReading = createReading(token, elMeter, "2026-08-05", "2026-08", "100", "MANUAL");
        String wtReading = createReading(token, wtMeter, "2026-08-05", "2026-08", "20", "MANUAL");
        finalizeReading(token, elMeter, elReading);
        finalizeReading(token, wtMeter, wtReading);
        String elRate = createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");
        String wtRate = createUtilityRate(token, buildingId, "WATER", "12000", "2026-08");

        List<InvoiceLineItem> lines = composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8));

        assertThat(lines).hasSize(3);
        InvoiceLineItem rent = line(lines, InvoiceLineType.RENT);
        assertThat(rent.getQuantity()).isEqualByComparingTo("31");
        assertThat(rent.getUnit()).isEqualTo("DAY");
        assertThat(rent.getUnitPrice()).isEqualByComparingTo("80645.161290");
        assertThat(rent.getRawAmount()).isEqualByComparingTo("2500000");
        assertThat(rent.getAmount()).isEqualByComparingTo("2500000");

        InvoiceLineItem electricity = line(lines, InvoiceLineType.ELECTRICITY);
        assertThat(electricity.getQuantity()).isEqualByComparingTo("100");
        assertThat(electricity.getUnit()).isEqualTo("kWh");
        assertThat(electricity.getUnitPrice()).isEqualByComparingTo("3500");
        assertThat(electricity.getRawAmount()).isEqualByComparingTo("350000");
        assertThat(electricity.getAmount()).isEqualByComparingTo("350000");
        assertThat(electricity.getSourceMeterReadingId()).isEqualTo(Long.parseLong(elReading));
        assertThat(electricity.getSourceUtilityRateId()).isEqualTo(Long.parseLong(elRate));

        InvoiceLineItem water = line(lines, InvoiceLineType.WATER);
        assertThat(water.getQuantity()).isEqualByComparingTo("20");
        assertThat(water.getUnit()).isEqualTo("m3");
        assertThat(water.getUnitPrice()).isEqualByComparingTo("12000");
        assertThat(water.getRawAmount()).isEqualByComparingTo("240000");
        assertThat(water.getAmount()).isEqualByComparingTo("240000");
        assertThat(water.getSourceMeterReadingId()).isEqualTo(Long.parseLong(wtReading));
        assertThat(water.getSourceUtilityRateId()).isEqualTo(Long.parseLong(wtRate));
    }

    @Test
    void rateSelectionUsesLatestEffectiveFromOnOrBeforePeriod() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-rate")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-07-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-RATE-1", "2026-07-01");
        String julReading = createReading(token, elMeter, "2026-07-05", "2026-07", "100", "MANUAL");
        String augReading = createReading(token, elMeter, "2026-08-05", "2026-08", "600", "MANUAL");
        finalizeReading(token, elMeter, julReading);
        finalizeReading(token, elMeter, augReading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "1000", "2026-07");
        String augRate = createUtilityRate(token, buildingId, "ELECTRICITY", "2000", "2026-08");

        Contract contract = contract(contractId);
        Room room = room(roomId);

        InvoiceLineItem jul = line(composer.compose(contract, room, YearMonth.of(2026, 7)),
                InvoiceLineType.ELECTRICITY);
        assertThat(jul.getQuantity()).isEqualByComparingTo("100");
        assertThat(jul.getUnitPrice()).isEqualByComparingTo("1000");
        assertThat(jul.getRawAmount()).isEqualByComparingTo("100000");

        InvoiceLineItem aug = line(composer.compose(contract, room, YearMonth.of(2026, 8)),
                InvoiceLineType.ELECTRICITY);
        assertThat(aug.getQuantity()).isEqualByComparingTo("500");
        assertThat(aug.getUnitPrice()).isEqualByComparingTo("2000");
        assertThat(aug.getRawAmount()).isEqualByComparingTo("1000000");
        assertThat(aug.getSourceUtilityRateId()).isEqualTo(Long.parseLong(augRate));
    }

    @Test
    void missingFinalReadingThrowsBillingDataIncomplete() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-missing")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-MISS-1", "2026-08-01");
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");

        assertThatThrownBy(() -> composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8)))
                .isInstanceOf(BillingDataIncompleteException.class);
        assertThat(elMeter).isNotBlank();
    }

    @Test
    void draftReadingIsRejectedForBilling() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-draft")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-DRAFT-1", "2026-08-01");
        String reading = createReading(token, elMeter, "2026-08-05", "2026-08", "100", "MANUAL");
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");

        assertThatThrownBy(() -> composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8)))
                .isInstanceOf(BillingDataIncompleteException.class);
        assertThat(reading).isNotBlank();
    }

    @Test
    void missingRateThrowsBillingDataIncomplete() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-norate")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        String elMeter = createMeter(token, roomId, "ELECTRICITY", "EL-NORATE-1", "2026-08-01");
        String reading = createReading(token, elMeter, "2026-08-05", "2026-08", "100", "MANUAL");
        finalizeReading(token, elMeter, reading);

        assertThatThrownBy(() -> composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8)))
                .isInstanceOf(BillingDataIncompleteException.class);
    }

    @Test
    void meterReplacementWithinPeriodSumsConsumptionAcrossMeters() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-replace")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-07-15", "2026-08-31");
        String oldMeter = createMeter(token, roomId, "ELECTRICITY", "EL-OLD-1", "2026-07-15");
        String julReading = createReading(token, oldMeter, "2026-07-20", "2026-07", "1000", "MANUAL");
        finalizeReading(token, oldMeter, julReading);
        createUtilityRate(token, buildingId, "ELECTRICITY", "3500", "2026-08");

        // Replacement on 2026-08-15: closing reading 1150 on the old meter
        // (billing period 2026-08, FINAL) and a fresh ACTIVE meter at 0.
        com.fasterxml.jackson.databind.JsonNode replace = objectMapper.readTree(mockMvc.perform(
                        post("/api/v1/meters/" + oldMeter + "/replace")
                                .header("Authorization", "Bearer " + token)
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content("{\"closingReadingDate\":\"2026-08-15\",\"closingReadingValue\":\"1150\","
                                        + "\"closingReadingSource\":\"MANUAL\",\"newSerialNumber\":\"EL-NEW-1\","
                                        + "\"newInstalledAt\":\"2026-08-15\",\"initialReadingValue\":\"0\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString());

        List<InvoiceLineItem> lines = composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8));
        List<InvoiceLineItem> electricity = lines.stream().filter(l -> l.getType() == InvoiceLineType.ELECTRICITY)
                .toList();
        // Old meter 150 kWh (1150 - 1000) + new meter 0 kWh = 150 kWh total.
        assertThat(electricity).hasSize(2);
        BigDecimal totalConsumption = electricity.stream().map(InvoiceLineItem::getQuantity)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        BigDecimal totalRaw = electricity.stream().map(InvoiceLineItem::getRawAmount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        assertThat(totalConsumption).isEqualByComparingTo("150");
        assertThat(totalRaw).isEqualByComparingTo("525000");
        // The new meter's initial reading is referenced as a source.
        Long newMeterId = replace.get("newMeter").get("id").asLong();
        Long newMeterInitialReading = jdbcTemplate.queryForObject(
                "SELECT id FROM meter_reading WHERE meter_id = ? AND billing_period = DATE '2026-08-01'",
                Long.class, newMeterId);
        assertThat(electricity.stream().map(InvoiceLineItem::getSourceMeterReadingId)).contains(newMeterInitialReading);
    }

    @Test
    void noMetersProducesRentOnly() throws Exception {
        String token = tokenFor(landlord(uniqueEmail("compose-rentonly")));
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-10", "2026-08-20");

        List<InvoiceLineItem> lines = composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8));

        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getType()).isEqualTo(InvoiceLineType.RENT);
        assertThat(lines.get(0).getQuantity()).isEqualByComparingTo("11");
        assertThat(lines.get(0).getRawAmount()).isEqualByComparingTo("887096.774194");
        assertThat(lines.get(0).getAmount()).isEqualByComparingTo("887000");
    }

    @Test
    void composesResolvedChargeToTenantMaintenanceAsOtherLine() throws Exception {
        User landlord = landlord(uniqueEmail("compose-maint"));
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");

        MaintenanceRequest request = maintenanceRequestRepository.save(new MaintenanceRequest(
                Long.parseLong(roomId), Long.parseLong(tenantId), MaintenanceCategory.PLUMBING,
                MaintenancePriority.HIGH, "Leaking pipe", landlord.getId()));
        request.assign(landlord.getId());
        request.start();
        request.complete(new BigDecimal("500000"), true, LocalDate.of(2026, 8, 15));

        List<InvoiceLineItem> lines = composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8));

        assertThat(lines).hasSize(2);
        InvoiceLineItem maintenance = line(lines, InvoiceLineType.OTHER);
        assertThat(maintenance.getQuantity()).isEqualByComparingTo("1");
        assertThat(maintenance.getUnit()).isEqualTo("UNIT");
        assertThat(maintenance.getUnitPrice()).isEqualByComparingTo("500000");
        assertThat(maintenance.getRawAmount()).isEqualByComparingTo("500000");
        assertThat(maintenance.getAmount()).isEqualByComparingTo("500000");
        assertThat(maintenance.getSourceMaintenanceRequestId()).isEqualTo(request.getId());
        assertThat(maintenance.isAutoGenerated()).isFalse();
    }

    @Test
    void unresolvedMaintenanceIsNotComposed() throws Exception {
        User landlord = landlord(uniqueEmail("compose-maint-unresolved"));
        String token = tokenFor(landlord);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");

        maintenanceRequestRepository.save(new MaintenanceRequest(Long.parseLong(roomId),
                Long.parseLong(tenantId), MaintenanceCategory.PLUMBING, MaintenancePriority.HIGH, "Leaking pipe",
                landlord.getId()));

        List<InvoiceLineItem> lines = composer.compose(contract(contractId), room(roomId), YearMonth.of(2026, 8));

        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).getType()).isEqualTo(InvoiceLineType.RENT);
    }
}