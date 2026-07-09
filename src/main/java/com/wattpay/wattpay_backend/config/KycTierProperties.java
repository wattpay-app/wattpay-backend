package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

@Configuration
@ConfigurationProperties(prefix = "kyc.tiers")
public class KycTierProperties {

    private Map<KycTier, TierLimit> limits = defaultLimits();

    public Map<KycTier, TierLimit> getLimits() {
        return limits;
    }

    public void setLimits(Map<KycTier, TierLimit> limits) {
        this.limits = limits;
    }

    public TierLimit limitFor(KycTier tier) {
        return limits.getOrDefault(tier, defaultLimits().get(KycTier.TIER_1));
    }

    private static Map<KycTier, TierLimit> defaultLimits() {
        Map<KycTier, TierLimit> defaults = new EnumMap<>(KycTier.class);
        defaults.put(KycTier.TIER_1, new TierLimit(BigDecimal.valueOf(50_000), null));
        defaults.put(KycTier.TIER_2, new TierLimit(BigDecimal.valueOf(200_000), null));
        defaults.put(KycTier.TIER_3, new TierLimit(BigDecimal.valueOf(5_000_000), null));
        return defaults;
    }

    public static class TierLimit {
        private BigDecimal dailyOutflowLimit;
        private BigDecimal walletBalanceLimit;

        public TierLimit() {
        }

        public TierLimit(BigDecimal dailyOutflowLimit, BigDecimal walletBalanceLimit) {
            this.dailyOutflowLimit = dailyOutflowLimit;
            this.walletBalanceLimit = walletBalanceLimit;
        }

        public BigDecimal getDailyOutflowLimit() {
            return dailyOutflowLimit;
        }

        public void setDailyOutflowLimit(BigDecimal dailyOutflowLimit) {
            this.dailyOutflowLimit = dailyOutflowLimit;
        }

        public BigDecimal getWalletBalanceLimit() {
            return walletBalanceLimit;
        }

        public void setWalletBalanceLimit(BigDecimal walletBalanceLimit) {
            this.walletBalanceLimit = walletBalanceLimit;
        }
    }
}
