package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.model.WalletTransaction;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.repository.WalletTransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final UserRepository userRepository;
    private final RiskService riskService;

    @Transactional
    public void debitWallet(Long userId, BigDecimal amount, String description) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 🔴 PND BLOCK
        if (user.isPndEnabled()) {
            throw new RuntimeException(
                    user.getPndReason() != null
                            ? user.getPndReason()
                            : "Account is temporarily restricted. Please contact support."
            );
        }

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new RuntimeException("Insufficient balance");
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);

        // ✅ WALLET TRANSACTION
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setAmount(amount);
        tx.setType("DEBIT");
        tx.setReference("DEBIT-" + System.currentTimeMillis());
        tx.setStatus("SUCCESS");

        walletTransactionRepository.save(tx);

        log.info("💸 Wallet debit | user={} amount={}", user.getEmail(), amount);
    }

    @Transactional
    public void creditWallet(Long userId, BigDecimal amount, String description, String type) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // ✅ WALLET TRANSACTION
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setAmount(amount);
        tx.setType(type != null ? type : "CREDIT");
        tx.setReference((type != null ? type : "CREDIT") + "-" + System.currentTimeMillis());
        tx.setStatus("SUCCESS");

        walletTransactionRepository.save(tx);

        // 🔥 RISK / PND CHECK
        if (type != null
                && !type.equalsIgnoreCase("CASHBACK")
                && !type.equalsIgnoreCase("REFERRAL")
                && !type.equalsIgnoreCase("REVERSAL")) {

            riskService.evaluateInflow(user, amount, type);
        }

        log.info("💰 Wallet credit | user={} amount={} type={}", user.getEmail(), amount, type);
    }
}