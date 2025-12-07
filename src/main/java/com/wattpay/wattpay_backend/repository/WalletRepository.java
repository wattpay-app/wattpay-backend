package com.wattpay.wattpay_backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wattpay.wattpay_backend.model.Wallet;

public interface WalletRepository extends JpaRepository<Wallet, Long> {
    // Optional: find wallets by userId or virtualAccountId
    Wallet findByVirtualAccountId(String virtualAccountId);
    Optional<Wallet> findByUserId(Long userId);

}
