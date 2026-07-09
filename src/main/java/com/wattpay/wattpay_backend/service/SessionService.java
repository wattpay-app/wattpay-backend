package com.wattpay.wattpay_backend.service;

import java.time.LocalDateTime;
import java.util.UUID;

import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserSession;
import com.wattpay.wattpay_backend.repository.UserSessionRepository;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final UserSessionRepository sessionRepo;

    public UserSession createSession(
            User user,
            String accessToken,
            HttpServletRequest request
    ) {
        return sessionRepo.save(
                UserSession.builder()
                        .userId(user.getId())
                        .sessionId(UUID.randomUUID().toString())
                        .accessTokenHash(hash(accessToken))
                        .ipAddress(request.getRemoteAddr())
                        .userAgent(request.getHeader("User-Agent"))
                        .device(resolveDevice(request.getHeader("User-Agent")))
                        .active(true)
                        .build()
        );
    }

    // public void closeSession(String sessionId) {
    //     sessionRepo.closeSession(sessionId);
    // }

    @Transactional
    public void closeSession(String sessionId) {
        sessionRepo.findBySessionIdAndActiveTrue(sessionId)
            .ifPresent(session -> {
                session.setActive(false);
                session.setLastSeenAt(LocalDateTime.now());
            });
    }

    

    private String hash(String token) {
        return DigestUtils.sha256Hex(token);
    }

    private String resolveDevice(String userAgent) {
        if (userAgent == null) return "Unknown";
        if (userAgent.contains("Android")) return "Android";
        if (userAgent.contains("iPhone")) return "iOS";
        return "Web";
    }

    @Transactional
    public void heartbeat(String sessionId) {
        UserSession session = sessionRepo.findBySessionIdAndActiveTrue(sessionId)
                .orElseThrow(() -> new IllegalStateException("Session expired"));

        // Hard TTL check
        if (session.getLastSeenAt().isBefore(
                LocalDateTime.now().minusMinutes(5))) {

            session.setActive(false);
            session.setEndedAt(LocalDateTime.now());
            throw new IllegalStateException("Session expired");
        }

        session.setLastSeenAt(LocalDateTime.now());
    }


}
