package com.rental.billing.api;

import java.util.List;

public record InvoicePdfData(
        String invoiceId,
        String billingPeriod,
        String issueDate,
        String dueDate,
        String status,
        String total,
        String totalVnd,
        String totalInWords,
        String paidAmount,
        String outstanding,
        String outstandingVnd,
        String outstandingInWords,
        String buildingName,
        String buildingAddress,
        String buildingWard,
        String buildingDistrict,
        String buildingCity,
        String roomCode,
        int floor,
        String roomType,
        String area,
        String tenantName,
        String tenantPhone,
        String tenantEmail,
        String landlordName,
        String landlordPhone,
        String bankAccount,
        String bankName,
        String accountName,
        String vietQrUrl,
        String transferContent,
        List<LineItemInfo> lineItems
) {
    public record LineItemInfo(
            String type,
            String description,
            String quantity,
            String unit,
            String unitPrice,
            String amount
    ) {
    }
}
