package com.rental.billing.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.billing.application.InvoicePdfService;
import com.rental.common.pdf.PdfService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/v1/invoices")
public class InvoicePdfController {

    private final InvoicePdfService invoicePdfService;
    private final PdfService pdfService;

    public InvoicePdfController(InvoicePdfService invoicePdfService, PdfService pdfService) {
        this.invoicePdfService = invoicePdfService;
        this.pdfService = pdfService;
    }

    @GetMapping("/{id}/export-pdf")
    @PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
    public void exportPdf(@CurrentUserParameter CurrentUser caller,
            @PathVariable long id,
            HttpServletResponse response) throws Exception {
        byte[] pdf = invoicePdfService.generateInvoicePdf(caller, id);
        String filename = "hoa-don-" + id + "-" + System.currentTimeMillis() + ".pdf";
        pdfService.streamPdf(pdf, filename, response);
    }
}
