package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.service.KycTierService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KycTierBackfillRunner implements ApplicationRunner {

    private final KycTierService kycTierService;

    @Override
    public void run(ApplicationArguments args) {
        kycTierService.backfillMissingTiers();
    }
}
