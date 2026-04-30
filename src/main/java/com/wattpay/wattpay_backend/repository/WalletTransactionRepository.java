package com.wattpay.wattpay_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.wattpay.wattpay_backend.model.WalletTransaction;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {
}