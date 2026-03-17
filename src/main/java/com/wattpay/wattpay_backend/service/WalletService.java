package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.WalletRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    @Transactional
    public void debitWallet(Long userId, BigDecimal amount) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        log.info("User wallet balance: {} ", wallet.getBalance());

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new RuntimeException("Insufficient balance");
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);
    }

    @Transactional
    public void creditWallet(Long userId, BigDecimal amount) {

        Wallet wallet = walletRepository.findByUserIdForUpdate(userId);

        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);
    }
}