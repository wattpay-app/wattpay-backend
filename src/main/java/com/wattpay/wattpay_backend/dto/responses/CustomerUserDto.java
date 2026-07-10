package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class CustomerUserDto {

    private Long id;
    private String email;
    private String fullName;
    private String phone;
    private boolean enabled;
    private boolean isVerified;
    private boolean hasVirtualAccount;
    private BigDecimal walletBalance;
    private LocalDateTime createdAt;

    private String bankName;
    private String accountNumber;
    private KycTier kycTier;
    private KycStatus kycStatus;
    private BigDecimal dailyOutflowLimit;
    private BigDecimal walletBalanceLimit;
    private boolean unlimitedWalletBalance;
}
