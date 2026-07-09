package com.wattpay.wattpay_backend.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(nullable = false, unique = true)
    private String sessionId; // UUID

    @Column(nullable = false)
    private String accessTokenHash;

    private String ipAddress;
    private String userAgent;
    private String device;

    @Builder.Default
    private boolean active = true;

    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private LocalDateTime lastSeenAt;

    @PrePersist
    void onCreate() {
        startedAt = LocalDateTime.now();
    }
}
