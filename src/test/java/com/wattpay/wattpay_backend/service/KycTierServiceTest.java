package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.config.KycTierProperties;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.model.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KycTierServiceTest {

    private final KycTierService service = new KycTierService(
            null,
            null,
            null,
            new KycTierProperties(),
            null
    );

    @Test
    void defaultsUserWithoutVerifiedIdentityToTierOne() {
        User user = User.builder().build();

        assertThat(service.evaluateEligibleTier(user)).isEqualTo(KycTier.TIER_1);
    }

    @Test
    void assignsTierTwoWhenBvnOrNinExists() {
        User user = User.builder().bvn("22337942293").build();

        assertThat(service.evaluateEligibleTier(user)).isEqualTo(KycTier.TIER_2);
    }

    @Test
    void assignsTierThreeOnlyWhenFullComplianceFlagsArePresent() {
        User user = User.builder()
                .bvnVerified(true)
                .ninVerified(true)
                .idDocumentVerified(true)
                .proofOfAddressVerified(true)
                .complianceApproved(true)
                .build();

        assertThat(service.evaluateEligibleTier(user)).isEqualTo(KycTier.TIER_3);
    }
}
