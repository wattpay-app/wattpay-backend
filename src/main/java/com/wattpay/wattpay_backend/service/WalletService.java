package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    // @Transactional
    // public void debitWallet(Long userId, BigDecimal amount) {

    //     Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

    //     log.info("User wallet balance: {} ", wallet.getBalance());

    //     if (wallet.getBalance().compareTo(amount) < 0) {
    //         throw new RuntimeException("Insufficient balance");
    //     }

    //     wallet.setBalance(wallet.getBalance().subtract(amount));
    //     walletRepository.save(wallet);
    // }

    @Transactional
    public void debitWallet(Long userId, BigDecimal amount, String description) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new RuntimeException("Insufficient balance");
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Transaction tx = Transaction.builder()
        .user(user)
        .amount(amount)
        .type(TransactionType.DEBIT)
        .paymentType("BILL_PAYMENT")
        .paymentMethod("WALLET")
        .description(description != null ? description : "Wallet debit")
        .reference("DEBIT-" + System.currentTimeMillis())
        .status(TransactionStatus.SUCCESS)
        .provider("WATTPAY")
        .serviceFee(BigDecimal.ZERO)
        .completedAt(LocalDateTime.now())
        .build();


        transactionRepository.save(tx);
    }


    // @Transactional
    // public void creditWallet(Long userId, BigDecimal amount) {

    //     Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

    //     wallet.setBalance(wallet.getBalance().add(amount));
    //     walletRepository.save(wallet);
    // }

    @Transactional
    public void creditWallet(Long userId, BigDecimal amount, String description, String type) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Transaction tx = Transaction.builder()
        .user(user)
        .amount(amount)
        .type(TransactionType.CREDIT)
        .paymentType(type != null ? type : "WALLET_CREDIT")
        .paymentMethod("WALLET")
        .description(description != null ? description : "Wallet credit")
        .reference((type != null ? type : "CREDIT") + "-" + System.currentTimeMillis())
        .status(TransactionStatus.SUCCESS)
        .provider("WATTPAY")
        .serviceFee(BigDecimal.ZERO)
        .completedAt(LocalDateTime.now())
        .build();

        transactionRepository.save(tx);
    }
    

}