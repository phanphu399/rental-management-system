package com.rental.maintenance.application;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.MaintenanceRequestNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.common.pdf.PdfService;
import com.rental.common.util.MoneyFormatter;
import com.rental.contract.domain.ContractTenant;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.maintenance.api.MaintenancePdfData;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.infrastructure.MaintenanceRequestRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

@Service
public class MaintenancePdfService {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final AccessPolicy accessPolicy;
    private final PdfService pdfService;
    private final TemplateEngine pdfTemplateEngine;

    public MaintenancePdfService(MaintenanceRequestRepository maintenanceRequestRepository,
            RoomRepository roomRepository,
            BuildingRepository buildingRepository,
            TenantRepository tenantRepository,
            UserRepository userRepository,
            ContractTenantRepository contractTenantRepository,
            AccessPolicy accessPolicy,
            PdfService pdfService,
            TemplateEngine pdfTemplateEngine) {
        this.maintenanceRequestRepository = maintenanceRequestRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.accessPolicy = accessPolicy;
        this.pdfService = pdfService;
        this.pdfTemplateEngine = pdfTemplateEngine;
    }

    @Transactional(readOnly = true)
    public byte[] generateMaintenancePdf(CurrentUser caller, long requestId) throws Exception {
        MaintenanceRequest request = maintenanceRequestRepository.findById(requestId)
                .orElseThrow(MaintenanceRequestNotFoundException::new);

        Room room = roomRepository.findByIdAndDeletedAtIsNull(request.getRoomId())
                .orElseThrow(RoomNotFoundException::new);
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                .orElseThrow(BuildingNotFoundException::new);

        if (caller.role() == Role.TENANT) {
            boolean roomInContract = contractTenantRepository.existsByRoomIdAndTenantUserId(
                    request.getRoomId(), caller.id());
            accessPolicy.assertMaintenanceVisibleForTenant(caller.id(), roomInContract);
        } else {
            accessPolicy.assertMaintenanceManage(caller.id(), building.getOwnerId());
        }

        String submitterName = "";
        String submitterPhone = "";
        String submitterEmail = "";
        if (request.getSubmittedByTenantId() != null) {
            Tenant tenant = tenantRepository.findById(request.getSubmittedByTenantId()).orElse(null);
            if (tenant != null) {
                submitterName = tenant.getFullName();
                submitterPhone = tenant.getPhone() != null ? tenant.getPhone() : "";
                submitterEmail = tenant.getEmail() != null ? tenant.getEmail() : "";
            }
        }

        String assignedToName = "";
        String assignedToEmail = "";
        if (request.getAssignedTo() != null) {
            User assignedUser = userRepository.findById(request.getAssignedTo()).orElse(null);
            if (assignedUser != null) {
                assignedToName = assignedUser.getEmail();
                assignedToEmail = assignedUser.getEmail();
            }
        }

        String categoryLabel = switch (request.getCategory()) {
            case PLUMBING -> "Sửa chữa hệ thống nước";
            case ELECTRICAL -> "Sửa chữa hệ thống điện";
            case AIR_CONDITIONING -> "Sửa chữa điều hòa";
            case APPLIANCE -> "Sửa chữa thiết bị";
            case STRUCTURAL -> "Sửa chữa kết cấu";
            case OTHER -> "Khác";
        };
        String priorityLabel = switch (request.getPriority()) {
            case HIGH -> "Cao";
            case MEDIUM -> "Trung bình";
            case LOW -> "Thấp";
        };
        String statusLabel = switch (request.getStatus()) {
            case SUBMITTED -> "Đã gửi";
            case ASSIGNED -> "Đã phân công";
            case IN_PROGRESS -> "Đang xử lý";
            case COMPLETED -> "Hoàn thành";
            case REJECTED -> "Từ chối";
            case CANCELLED -> "Đã hủy";
        };

        String cost = request.getCost() != null ? request.getCost().stripTrailingZeros().toPlainString() : "";
        String costVnd = request.getCost() != null ? MoneyFormatter.formatVnd(request.getCost()) : "";
        String costInWords = request.getCost() != null ? MoneyFormatter.toVietnameseWords(request.getCost()) : "";

        String landlordName = "";
        String landlordPhone = "";
        if (building != null) {
            User landlordUser = userRepository.findById(building.getOwnerId()).orElse(null);
            landlordName = landlordUser != null ? landlordUser.getEmail() : "";
            landlordPhone = landlordUser != null && landlordUser.getPhone() != null ? landlordUser.getPhone() : "";
        }

        MaintenancePdfData data = new MaintenancePdfData(
                request.getId().toString(),
                request.getCategory().name(),
                categoryLabel,
                request.getPriority().name(),
                priorityLabel,
                request.getDescription(),
                request.getStatus().name(),
                statusLabel,
                cost,
                costVnd,
                costInWords,
                request.isChargeToTenant(),
                request.isChargeToTenant() ? "Có" : "Không",
                request.getStatusReason() != null ? request.getStatusReason() : "",
                request.getResolvedAt() != null ? DF.format(request.getResolvedAt()) : "",
                DF.format(LocalDate.ofInstant(request.getCreatedAt(), ZoneId.systemDefault())),
                building.getName(),
                building.getAddressLine1(),
                building.getWard(),
                building.getDistrict(),
                building.getCity(),
                room.getRoomCode(),
                room.getFloor(),
                room.getRoomType().name(),
                submitterName,
                submitterPhone,
                submitterEmail,
                assignedToName,
                assignedToEmail,
                landlordName,
                landlordPhone);

        Context context = new Context();
        context.setVariable("data", data);
        String html = pdfTemplateEngine.process("maintenance-report", context);
        return pdfService.generatePdfFromHtml(html);
    }
}
