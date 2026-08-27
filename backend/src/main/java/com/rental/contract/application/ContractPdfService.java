package com.rental.contract.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import com.rental.billing.domain.UtilityRate;
import com.rental.billing.infrastructure.UtilityRateRepository;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.ContractNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.common.pdf.PdfService;
import com.rental.common.util.MoneyFormatter;
import com.rental.contract.api.ContractPdfData;
import com.rental.contract.domain.Contract;
import com.rental.contract.domain.ContractTenant;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.metering.domain.Meter;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeterType;
import com.rental.metering.infrastructure.MeterReadingRepository;
import com.rental.metering.infrastructure.MeterRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

@Service
public class ContractPdfService {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final TenantRepository tenantRepository;
    private final MeterRepository meterRepository;
    private final MeterReadingRepository meterReadingRepository;
    private final UtilityRateRepository utilityRateRepository;
    private final UserRepository userRepository;
    private final AccessPolicy accessPolicy;
    private final PdfService pdfService;
    private final TemplateEngine pdfTemplateEngine;

    public ContractPdfService(ContractRepository contractRepository,
            ContractTenantRepository contractTenantRepository, RoomRepository roomRepository,
            BuildingRepository buildingRepository, TenantRepository tenantRepository,
            MeterRepository meterRepository, MeterReadingRepository meterReadingRepository,
            UtilityRateRepository utilityRateRepository, UserRepository userRepository,
            AccessPolicy accessPolicy, PdfService pdfService, TemplateEngine pdfTemplateEngine) {
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.tenantRepository = tenantRepository;
        this.meterRepository = meterRepository;
        this.meterReadingRepository = meterReadingRepository;
        this.utilityRateRepository = utilityRateRepository;
        this.userRepository = userRepository;
        this.accessPolicy = accessPolicy;
        this.pdfService = pdfService;
        this.pdfTemplateEngine = pdfTemplateEngine;
    }

    @Transactional(readOnly = true)
    public byte[] generateContractPdf(CurrentUser caller, long contractId) throws Exception {
        Contract contract = contractRepository.findById(contractId).orElseThrow(ContractNotFoundException::new);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(contractId, caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            Room room = roomRepository.findByIdAndDeletedAtIsNull(contract.getRoomId())
                    .orElseThrow(RoomNotFoundException::new);
            Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                    .orElseThrow(BuildingNotFoundException::new);
            accessPolicy.assertBuildingAccess(caller.id(), building.getOwnerId());
        }

        Room room = roomRepository.findByIdAndDeletedAtIsNull(contract.getRoomId())
                .orElseThrow(RoomNotFoundException::new);
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                .orElseThrow(BuildingNotFoundException::new);

        User landlord = userRepository.findById(building.getOwnerId()).orElse(null);
        String landlordName = landlord != null ? landlord.getEmail() : "";
        String landlordPhone = landlord != null ? (landlord.getPhone() != null ? landlord.getPhone() : "") : "";

        List<ContractTenant> contractTenants = contractTenantRepository.findByContractId(contractId);
        List<ContractPdfData.TenantInfo> tenantInfos = contractTenants.stream().map(ct -> {
            Tenant tenant = tenantRepository.findById(ct.getTenantId()).orElse(null);
            if (tenant == null) {
                return new ContractPdfData.TenantInfo("N/A", "", "", "", ct.isLead());
            }
            return new ContractPdfData.TenantInfo(
                    tenant.getFullName(),
                    tenant.getPhone() != null ? tenant.getPhone() : "",
                    tenant.getEmail() != null ? tenant.getEmail() : "",
                    tenant.getIdNumber() != null ? tenant.getIdNumber() : "",
                    ct.isLead());
        }).toList();

        List<Meter> meters = meterRepository.findByRoomId(room.getId(),
                org.springframework.data.domain.PageRequest.of(0, 100)).getContent();
        List<ContractPdfData.MeterReadingInfo> meterReadings = meters.stream().map(m -> {
            MeterReading latest = meterReadingRepository
                    .findTopByMeterIdAndBillingPeriodBeforeOrderByBillingPeriodDesc(
                            m.getId(), java.time.YearMonth.now().plusMonths(1))
                    .orElse(null);
            String value = latest != null
                    ? latest.getValue().stripTrailingZeros().toPlainString()
                    : "0";
            String date = latest != null ? DF.format(latest.getReadingDate()) : "";
            return new ContractPdfData.MeterReadingInfo(
                    m.getMeterType().name(),
                    m.getSerialNumber(),
                    value,
                    date);
        }).toList();

        List<ContractPdfData.UtilityRateInfo> utilityRates = List.of(MeterType.ELECTRICITY, MeterType.WATER)
                .stream()
                .map(type -> {
                    UtilityRate rate = utilityRateRepository
                            .findTopByBuildingIdAndMeterTypeAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                                    building.getId(), type, java.time.YearMonth.now())
                            .orElse(null);
                    if (rate == null) {
                        return null;
                    }
                    return new ContractPdfData.UtilityRateInfo(
                            rate.getMeterType().name(),
                            rate.getRate().stripTrailingZeros().toPlainString(),
                            rate.getEffectiveFrom().toString());
                })
                .filter(r -> r != null)
                .toList();

        ContractPdfData data = new ContractPdfData(
                contract.getId().toString(),
                DF.format(contract.getStartDate()),
                DF.format(contract.getEndDate()),
                contract.getRentAmount().stripTrailingZeros().toPlainString(),
                MoneyFormatter.formatVnd(contract.getRentAmount()),
                MoneyFormatter.toVietnameseWords(contract.getRentAmount()),
                contract.getAgreedDeposit().stripTrailingZeros().toPlainString(),
                MoneyFormatter.formatVnd(contract.getAgreedDeposit()),
                MoneyFormatter.toVietnameseWords(contract.getAgreedDeposit()),
                contract.getPaymentDay(),
                contract.getStatus().name(),
                contract.getTerminatedDate() != null ? DF.format(contract.getTerminatedDate()) : "",
                contract.getTerminationReason() != null ? contract.getTerminationReason() : "",
                building.getName(),
                building.getAddressLine1(),
                building.getWard(),
                building.getDistrict(),
                building.getCity(),
                room.getRoomCode(),
                room.getFloor(),
                room.getRoomType().name(),
                room.getArea() != null ? room.getArea().stripTrailingZeros().toPlainString() : "",
                room.getBasePrice().stripTrailingZeros().toPlainString(),
                MoneyFormatter.formatVnd(room.getBasePrice()),
                landlordName,
                landlordPhone,
                tenantInfos,
                meterReadings,
                utilityRates);

        Context context = new Context();
        context.setVariable("data", data);
        String html = pdfTemplateEngine.process("contract", context);
        return pdfService.generatePdfFromHtml(html);
    }
}
