package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.config.KycTierProperties;
import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.dto.responses.KycRequirementsResponse;
import com.wattpay.wattpay_backend.dto.responses.KycTierResponse;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.service.Admin.AdminAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class KycTierService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final KycTierProperties kycTierProperties;
    private final AdminAuditLogService adminAuditLogService;

    public KycTier resolveTier(User user) {
        return user.getKycTier() != null ? user.getKycTier() : KycTier.TIER_1;
    }

    public KycStatus resolveStatus(User user) {
        return user.getKycStatus() != null ? user.getKycStatus() : KycStatus.PENDING;
    }

    public KycTier evaluateEligibleTier(User user) {
        boolean hasBvn = user.isBvnVerified() || hasText(user.getBvn());
        boolean hasNin = user.isNinVerified() || hasText(user.getNin());

        if (hasBvn && hasNin && user.isIdDocumentVerified()
                && user.isProofOfAddressVerified() && user.isComplianceApproved()) {
            return KycTier.TIER_3;
        }

        if (hasBvn || hasNin) {
            return KycTier.TIER_2;
        }

        return KycTier.TIER_1;
    }

    @Transactional
    public User recalculate(User user, String actorEmail) {
        KycTier oldTier = resolveTier(user);
        KycTier newTier = evaluateEligibleTier(user);

        user.setKycTier(newTier);
        user.setKycStatus(newTier == KycTier.TIER_1 ? KycStatus.PENDING : KycStatus.VERIFIED);
        user.setTierUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);

        if (oldTier != newTier) {
            adminAuditLogService.record(
                    actorEmail != null ? actorEmail : "system",
                    "KYC_TIER_CHANGED",
                    "USER",
                    String.valueOf(user.getId()),
                    "KYC tier changed from " + oldTier + " to " + newTier,
                    "{\"oldTier\":\"" + oldTier + "\",\"newTier\":\"" + newTier + "\"}"
            );
        }

        return saved;
    }

    @Transactional
    public void backfillMissingTiers() {
        userRepository.findAll().stream()
                .filter(user -> user.getKycTier() == null || user.getKycStatus() == null || user.getTierUpdatedAt() == null)
                .forEach(user -> recalculate(user, "system"));
    }

    public KycTierResponse tierResponse(User user) {
        KycTier tier = resolveTier(user);
        KycTierProperties.TierLimit limit = kycTierProperties.limitFor(tier);
        BigDecimal usedToday = getSuccessfulOutflowToday(user);
        BigDecimal dailyLimit = limit.getDailyOutflowLimit();
        BigDecimal walletBalanceLimit = user.getWalletBalanceLimit() != null
                ? user.getWalletBalanceLimit()
                : limit.getWalletBalanceLimit();
        BigDecimal remaining = dailyLimit.subtract(usedToday).max(BigDecimal.ZERO);
        BigDecimal balance = walletRepository.findByUserId(user.getId())
                .map(Wallet::getBalance)
                .orElse(user.getWalletBalance() != null ? user.getWalletBalance() : BigDecimal.ZERO);

        return KycTierResponse.builder()
                .tier(tier)
                .status(resolveStatus(user))
                .dailyOutflowLimit(dailyLimit)
                .amountUsedToday(usedToday)
                .remainingDailyLimit(remaining)
                .walletBalanceLimit(walletBalanceLimit)
                .unlimitedWalletBalance(walletBalanceLimit == null)
                .currentBalance(balance)
                .upgradeRequirements(requirementsForNextTier(tier).getRequirements())
                .build();
    }

    public KycRequirementsResponse requirementsForNextTier(KycTier currentTier) {
        if (currentTier == KycTier.TIER_3) {
            return KycRequirementsResponse.builder()
                    .currentTier(currentTier)
                    .highestTier(true)
                    .requirements(List.of())
                    .build();
        }

        KycTier nextTier = currentTier == KycTier.TIER_1 ? KycTier.TIER_2 : KycTier.TIER_3;
        List<String> requirements = nextTier == KycTier.TIER_2
                ? List.of("Verify your NIN or BVN", "Complete selfie/liveness verification if requested", "Verify your residential address")
                : List.of("Verify both NIN and BVN where available", "Upload a government-issued ID", "Submit proof of address", "Complete compliance review");

        return KycRequirementsResponse.builder()
                .currentTier(currentTier)
                .nextTier(nextTier)
                .highestTier(false)
                .requirements(requirements)
                .build();
    }

    public BigDecimal getSuccessfulOutflowToday(User user) {
        LocalDate today = LocalDate.now();
        BigDecimal total = transactionRepository.sumSuccessfulDebitAmountBetween(
                user,
                today.atStartOfDay(),
                today.plusDays(1).atStartOfDay()
        );
        return total != null ? total : BigDecimal.ZERO;
    }

    public String actor(Authentication authentication) {
        return authentication != null ? authentication.getName() : "system";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
