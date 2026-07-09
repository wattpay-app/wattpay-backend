package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.config.KycTierProperties;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.exception.CustomException;
import com.wattpay.wattpay_backend.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class KycLimitValidationService {

    private final KycTierService kycTierService;
    private final KycTierProperties kycTierProperties;

    public void validateDailyOutflow(User user, BigDecimal debitAmount) {
        KycTier tier = kycTierService.resolveTier(user);
        BigDecimal dailyLimit = kycTierProperties.limitFor(tier).getDailyOutflowLimit();
        BigDecimal usedToday = kycTierService.getSuccessfulOutflowToday(user);

        if (usedToday.add(debitAmount).compareTo(dailyLimit) > 0) {
            throw new CustomException(
                    "Your current KYC tier allows a daily outflow limit of " + naira(dailyLimit)
                            + ". Upgrade your account to increase your limit.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private String naira(BigDecimal amount) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.US);
        format.setMaximumFractionDigits(0);
        return "₦" + format.format(amount);
    }
}
