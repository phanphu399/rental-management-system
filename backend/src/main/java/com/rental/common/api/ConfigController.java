package com.rental.common.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.common.util.VietQrService;

/**
 * Client-facing runtime configuration. Payment details (bank/VietQR) are set
 * at deploy time via environment variables and served here instead of being
 * baked into the frontend bundle.
 */
@RestController
@RequestMapping("/api/v1/config")
public class ConfigController {

    private final VietQrService vietQrService;

    public ConfigController(VietQrService vietQrService) {
        this.vietQrService = vietQrService;
    }

    @GetMapping("/vietqr")
    public VietQrConfigResponse vietQr() {
        return new VietQrConfigResponse(
                vietQrService.getBankId(),
                vietQrService.getBankName(),
                vietQrService.getAccountNo(),
                vietQrService.getAccountName(),
                vietQrService.isConfigured());
    }

    public record VietQrConfigResponse(
            String bankId,
            String bankName,
            String accountNo,
            String accountName,
            boolean configured
    ) {
    }
}