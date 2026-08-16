package com.rental.payment.api;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.rental.common.error.IdempotencyKeyInvalidException;
import com.rental.payment.application.PaymentService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Payment API (approved Phase 6 decisions). Recording is LANDLORD-only and
 * ownership-scoped, idempotent via the optional Idempotency-Key header (a
 * replay returns the stored payment 200; a reused key with a different payload
 * is a 409 PAYMENT_IDEMPOTENCY_CONFLICT). Reads are role-aware. There is no
 * full payment PUT: recording is create-only and corrections go through an
 * explicit, audited reversal.
 */
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('LANDLORD','TENANT')")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/payments")
    @PreAuthorize("hasRole('LANDLORD')")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse record(@CurrentUserParameter CurrentUser caller,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody RecordPaymentRequest request) {
        return paymentService.record(caller, request, parseKey(idempotencyKey));
    }

    @PostMapping("/payments/{id}/reverse")
    @PreAuthorize("hasRole('LANDLORD')")
    public PaymentResponse reverse(@CurrentUserParameter CurrentUser caller, @PathVariable long id,
            @Valid @RequestBody ReversePaymentRequest request) {
        return paymentService.reverse(caller, id, request);
    }

    @GetMapping("/payments/{id}")
    public PaymentResponse get(@CurrentUserParameter CurrentUser caller, @PathVariable long id) {
        return paymentService.get(caller, id);
    }

    @GetMapping("/contracts/{contractId}/payments")
    public Page<PaymentResponse> listByContract(@CurrentUserParameter CurrentUser caller,
            @PathVariable long contractId, @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return paymentService.listByContract(caller, contractId, pageable);
    }

    @GetMapping("/invoices/{invoiceId}/payments")
    public List<PaymentResponse> listByInvoice(@CurrentUserParameter CurrentUser caller,
            @PathVariable long invoiceId) {
        return paymentService.listByInvoice(caller, invoiceId);
    }

    private UUID parseKey(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(header.trim());
        } catch (IllegalArgumentException e) {
            throw new IdempotencyKeyInvalidException();
        }
    }
}