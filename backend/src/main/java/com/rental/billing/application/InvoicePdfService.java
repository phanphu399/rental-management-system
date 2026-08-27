package com.rental.billing.application;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import com.rental.billing.api.InvoicePdfData;
import com.rental.billing.domain.Invoice;
import com.rental.billing.domain.InvoiceLineItem;
import com.rental.billing.infrastructure.InvoiceLineItemRepository;
import com.rental.billing.infrastructure.InvoiceRepository;
import com.rental.building.domain.Building;
import com.rental.building.infrastructure.BuildingRepository;
import com.rental.common.access.AccessPolicy;
import com.rental.common.error.BuildingNotFoundException;
import com.rental.common.error.InvoiceNotFoundException;
import com.rental.common.error.RoomNotFoundException;
import com.rental.common.pdf.PdfService;
import com.rental.common.util.MoneyFormatter;
import com.rental.common.util.VietQrService;
import com.rental.contract.domain.Contract;
import com.rental.contract.domain.ContractTenant;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.contract.infrastructure.ContractTenantRepository;
import com.rental.room.domain.Room;
import com.rental.room.infrastructure.RoomRepository;
import com.rental.security.usercontext.CurrentUser;
import com.rental.tenant.domain.Tenant;
import com.rental.tenant.infrastructure.TenantRepository;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

@Service
public class InvoicePdfService {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineItemRepository invoiceLineItemRepository;
    private final ContractRepository contractRepository;
    private final ContractTenantRepository contractTenantRepository;
    private final RoomRepository roomRepository;
    private final BuildingRepository buildingRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final AccessPolicy accessPolicy;
    private final PdfService pdfService;
    private final TemplateEngine pdfTemplateEngine;
    private final VietQrService vietQrService;

    public InvoicePdfService(InvoiceRepository invoiceRepository,
            InvoiceLineItemRepository invoiceLineItemRepository,
            ContractRepository contractRepository,
            ContractTenantRepository contractTenantRepository,
            RoomRepository roomRepository,
            BuildingRepository buildingRepository,
            TenantRepository tenantRepository,
            UserRepository userRepository,
            AccessPolicy accessPolicy,
            PdfService pdfService,
            TemplateEngine pdfTemplateEngine,
            VietQrService vietQrService) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceLineItemRepository = invoiceLineItemRepository;
        this.contractRepository = contractRepository;
        this.contractTenantRepository = contractTenantRepository;
        this.roomRepository = roomRepository;
        this.buildingRepository = buildingRepository;
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.accessPolicy = accessPolicy;
        this.pdfService = pdfService;
        this.pdfTemplateEngine = pdfTemplateEngine;
        this.vietQrService = vietQrService;
    }

    @Transactional(readOnly = true)
    public byte[] generateInvoicePdf(CurrentUser caller, long invoiceId) throws Exception {
        Invoice invoice = invoiceRepository.findById(invoiceId).orElseThrow(InvoiceNotFoundException::new);
        if (caller.role() == Role.TENANT) {
            boolean isParty = contractTenantRepository.existsByContractIdAndTenantUserId(
                    invoice.getContractId(), caller.id());
            accessPolicy.assertContractVisibleForTenant(caller.id(), isParty);
        } else {
            Contract c = contractRepository.findById(invoice.getContractId())
                    .orElseThrow(com.rental.common.error.ContractNotFoundException::new);
            Room r = roomRepository.findByIdAndDeletedAtIsNull(c.getRoomId())
                    .orElseThrow(RoomNotFoundException::new);
            Building b = buildingRepository.findByIdAndDeletedAtIsNull(r.getBuildingId())
                    .orElseThrow(BuildingNotFoundException::new);
            accessPolicy.assertBuildingAccess(caller.id(), b.getOwnerId());
        }

        Contract contract = contractRepository.findById(invoice.getContractId())
                .orElseThrow(com.rental.common.error.ContractNotFoundException::new);
        Room room = roomRepository.findByIdAndDeletedAtIsNull(invoice.getRoomId())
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

        List<InvoiceLineItem> lineItems = invoiceLineItemRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        List<InvoicePdfData.LineItemInfo> lineItemInfos = lineItems.stream().map(li ->
                new InvoicePdfData.LineItemInfo(
                        li.getType().name(),
                        li.getDescription() != null ? li.getDescription() : "",
                        li.getQuantity() != null ? li.getQuantity().stripTrailingZeros().toPlainString() : "",
                        li.getUnit() != null ? li.getUnit() : "",
                        li.getUnitPrice() != null ? MoneyFormatter.formatVnd(li.getUnitPrice()) : "",
                        MoneyFormatter.formatVnd(li.getAmount())))
                .toList();

        String transferContent = "HD " + room.getRoomCode() + " T" + invoice.getBillingPeriod();
        String vietQrUrl = vietQrService.buildQrUrl(invoice.getTotal(), transferContent);

        BigDecimal outstanding = invoice.getTotal().subtract(invoice.getPaidAmount());

        InvoicePdfData data = new InvoicePdfData(
                invoice.getId().toString(),
                invoice.getBillingPeriod().toString(),
                DF.format(invoice.getIssueDate()),
                DF.format(invoice.getDueDate()),
                invoice.getStatus().name(),
                invoice.getTotal().stripTrailingZeros().toPlainString(),
                MoneyFormatter.formatVnd(invoice.getTotal()),
                MoneyFormatter.toVietnameseWords(invoice.getTotal()),
                MoneyFormatter.formatVnd(invoice.getPaidAmount()),
                outstanding.stripTrailingZeros().toPlainString(),
                MoneyFormatter.formatVnd(outstanding),
                MoneyFormatter.toVietnameseWords(outstanding),
                building.getName(),
                building.getAddressLine1(),
                building.getWard(),
                building.getDistrict(),
                building.getCity(),
                room.getRoomCode(),
                room.getFloor(),
                room.getRoomType().name(),
                room.getArea() != null ? room.getArea().stripTrailingZeros().toPlainString() : "",
                tenantName,
                tenantPhone,
                tenantEmail,
                landlord != null ? landlord.getEmail() : "",
                landlord != null ? (landlord.getPhone() != null ? landlord.getPhone() : "") : "",
                vietQrService.getAccountNo(),
                vietQrService.getBankName(),
                vietQrService.getAccountName(),
                vietQrUrl,
                transferContent,
                lineItemInfos);

        Context context = new Context();
        context.setVariable("data", data);
        String html = pdfTemplateEngine.process("invoice", context);
        return pdfService.generatePdfFromHtml(html);
    }
}
