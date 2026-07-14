package com.wattpay.wattpay_backend.dto.requests;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class AdminKycUpgradeReviewRequest {
    private boolean approved;
    private BigDecimal walletBalanceLimit;
    private String note;
}
