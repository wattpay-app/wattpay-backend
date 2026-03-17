package com.wattpay.wattpay_backend.service;

import java.util.List;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.model.BillPayment;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private final BillPaymentRepository billPaymentRepository;
    private final CoralPayService coralPayService;
    private final WalletService walletService;

    @Scheduled(fixedDelay = 300000)
    public void reconcile() {

        List<BillPayment> pending =
                billPaymentRepository.findByStatus("PENDING");

        for (BillPayment payment : pending) {

            try {

                Map response = (Map) coralPayService.transactionLookup(payment.getReference());

                String status = response.get("status").toString();

                if ("SUCCESS".equalsIgnoreCase(status)) {

                    payment.setStatus("SUCCESS");

                } else if ("FAILED".equalsIgnoreCase(status)) {

                    payment.setStatus("FAILED");

                    walletService.creditWallet(payment.getUserId(), payment.getAmount());
                }

                billPaymentRepository.save(payment);

            } catch (Exception ignored) {
            }
        }
    }
}