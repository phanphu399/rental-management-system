package com.rental.payment.api;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.rental.payment.domain.PaymentMethod;

/**
 * Record a payment against a contract (approved Phase 6 decisions). The payment
 * is contract-scoped and must be fully allocated. Allocation is driven either
 * by explicit {@code allocations} (restricted exactly, no spill) or by
 * {@code invoiceIds} (subset waterfall) or, when neither is given, by the
 * default waterfall over all outstanding payable invoices of the contract.
 * amount is whole VND (string); fractional amounts are rejected by the service.
 */
public record RecordPaymentRequest(
        @NotNull Long contractId,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$") String amount,
        @NotNull PaymentMethod method,
        @NotNull LocalDate paymentDate,
        @Size(max = 255) String reference,
        @Size(max = 500) String notes,
        List<Long> invoiceIds,
        List<@Valid AllocationRequest> allocations) {

    public record AllocationRequest(
            @NotNull Long invoiceId,
            @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$") String amount) {
    }
}