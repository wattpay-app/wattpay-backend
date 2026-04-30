package com.wattpay.wattpay_backend.dto.responses;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class ReferralProfileDTO {
    private String referralCode;
    private BigDecimal referralRewardBalance;
    private Long totalReferrals;
}