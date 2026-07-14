package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class AdminReferralMonitorDto {
    private Long userId;
    private String email;
    private String fullName;
    private String phone;
    private String referralCode;
    private BigDecimal referralRewardBalance;
    private Long totalReferrals;
    private Long qualifiedReferrals;
    private Integer referralMilestonesPaid;
    private Integer eligibleMilestones;
    private Integer unpaidMilestones;
    private Integer nextMilestoneRemaining;
    private BigDecimal nextMilestoneReward;
    private LocalDateTime joinedAt;
    private List<ReferredUserDto> referredUsers;

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ReferredUserDto {
        private Long userId;
        private String email;
        private String fullName;
        private String phone;
        private Boolean qualified;
        private LocalDateTime joinedAt;
    }
}
