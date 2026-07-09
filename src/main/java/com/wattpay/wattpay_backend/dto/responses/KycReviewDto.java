package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;

@Data
@AllArgsConstructor
public class KycReviewDto {
    private Long userId;
    private String email;
    private String fullName;
    private String phone;
    private boolean verified;
    private boolean enabled;
    private boolean hasBvn;
    private boolean hasNin;
    private KycTier kycTier;
    private KycStatus kycStatus;
    private boolean ninVerified;
    private boolean bvnVerified;
    private boolean addressVerified;
    private boolean selfieVerified;
    private boolean idDocumentVerified;
    private boolean proofOfAddressVerified;
    private boolean complianceApproved;
    private LocalDateTime tierUpdatedAt;
    private String riskLevel;
    private String profileImageUrl;
    private LocalDateTime createdAt;
}
