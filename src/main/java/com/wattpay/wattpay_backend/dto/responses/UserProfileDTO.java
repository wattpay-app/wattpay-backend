package com.wattpay.wattpay_backend.dto.responses;

import lombok.*;
import java.math.BigDecimal;
import java.util.List;

@Builder
@Getter @Setter
@AllArgsConstructor @NoArgsConstructor
public class UserProfileDTO {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String profileImageUrl;
    private BigDecimal walletBalance;
    private Boolean isVerified;
    private Boolean hasVirtualAccount;
    private String createdAt;
    private String fwCustomerId;
    private String bvn;
    private List<TransactionDTO> transactions;

     // ✅ Wallet info
    private String walletAccountNumber;
    private String walletAccountBank;

    private Boolean hasTransactionPin;

    private boolean pndEnabled;
    private String pndReason;
    private String riskLevel;
}