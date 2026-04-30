package com.wattpay.wattpay_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wattpay.wattpay_backend.model.BillPayment;

public interface BillPaymentRepository extends JpaRepository<BillPayment, Long> {

    Optional<BillPayment> findByReference(String reference);

    List<BillPayment> findByStatus(String status);

    // ✅ New method to get payments for a user by status, sorted by createdAt descending
    List<BillPayment> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, String status);

    boolean existsByUserIdAndStatus(Long userId, String status);
}