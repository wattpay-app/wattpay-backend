package com.wattpay.wattpay_backend.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wattpay.wattpay_backend.model.UserSession;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    Optional<UserSession> findBySessionIdAndActiveTrue(String sessionId);

    @Modifying
    @Query("UPDATE UserSession s SET s.active = false, s.endedAt = CURRENT_TIMESTAMP WHERE s.sessionId = :sessionId")
    void closeSession(@Param("sessionId") String sessionId);

    @Modifying
    @Query("""
        UPDATE UserSession s
        SET s.active = false, s.endedAt = CURRENT_TIMESTAMP
        WHERE s.active = true
          AND s.lastSeenAt < :cutoff
    """)
    int closeExpiredSessions(@Param("cutoff") LocalDateTime cutoff);

    long countBy();

    long countByActiveTrue();

}
