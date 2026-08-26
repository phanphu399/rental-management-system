package com.rental.contract.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.common.pdf.PdfService;
import com.rental.contract.application.ContractPdfService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/v1/contracts")
public class ContractPdfController {

    private final ContractPdfService contractPdfService;
    private final PdfService pdfService;

    public ContractPdfController(ContractPdfService contractPdfService, PdfService pdfService) {
        this.contractPdfService = contractPdfService;
        this.pdfService = pdfService;
    }

    @GetMapping("/{id}/export-pdf")
    @PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
    public void exportPdf(@CurrentUserParameter CurrentUser caller,
            @PathVariable long id,
            HttpServletResponse response) throws Exception {
        byte[] pdf = contractPdfService.generateContractPdf(caller, id);
        String filename = "hop-dong-" + id + "-" + System.currentTimeMillis() + ".pdf";
        pdfService.streamPdf(pdf, filename, response);
    }
}
