package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.model.WalletTransaction;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.repository.WalletTransactionRepository;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final RiskService riskService;
    private final KycLimitValidationService kycLimitValidationService;

    private final FirebaseNotificationService firebaseNotificationService;
    private final EmailNotificationService emailNotificationService;
    private final UserDeviceTokenRepository userDeviceTokenRepository;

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

        kycLimitValidationService.validateDailyOutflow(user, amount);

        BigDecimal newBalance = wallet.getBalance().subtract(amount);
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        try {
            emailNotificationService.sendWalletDebitEmail(
                    user,
                    amount,
                    newBalance,
                    description
            );
        } catch (Exception e) {
            log.error("❌ Debit email notification failed | userId={}", userId, e);
        }

        // ✅ WALLET TRANSACTION
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setAmount(amount);
        tx.setBalance(newBalance);
        tx.setType("DEBIT");
        tx.setReference("DEBIT-" + System.currentTimeMillis());
        tx.setStatus("SUCCESS");

        walletTransactionRepository.save(tx);
        

        log.info("💸 Wallet debit | user={} amount={}", user.getEmail(), amount);
    }

    @Transactional
    public void creditWallet(Long userId, BigDecimal amount, String description, String type) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        BigDecimal oldBalance = wallet.getBalance();
        BigDecimal newBalance = oldBalance.add(amount);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        BigDecimal walletBalanceLimit = user.getWalletBalanceLimit();
        if (walletBalanceLimit != null
                && newBalance.compareTo(walletBalanceLimit) > 0
                && !"REVERSAL".equalsIgnoreCase(type)) {
            throw new RuntimeException("Wallet balance limit exceeded");
        }

        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setAmount(amount);
        tx.setBalance(newBalance);
        tx.setType(type != null ? type : "CREDIT");
        tx.setReference((type != null ? type : "CREDIT") + "-" + System.currentTimeMillis());
        tx.setStatus("SUCCESS");

        walletTransactionRepository.save(tx);

        createRewardTransactionIfNeeded(user, amount, description, type);

        if (type != null
                && !type.equalsIgnoreCase("CASHBACK")
                && !type.equalsIgnoreCase("REFERRAL")
                && !type.equalsIgnoreCase("REVERSAL")) {

            riskService.evaluateInflow(user, amount, type);
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    CompletableFuture.runAsync(() ->
                            sendCreditNotificationsAfterCommit(user, amount, newBalance, type));
                }
            });
        } else {
            CompletableFuture.runAsync(() ->
                    sendCreditNotificationsAfterCommit(user, amount, newBalance, type));
        }

        log.info("💰 Wallet credit | user={} amount={} type={} oldBalance={} newBalance={}",
                user.getEmail(), amount, type, oldBalance, newBalance);
    }

    private void createRewardTransactionIfNeeded(
        User user,
        BigDecimal amount,
        String description,
        String type
    ) {
        if (type == null ||
                (!type.equalsIgnoreCase("CASHBACK") &&
                        !type.equalsIgnoreCase("REFERRAL"))) {
            return;
        }

        Transaction rewardTransaction = Transaction.builder()
                .reference(type.toUpperCase() + "-" + System.currentTimeMillis())
                .description(description != null ? description : type)
                .amount(amount)
                .serviceFee(BigDecimal.ZERO)
                .type(TransactionType.CREDIT)
                .paymentType(type.toUpperCase())
                .paymentMethod("WALLET")
                .status(TransactionStatus.SUCCESS)
                .provider("WATTPAY")
                .user(user)
                .createdAt(java.time.LocalDateTime.now())
                .timestamp(java.time.LocalDateTime.now())
                .completedAt(java.time.LocalDateTime.now())
                .build();

        transactionRepository.save(rewardTransaction);
    }


    private void sendCreditNotificationsAfterCommit(
        User user,
        BigDecimal amount,
        BigDecimal newBalance,
        String type
    ) {
        try {
            if ("TOPUP".equalsIgnoreCase(type)) {
                var devices = userDeviceTokenRepository.findLatestByUser(user);

                firebaseNotificationService.sendCreditNotification(
                        devices,
                        amount.toPlainString(),
                        newBalance.toPlainString()
                );
            }
        } catch (Exception e) {
            log.error("❌ Credit push notification failed | userId={}", user.getId(), e);
        }

        try {
            emailNotificationService.sendWalletCreditEmail(
                    user,
                    amount,
                    newBalance,
                    type
            );
        } catch (Exception e) {
            log.error("❌ Credit email notification failed | userId={}", user.getId(), e);
        }
    }



}
