package com.rental.payment.application;

import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.billing.domain.Invoice;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.PaymentNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.common.pdf.PdfService;
import com.rental.common.util.MoneyFormatter;
import com.rental.contract.domain.Contract;
import com.rental.contract.domain.ContractTenant;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.payment.api.PaymentPdfData;
import com.rental.payment.domain.Payment;
import com.rental.payment.domain.PaymentAllocation;
import com.rental.payment.infrastructure.PaymentAllocationRepository;
import com.rental.payment.infrastructure.PaymentRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

@Service
public class PaymentPdfService {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final InvoiceRepository invoiceRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final AccessPolicy accessPolicy;
    private final PdfService pdfService;
    private final TemplateEngine pdfTemplateEngine;

    public PaymentPdfService(PaymentRepository paymentRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            ContractRepository contractRepository,
            ContractTenantRepository contractTenantRepository,
            InvoiceRepository invoiceRepository,
            RoomRepository roomRepository,
            BuildingRepository buildingRepository,
            TenantRepository tenantRepository,
            UserRepository userRepository,
            AccessPolicy accessPolicy,
            PdfService pdfService,
            TemplateEngine pdfTemplateEngine) {
        this.paymentRepository = paymentRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.invoiceRepository = invoiceRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.accessPolicy = accessPolicy;
        this.pdfService = pdfService;
        this.pdfTemplateEngine = pdfTemplateEngine;
    }

    @Transactional(readOnly = true)
    public byte[] generatePaymentPdf(CurrentUser caller, long paymentId) throws Exception {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow(PaymentNotFoundException::new);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(
                    payment.getContractId(), caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            Contract contract = contractRepository.findById(payment.getContractId())
                    .orElseThrow(com.rental.common.error.ContractNotFoundException::new);
            Room r = roomRepository.findByIdAndDeletedAtIsNull(contract.getRoomId())
                    .orElseThrow(RoomNotFoundException::new);
            Building b = buildingRepository.findByIdAndDeletedAtIsNull(r.getBuildingId())
                    .orElseThrow(BuildingNotFoundException::new);
            accessPolicy.assertBuildingAccess(caller.id(), b.getOwnerId());
        }

        Contract contract = contractRepository.findById(payment.getContractId())
                .orElseThrow(com.rental.common.error.ContractNotFoundException::new);
        Room room = roomRepository.findByIdAndDeletedAtIsNull(contract.getRoomId())
                .orElseThrow(RoomNotFoundException::new);
        Building building = buildingRepository.findByIdAndDeletedAtIsNull(room.getBuildingId())
                .orElseThrow(BuildingNotFoundException::new);

        User landlord = userRepository.findById(building.getOwnerId()).orElse(null);

        String tenantName = "";
        String tenantPhone = "";
        String tenantEmail = "";
        List<ContractTenant> cts = contractTenantRepository.findByContractId(contract.getId());
        if (!cts.isEmpty()) {
            Tenant t = tenantRepository.findById(cts.get(0).getTenantId()).orElse(null);
            if (t != null) {
                tenantName = t.getFullName();
                tenantPhone = t.getPhone() != null ? t.getPhone() : "";
                tenantEmail = t.getEmail() != null ? t.getEmail() : "";
            }
        }

        List<PaymentAllocation> allocations = paymentAllocationRepository.findByPaymentIdOrderByIdAsc(paymentId);
        List<PaymentPdfData.AllocationInfo> allocationInfos = allocations.stream().map(a -> {
            Invoice inv = invoiceRepository.findById(a.getInvoiceId()).orElse(null);
            String period = inv != null ? inv.getBillingPeriod().toString() : "";
            return new PaymentPdfData.AllocationInfo(
                    a.getInvoiceId().toString(),
                    period,
                    a.getAmount().stripTrailingZeros().toPlainString(),
                    MoneyFormatter.formatVnd(a.getAmount()));
        }).toList();

        PaymentPdfData data = new PaymentPdfData(
                payment.getId().toString(),
                payment.getAmount().stripTrailingZeros().toPlainString(),
                MoneyFormatter.formatVnd(payment.getAmount()),
                MoneyFormatter.toVietnameseWords(payment.getAmount()),
                payment.getMethod().name(),
                payment.getStatus().name(),
                payment.isReversed() ? "ĐÃ HOÀN TÁC" : "",
                payment.getReference() != null ? payment.getReference() : "",
                payment.getNotes() != null ? payment.getNotes() : "",
                DF.format(payment.getPaymentDate()),
                contract.getId().toString(),
                building.getName(),
                building.getAddressLine1(),
                building.getWard(),
                building.getDistrict(),
                building.getCity(),
                room.getRoomCode(),
                room.getFloor(),
                room.getRoomType().name(),
                tenantName,
                tenantPhone,
                tenantEmail,
                landlord != null ? landlord.getEmail() : "",
                landlord != null ? (landlord.getPhone() != null ? landlord.getPhone() : "") : "",
                allocationInfos);

        Context context = new Context();
        context.setVariable("data", data);
        String html = pdfTemplateEngine.process("payment-receipt", context);
        return pdfService.generatePdfFromHtml(html);
    }
}
