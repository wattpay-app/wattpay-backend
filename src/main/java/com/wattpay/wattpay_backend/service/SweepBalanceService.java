package com.wattpay.wattpay_backend.service;


import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.model.SweepBalance;
import com.wattpay.wattpay_backend.repository.SweepBalanceRepository;

import java.math.BigDecimal;

@Service
public class SweepBalanceService {

    private final SweepBalanceRepository repository;

    public SweepBalanceService(SweepBalanceRepository repository) {
        this.repository = repository;
    }

    /**
     * Persist a sweep transaction
     */
    public SweepBalance createSweep(BigDecimal originalAmount, BigDecimal amountAfterFee, String currency, String reference) {
        SweepBalance sweep = new SweepBalance();
        sweep.setOriginalAmount(originalAmount);
        sweep.setAmountAfterFee(amountAfterFee);
        sweep.setCurrency(currency);
        sweep.setReference(reference);
        sweep.setStatus("PENDING"); // will update after payout

        return repository.save(sweep);
    }

    /**
     * Update sweep status after payout attempt
     */
    public SweepBalance updateStatus(String reference, String status) {
        SweepBalance sweep = repository.findByReference(reference)
                .orElseThrow(() -> new RuntimeException("Sweep not found: " + reference));
        sweep.setStatus(status);
        return repository.save(sweep);
    }
}
