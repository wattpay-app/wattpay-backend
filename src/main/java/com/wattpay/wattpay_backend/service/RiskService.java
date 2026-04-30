package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskService {

    private final UserRepository userRepository;

    private static final BigDecimal LARGE_INFLOW_THRESHOLD = BigDecimal.valueOf(500_000);

    public void evaluateInflow(User user, BigDecimal amount, String source) {
        if (amount.compareTo(LARGE_INFLOW_THRESHOLD) >= 0) {
            user.setPndEnabled(true);
            user.setRiskLevel("HIGH");
            user.setPndReason("Account temporarily restricted due to unusual inflow. Please contact support.");
            user.setPndFlaggedAt(LocalDateTime.now());

            userRepository.save(user);

            log.warn(
                "🚨 PND enabled | user={} amount={} source={}",
                user.getEmail(),
                amount,
                source
            );
        }
    }
}