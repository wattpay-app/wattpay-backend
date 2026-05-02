package com.wattpay.wattpay_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.wattpay.wattpay_backend.model.Wallet;
import jakarta.persistence.LockModeType;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    // Optional: find wallets by userId or virtualAccountId
    Wallet findByVirtualAccountId(String virtualAccountId);
    Optional<Wallet> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.userId = :userId")
    Wallet findByUserIdForUpdate(Long userId);

    List<Wallet> findByVirtualAccountIdIsNotNull();

    // Wallet findByUserIdForUpdate(Long userId);

    List<Wallet> findByVirtualAccountIdIsNotNullAndFwCustomerIdIsNotNull();


}
