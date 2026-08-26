package com.rental.payment.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.common.pdf.PdfService;
import com.rental.payment.application.PaymentPdfService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentPdfController {

    private final PaymentPdfService paymentPdfService;
    private final PdfService pdfService;

    public PaymentPdfController(PaymentPdfService paymentPdfService, PdfService pdfService) {
        this.paymentPdfService = paymentPdfService;
        this.pdfService = pdfService;
    }

    @GetMapping("/{id}/export-pdf")
    @PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
    public void exportPdf(@CurrentUserParameter CurrentUser caller,
            @PathVariable long id,
            HttpServletResponse response) throws Exception {
        byte[] pdf = paymentPdfService.generatePaymentPdf(caller, id);
        String filename = "phieu-thu-" + id + "-" + System.currentTimeMillis() + ".pdf";
        pdfService.streamPdf(pdf, filename, response);
    }
}
