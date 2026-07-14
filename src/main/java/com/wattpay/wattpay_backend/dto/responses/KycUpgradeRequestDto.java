package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.dto.Enums.KycUpgradeRequestStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
@AllArgsConstructor
public class KycUpgradeRequestDto {
    private Long id;
    private Long userId;
    private String email;
    private String fullName;
    private String phone;
    private KycTier currentTier;
    private KycTier requestedTier;
    private BigDecimal currentWalletBalanceLimit;
    private BigDecimal requestedWalletBalanceLimit;
    private KycUpgradeRequestStatus status;
    private String idDocumentUrl;
    private String proofOfAddressUrl;
    private String requestNote;
    private String adminNote;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
