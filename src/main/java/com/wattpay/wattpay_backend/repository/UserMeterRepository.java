package com.wattpay.wattpay_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserMeter;

import java.util.List;
import java.util.Optional;

public interface UserMeterRepository extends JpaRepository<UserMeter, Long> {
    List<UserMeter> findByUser(User user);

    Optional<UserMeter> findByIdAndUser(Long id, User user);

    Optional<UserMeter> findFirstByUserAndMeterNumberOrderByIdDesc(
            User user,
            String meterNumber
    );

    Optional<UserMeter> findFirstByUserAndAccountNumberOrderByIdDesc(
            User user,
            String accountNumber
    );
}
