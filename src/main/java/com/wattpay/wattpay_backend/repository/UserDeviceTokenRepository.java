package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserDeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserDeviceTokenRepository extends JpaRepository<UserDeviceToken, Long> {

    Optional<UserDeviceToken> findByUserAndFcmToken(User user, String fcmToken);

    List<UserDeviceToken> findAllByUser(User user);

    void deleteByFcmToken(String fcmToken);
}
