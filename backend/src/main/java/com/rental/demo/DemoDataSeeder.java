package com.rental.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.rental.billing.api.CreateUtilityRateRequest;
import com.rental.billing.api.GenerateInvoicesRequest;
import com.rental.billing.application.InvoiceGenerationService;
import com.rental.billing.application.UtilityRateService;
import com.rental.building.api.CreateBuildingRequest;
import com.rental.building.application.BuildingService;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.contract.api.CreateContractRequest;
import com.rental.contract.application.ContractService;
import com.rental.maintenance.api.CreateMaintenanceRequest;
import com.rental.maintenance.application.MaintenanceService;
import com.rental.maintenance.domain.MaintenanceCategory;
import com.rental.maintenance.domain.MaintenancePriority;
import com.rental.metering.api.CreateMeterReadingRequest;
import com.rental.metering.api.CreateMeterRequest;
import com.rental.metering.application.MeterReadingService;
import com.rental.metering.application.MeterService;
import com.rental.metering.domain.MeterType;
import com.rental.metering.domain.ReadingSource;
import com.rental.room.api.CreateRoomRequest;
import com.rental.room.application.RoomService;
import com.rental.room.domain.RoomType;
import com.rental.security.config.BootstrapProperties;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.api.CreateTenantRequest;
import com.rental.tenant.application.TenantService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Optional, idempotent realistic demo dataset for the bootstrap LANDLORD.
 *
 * <p>Enabled with APP_SEED_DEMO=true. Nothing is ever deleted; on a second run
 * the seeder detects that the landlord already owns buildings and skips. All
 * business rules are enforced through the application services (ownership,
 * contract overlap/exclusion, monotonic readings, exactly-once billing), so the
 * seed is exactly as valid as data entered through the API.
 *
 * <p>Data relative to "today" so the demo keeps looking alive on later dates:
 * several active contracts, one contract that expired last month (a freshly
 * vacant room), monthly FINAL readings for the last few months, utility rates,
 * generated invoices and one maintenance request.
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final String MAINTENANCE_DESCRIPTION =
            "Máy nước nóng phòng 101 rò rỉ tại van xả, cần chống thấm và thay gioăng.";

    private final DemoSeedProperties properties;
    private final BootstrapProperties bootstrap;
    private final AuthService authService;
    private final UserRepository userRepository;
    private final BuildingRepository buildingRepository;
    private final BuildingService buildingService;
    private final RoomService roomService;
    private final TenantService tenantService;
    private final ContractService contractService;
    private final MeterService meterService;
    private final MeterReadingService meterReadingService;
    private final UtilityRateService utilityRateService;
    private final InvoiceGenerationService invoiceGenerationService;
    private final MaintenanceService maintenanceService;

    public DemoDataSeeder(DemoSeedProperties properties, BootstrapProperties bootstrap, AuthService authService,
            UserRepository userRepository, BuildingRepository buildingRepository, BuildingService buildingService,
            RoomService roomService, TenantService tenantService, ContractService contractService,
            MeterService meterService, MeterReadingService meterReadingService, UtilityRateService utilityRateService,
            InvoiceGenerationService invoiceGenerationService, MaintenanceService maintenanceService) {
        this.properties = properties;
        this.bootstrap = bootstrap;
        this.authService = authService;
        this.userRepository = userRepository;
        this.buildingRepository = buildingRepository;
        this.buildingService = buildingService;
        this.roomService = roomService;
        this.tenantService = tenantService;
        this.contractService = contractService;
        this.meterService = meterService;
        this.meterReadingService = meterReadingService;
        this.utilityRateService = utilityRateService;
        this.invoiceGenerationService = invoiceGenerationService;
        this.maintenanceService = maintenanceService;
    }

    private record RoomSeed(String code, int floor, RoomType type, BigDecimal area, String basePrice, boolean water,
            boolean electricity, boolean internet) {
    }

    private record TenantSeed(String fullName, String phone, String email, String idNumber, String roomCode,
            boolean lead) {
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }
        String rawEmail = bootstrap.getLandlordEmail();
        if (rawEmail == null || rawEmail.isBlank()) {
            log.info("app.seed.enabled=true but APP_BOOTSTRAP_EMAIL is empty; skipping demo seed");
            return;
        }
        User owner = ensureLandlord(rawEmail);
        if (owner == null) {
            return;
        }
        if (buildingRepository.findByOwnerIdAndDeletedAtIsNull(owner.getId(), PageRequest.of(0, 1)).hasContent()) {
            log.info("Landlord [{}] already owns buildings; skipping demo seed (idempotent)", owner.getEmail());
            return;
        }
        seed(owner);
    }

    private User ensureLandlord(String rawEmail) {
        String normalized = User.normalizeEmail(rawEmail);
        return userRepository.findByEmail(normalized).orElseGet(() -> {
            String password = bootstrap.getLandlordPassword();
            if (password == null || password.isBlank()) {
                log.warn("APP_BOOTSTRAP_PASSWORD is empty; cannot create demo landlord [{}]", normalized);
                return null;
            }
            return authService.createUser(normalized, password, Role.LANDLORD, null);
        });
    }

    @Transactional
    public void seed(User owner) {
        CurrentUser caller = new CurrentUser(owner.getId(), Role.LANDLORD);
        LocalDate today = LocalDate.now();
        YearMonth now = YearMonth.from(today);
        YearMonth seedStart = now.minusMonths(11);
        LocalDate contractStart = seedStart.atDay(5);
        LocalDate activeEnd = today.plusMonths(12).withDayOfMonth(5);
        LocalDate expiredEnd = now.minusMonths(1).atEndOfMonth();

        List<RoomSeed> rooms = buildRooms();
        List<TenantSeed> tenants = buildTenants();

        long buildingId = buildingService.create(caller, new CreateBuildingRequest(
                "Chung cư mini Hòa Bình", "12/4 Nguyễn Trãi", "Thanh Xuân Trung", "Thanh Xuân", "Hà Nội")).id();

        Map<String, Long> roomIds = new LinkedHashMap<>();
        for (RoomSeed room : rooms) {
            Long roomId = roomService.create(caller, buildingId, new CreateRoomRequest(room.code(), room.floor(),
                    room.type(), room.area(), room.basePrice(), room.water(), room.electricity(), room.internet()))
                    .id();
            roomIds.put(room.code(), roomId);
        }

        Map<String, Long> tenantIds = new LinkedHashMap<>();
        for (TenantSeed tenant : tenants) {
            Long tenantId = tenantService.create(caller, new CreateTenantRequest(tenant.fullName(),
                    LocalDate.of(1990, 1, 1), tenant.phone(), tenant.email(), tenant.idNumber(), null, null, null))
                    .id();
            tenantIds.put(tenant.roomCode(), tenantId);
        }

        Set<String> rentableCodes = new HashSet<>();
        for (RoomSeed room : rooms) {
            Long tenantId = tenantIds.get(room.code());
            if (tenantId == null) {
                continue;
            }
            CreateContractRequest.TenantEntry entry = new CreateContractRequest.TenantEntry(tenantId, true);
            contractService.create(caller, new CreateContractRequest(roomIds.get(room.code()), contractStart,
                    room.code().equals("203") ? expiredEnd : activeEnd, room.basePrice(), room.basePrice(), 10,
                    List.of(entry)));
            rentableCodes.add(room.code());
        }

        for (RoomSeed room : rooms) {
            if (!rentableCodes.contains(room.code())) {
                continue;
            }
            YearMonth endMonth = room.code().equals("203") ? now.minusMonths(1) : now;
            createMeterWithHistory(caller, roomIds.get(room.code()), room.code(), seedStart, endMonth);
        }
        utilityRateService.create(caller, new CreateUtilityRateRequest(buildingId, MeterType.ELECTRICITY, "4000",
                seedStart.plusMonths(1)));
        utilityRateService.create(caller, new CreateUtilityRateRequest(buildingId, MeterType.WATER, "18000",
                seedStart.plusMonths(1)));

        for (int back = 2; back >= 0; back--) {
            YearMonth period = now.minusMonths(back);
            try {
                invoiceGenerationService.generate(caller, new GenerateInvoicesRequest(period, buildingId));
            } catch (Exception e) {
                log.warn("Demo invoice generation for {} partially skipped: {}", period, e.getMessage());
            }
        }

        maintenanceService.create(caller, new CreateMaintenanceRequest(roomIds.get("101"),
                MaintenanceCategory.PLUMBING, MaintenancePriority.MEDIUM, MAINTENANCE_DESCRIPTION, null));

        log.info("Demo seed done for building #{} ({} rooms, {} meters with monthly FINAL readings, "
                + "utility rates, invoices and one maintenance request)", buildingId, rooms.size(),
                2 * rentableCodes.size());
    }

    private void createMeterWithHistory(CurrentUser caller, long roomId, String roomCode, YearMonth seedStart,
            YearMonth endMonth) {
        LocalDate installedAt = seedStart.plusMonths(1).atDay(1);
        long electricityMeterId = meterService.create(caller, new CreateMeterRequest(roomId, MeterType.ELECTRICITY,
                "GD-" + roomCode, installedAt, null, null, null)).id();
        long waterMeterId = meterService.create(caller, new CreateMeterRequest(roomId, MeterType.WATER,
                "ND-" + roomCode, installedAt, null, null, null)).id();
        recordReadingChain(caller, electricityMeterId, 160 + (roomCode.hashCode() % 7) * 7, 24, seedStart, endMonth);
        recordReadingChain(caller, waterMeterId, 10 + (roomCode.hashCode() % 5) * 2, 6, seedStart, endMonth);
    }

    /** Creates one FINAL reading per billing period between seedStart+1 and endMonth. */
    private void recordReadingChain(CurrentUser caller, long meterId, int base, int variance, YearMonth seedStart,
            YearMonth endMonth) {
        BigDecimal value = BigDecimal.ZERO;
        int step = 0;
        for (YearMonth month = seedStart.plusMonths(1); !month.isAfter(endMonth); month = month.plusMonths(1)) {
            int consumption = base + ((step * 3) % variance);
            value = value.add(BigDecimal.valueOf(consumption));
            var reading = meterReadingService.create(caller, meterId,
                    new CreateMeterReadingRequest(month.atDay(3), month, value, ReadingSource.MANUAL,
                            "Ghi chỉ số định kỳ"));
            meterReadingService.finalize(caller, reading.id());
            step++;
        }
    }

    private List<RoomSeed> buildRooms() {
        List<RoomSeed> rooms = new ArrayList<>();
        rooms.add(room("101", 1, RoomType.STUDIO, 25, "3500000", true, true, true));
        rooms.add(room("102", 1, RoomType.STUDIO, 25, "3500000", true, true, true));
        rooms.add(room("201", 2, RoomType.BEDROOM, 30, "4000000", true, true, false));
        rooms.add(room("202", 2, RoomType.BEDROOM, 30, "4000000", true, true, false));
        rooms.add(room("203", 2, RoomType.BEDROOM, 28, "3800000", true, true, false));
        rooms.add(room("301", 3, RoomType.APARTMENT, 45, "6500000", true, true, true));
        rooms.add(room("302", 3, RoomType.APARTMENT, 40, "6000000", true, true, true));
        rooms.add(room("303", 3, RoomType.BEDROOM, 22, "3200000", true, true, false));
        rooms.add(room("401", 4, RoomType.APARTMENT, 50, "7000000", true, true, true));
        rooms.add(room("402", 4, RoomType.BEDROOM, 20, "3000000", true, true, false));
        return rooms;
    }

    private RoomSeed room(String code, int floor, RoomType type, int area, String price, boolean water,
            boolean electricity, boolean internet) {
        return new RoomSeed(code, floor, type, BigDecimal.valueOf(area), price, water, electricity, internet);
    }

    /** Lead tenant per occupied room; the "203" room deliberately has no lead below. */
    private List<TenantSeed> buildTenants() {
        List<TenantSeed> tenants = new ArrayList<>();
        tenants.add(new TenantSeed("Nguyễn Văn An", "0912345678", "an.nguyen@example.com", "001201012345", "101",
                true));
        tenants.add(new TenantSeed("Trần Thị Bích", "0912345679", "bich.tran@example.com", "001201012346", "102",
                true));
        tenants.add(new TenantSeed("Lê Hoàng Minh", "0912345680", "minh.le@example.com", "001201012347", "201", true));
        tenants.add(new TenantSeed("Phạm Thu Hà", "0912345681", "ha.pham@example.com", "001201012348", "202", true));
        tenants.add(new TenantSeed("Mai Phương Thảo", "0912345682", "thao.mai@example.com", "001201012349", "203",
                true));
        tenants.add(new TenantSeed("Vũ Đức Thắng", "0912345683", "thang.vu@example.com", "001201012350", "301", true));
        tenants.add(new TenantSeed("Đỗ Thị Lan", "0912345684", "lan.do@example.com", "001201012351", "302", true));
        tenants.add(new TenantSeed("Hoàng Văn Nam", "0912345685", "nam.hoang@example.com", "001201012352", "401",
                true));
        return tenants;
    }
}