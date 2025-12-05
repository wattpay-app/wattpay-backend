package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByUserOrderByCreatedAtDesc(User user);

    Optional<Transaction> findByReference(String reference);

    Optional<Transaction> findByProviderReference(String txRef);

    Optional<Transaction> findByProviderReferenceAndUser(String providerReference, User user);

    List<Transaction> findByUserAndStatusNotOrderByCreatedAtDesc(User user, TransactionStatus status);
}
