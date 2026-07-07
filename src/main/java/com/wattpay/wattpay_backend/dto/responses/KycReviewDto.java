package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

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
    private String riskLevel;
    private String profileImageUrl;
    private LocalDateTime createdAt;
}
