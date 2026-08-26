package com.rental.common.util;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Generates VietQR (Napas 24/7) image URLs for bank transfer.
 * Uses the img.vietqr.io CDN for QR code rendering.
 */
@Component
public class VietQrService {

    private final String bankId;
    private final String accountNo;
    private final String accountName;

    public VietQrService(
            @Value("${app.vietqr.bank-id:STB}") String bankId,
            @Value("${app.vietqr.account-no:070136262120}") String accountNo,
            @Value("${app.vietqr.account-name:PHAN MY PHU}") String accountName) {
        this.bankId = bankId;
        this.accountNo = accountNo;
        this.accountName = accountName;
    }

    /**
     * Build a VietQR image URL for the given amount and transfer description.
     *
     * @param amount      the payment amount
     * @param description the transfer note (e.g. "HD A101 T2026-01")
     * @return full URL to the QR image
     */
    public String buildQrUrl(BigDecimal amount, String description) {
        String encodedDesc = URLEncoder.encode(description, StandardCharsets.UTF_8);
        String encodedName = URLEncoder.encode(accountName, StandardCharsets.UTF_8);
        return String.format(
                "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%s&addInfo=%s&accountName=%s",
                bankId, accountNo,
                amount.stripTrailingZeros().toPlainString(),
                encodedDesc,
                encodedName);
    }

    public String getBankId() {
        return bankId;
    }

    public String getAccountNo() {
        return accountNo;
    }

    public String getAccountName() {
        return accountName;
    }
}
