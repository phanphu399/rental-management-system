package com.rental.contract.api;

import java.util.List;

public record ContractPdfData(
        String contractId,
        String startDate,
        String endDate,
        String rentAmount,
        String rentAmountVnd,
        String rentAmountWords,
        String agreedDeposit,
        String depositVnd,
        String depositWords,
        int paymentDay,
        String status,
        String terminationDate,
        String terminationReason,
        String buildingName,
        String buildingAddress,
        String buildingWard,
        String buildingDistrict,
        String buildingCity,
        String roomCode,
        int floor,
        String roomType,
        String area,
        String basePrice,
        String basePriceVnd,
        String landlordName,
        String landlordPhone,
        List<TenantInfo> tenants,
        List<MeterReadingInfo> meterReadings,
        List<UtilityRateInfo> utilityRates
) {
    public record TenantInfo(String fullName, String phone, String email, String idNumber, boolean isLead) {
    }

    public record MeterReadingInfo(String meterType, String serialNumber, String currentValue, String readingDate) {
    }

    public record UtilityRateInfo(String meterType, String rate, String effectiveFrom) {
    }
}
