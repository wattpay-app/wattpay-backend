package com.wattpay.wattpay_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserMeter;

import java.util.List;

public interface UserMeterRepository extends JpaRepository<UserMeter, Long> {
    List<UserMeter> findByUser(User user);
}
