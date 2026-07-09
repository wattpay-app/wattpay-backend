package com.wattpay.wattpay_backend.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.wattpay.wattpay_backend.model.SweepBalance;

import java.util.Optional;

@Repository
public interface SweepBalanceRepository extends JpaRepository<SweepBalance, Long> {

    // Find sweep by reference
    Optional<SweepBalance> findByReference(String reference);
}
