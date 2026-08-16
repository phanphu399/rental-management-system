package com.rental.billing.api;

import java.time.YearMonth;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.rental.billing.application.InvoiceGenerationService;
import com.rental.billing.application.InvoiceService;
import com.rental.billing.domain.InvoiceStatus;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Invoice API (spec section 18, approved Phase 5 decisions). Writes are
 * LANDLORD-only for buildings they own; reads are role-aware (LANDLORD own
 * buildings, TENANT contracts where they are a party). Generation is
 * idempotent per contract/period. There is deliberately no full invoice PUT:
 * DRAFT edits go through the scoped line-item and regenerate endpoints, so no
 * arbitrary total mutation is possible.
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final InvoiceGenerationService generationService;

    public InvoiceController(InvoiceService invoiceService, InvoiceGenerationService generationService) {
        this.invoiceService = invoiceService;
        this.generationService = generationService;
    }

    @PostMapping("/invoices/generate")
    @PreAuthorize("hasRole('LANDLORD')")
    public GenerateInvoicesResponse generate(@CurrentUserParameter CurrentUser caller,
            @Valid @RequestBody GenerateInvoicesRequest request) {
        return generationService.generate(caller, request);
    }

    @GetMapping("/invoices")
    public Page<InvoiceResponse> list(@CurrentUserParameter CurrentUser caller,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingPeriod,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) Long buildingId,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long contractId,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return invoiceService.list(caller,
                new InvoiceListQuery(billingPeriod, status, buildingId, roomId, tenantId, contractId), pageable);
    }

    @GetMapping("/invoices/{id}")
    public InvoiceResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return invoiceService.get(caller, id);
    }

    @GetMapping("/contracts/{contractId}/invoices")
    public Page<InvoiceResponse> listByContract(@CurrentUserParameter CurrentUser caller,
            @PathVariable long contractId, @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return invoiceService.listByContract(caller, contractId, pageable);
    }

    @PostMapping("/invoices/{id}/issue")
    @PreAuthorize("hasRole('LANDLORD')")
    public InvoiceResponse issue(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return invoiceService.issue(caller, id);
    }

    @PostMapping("/invoices/{id}/cancel")
    @PreAuthorize("hasRole('LANDLORD')")
    public InvoiceResponse cancel(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody CancelInvoiceRequest request) {
        return invoiceService.cancel(caller, id, request);
    }

    @PostMapping("/invoices/{id}/regenerate")
    @PreAuthorize("hasRole('LANDLORD')")
    public InvoiceResponse regenerate(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return invoiceService.regenerate(caller, id);
    }

    @PostMapping("/invoices/{id}/line-items")
    @PreAuthorize("hasRole('LANDLORD')")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse addLineItem(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody AddLineItemRequest request) {
        return invoiceService.addLineItem(caller, id, request);
    }

    @PutMapping("/invoices/{id}/line-items/{lineItemId}")
    @PreAuthorize("hasRole('LANDLORD')")
    public InvoiceResponse updateLineItem(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @PathVariable long lineItemId, @Valid @RequestBody UpdateLineItemRequest request) {
        return invoiceService.updateLineItem(caller, id, lineItemId, request);
    }

    @DeleteMapping("/invoices/{id}/line-items/{lineItemId}")
    @PreAuthorize("hasRole('LANDLORD')")
    public InvoiceResponse deleteLineItem(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @PathVariable long lineItemId) {
        return invoiceService.deleteLineItem(caller, id, lineItemId);
    }
}
