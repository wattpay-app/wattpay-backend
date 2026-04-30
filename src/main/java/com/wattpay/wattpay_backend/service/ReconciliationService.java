package com.wattpay.wattpay_backend.service;

import java.util.List;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.model.BillPayment;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private final BillPaymentRepository billPaymentRepository;
    private final CoralPayService coralPayService;
    private final WalletService walletService;

    @Scheduled(fixedDelay = 300000)
    public void reconcile() {

        List<BillPayment> pending = billPaymentRepository.findByStatus("PENDING");

        for (BillPayment payment : pending) {

            try {
                Map response = (Map) coralPayService.transactionLookup(payment.getReference());

                String status = response.get("status") != null
                        ? response.get("status").toString()
                        : "";

                if ("SUCCESS".equalsIgnoreCase(status)) {

                    payment.setStatus("SUCCESS");
                    billPaymentRepository.save(payment);

                    log.info("✅ Reconciliation SUCCESS | ref={}", payment.getReference());

                } else if ("FAILED".equalsIgnoreCase(status)) {

                    payment.setStatus("FAILED");
                    billPaymentRepository.save(payment);

                    walletService.creditWallet(
                            payment.getUserId(),
                            payment.getAmount(),
                            "Reversal for failed bill payment: " + payment.getReference(),
                            "REVERSAL"
                    );

                    log.info("↩️ Reconciliation reversal completed | ref={} userId={}",
                            payment.getReference(),
                            payment.getUserId()
                    );
                }

            } catch (Exception e) {
                log.error(
                        "⚠️ Reconciliation failed for ref={}. Error={}",
                        payment.getReference(),
                        e.getMessage(),
                        e
                );
            }
        }
    }
}