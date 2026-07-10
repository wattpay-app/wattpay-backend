package com.wattpay.wattpay_backend.dto.requests;

import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AdminUserControlsUpdateRequest {
    private KycTier kycTier;
    private BigDecimal walletBalanceLimit;
}
