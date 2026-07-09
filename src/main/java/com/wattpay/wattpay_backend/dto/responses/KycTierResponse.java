package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class KycTierResponse {
    private KycTier tier;
    private KycStatus status;
    private BigDecimal dailyOutflowLimit;
    private BigDecimal amountUsedToday;
    private BigDecimal remainingDailyLimit;
    private BigDecimal walletBalanceLimit;
    private boolean unlimitedWalletBalance;
    private BigDecimal currentBalance;
    private List<String> upgradeRequirements;
}
