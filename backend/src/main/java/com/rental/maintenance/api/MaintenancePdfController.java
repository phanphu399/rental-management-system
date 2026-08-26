package com.rental.maintenance.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.common.pdf.PdfService;
import com.rental.maintenance.application.MaintenancePdfService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/v1/maintenance")
public class MaintenancePdfController {

    private final MaintenancePdfService maintenancePdfService;
    private final PdfService pdfService;

    public MaintenancePdfController(MaintenancePdfService maintenancePdfService, PdfService pdfService) {
        this.maintenancePdfService = maintenancePdfService;
        this.pdfService = pdfService;
    }

    @GetMapping("/{id}/export-pdf")
    @PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
    public void exportPdf(@CurrentUserParameter CurrentUser caller,
            @PathVariable long id,
            HttpServletResponse response) throws Exception {
        byte[] pdf = maintenancePdfService.generateMaintenancePdf(caller, id);
        String filename = "phieu-sua-chua-" + id + "-" + System.currentTimeMillis() + ".pdf";
        pdfService.streamPdf(pdf, filename, response);
    }
}
