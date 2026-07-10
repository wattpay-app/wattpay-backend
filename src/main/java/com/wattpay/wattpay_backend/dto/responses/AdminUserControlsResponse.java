package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class AdminUserControlsResponse {
    private Long userId;
    private String email;
    private KycTier kycTier;
    private KycStatus kycStatus;
    private BigDecimal walletBalance;
    private BigDecimal walletBalanceLimit;
    private boolean unlimitedWalletBalance;
    private String message;
}
