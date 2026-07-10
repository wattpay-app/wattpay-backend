package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserDeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface UserDeviceTokenRepository extends JpaRepository<UserDeviceToken, Long> {

    Optional<UserDeviceToken> findByUserAndFcmToken(User user, String fcmToken);

    Optional<UserDeviceToken> findTopByUserOrderByLastUsedAtDescCreatedAtDescIdDesc(User user);

    default List<UserDeviceToken> findLatestByUser(User user) {
        return findTopByUserOrderByLastUsedAtDescCreatedAtDescIdDesc(user)
                .map(List::of)
                .orElseGet(List::of);
    }

    List<UserDeviceToken> findAllByUser(User user);

    void deleteByUserAndFcmTokenNot(User user, String fcmToken);

    @Modifying
    @Transactional
    @Query("delete from UserDeviceToken token where token.fcmToken = :fcmToken")
    void deleteByFcmToken(String fcmToken);
}
