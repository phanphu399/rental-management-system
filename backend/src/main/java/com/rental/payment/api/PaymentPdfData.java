package com.rental.payment.api;

import java.util.List;

public record PaymentPdfData(
        String paymentId,
        String amount,
        String amountVnd,
        String amountInWords,
        String method,
        String status,
        String isReversed,
        String reference,
        String notes,
        String paymentDate,
        String contractId,
        String buildingName,
        String buildingAddress,
        String buildingWard,
        String buildingDistrict,
        String buildingCity,
        String roomCode,
        int floor,
        String roomType,
        String tenantName,
        String tenantPhone,
        String tenantEmail,
        String landlordName,
        String landlordPhone,
        List<AllocationInfo> allocations
) {
    public record AllocationInfo(String invoiceId, String invoicePeriod, String amount, String amountVnd) {
    }
}
