package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.config.KycTierProperties;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.exception.CustomException;
import com.wattpay.wattpay_backend.model.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KycLimitValidationServiceTest {

    private final TestKycTierService kycTierService = new TestKycTierService();
    private final KycLimitValidationService service = new KycLimitValidationService(
            kycTierService,
            new KycTierProperties()
    );

    @Test
    void rejectsDailyOutflowAboveTierLimit() {
        User user = User.builder().kycTier(KycTier.TIER_1).build();
        kycTierService.tier = KycTier.TIER_1;
        kycTierService.usedToday = BigDecimal.valueOf(45_000);

        assertThatThrownBy(() -> service.validateDailyOutflow(user, BigDecimal.valueOf(6_000)))
                .isInstanceOf(CustomException.class)
                .hasMessageContaining("daily outflow limit");
    }

    private static class TestKycTierService extends KycTierService {
        private KycTier tier = KycTier.TIER_1;
        private BigDecimal usedToday = BigDecimal.ZERO;

        TestKycTierService() {
            super(null, null, null, new KycTierProperties(), null);
        }

        @Override
        public KycTier resolveTier(User user) {
            return tier;
        }

        @Override
        public BigDecimal getSuccessfulOutflowToday(User user) {
            return usedToday;
        }
    }
}
