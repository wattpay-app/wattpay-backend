package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable=false, unique=true)
    private String email;

    @Column(nullable=false)
    private String password;

    private String fullName;
    private String phone;
    private String bvn;
    private String nin;
    private String profileImageUrl;

    @Column(unique = true)
    private String fwCustomerId; // Flutterwave Customer ID
    

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name="user_id"),
        inverseJoinColumns = @JoinColumn(name="role_id")
    )
    private Set<Role> roles;

    private boolean enabled = true;

    // ✅ Whether the user is verified (KYC or otherwise)
    @Column(nullable = false)
    @Builder.Default
    private boolean isVerified = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean hasVirtualAccount = false;

    // ✅ Wallet balance
    @Column(nullable = false)
    @Builder.Default
    private BigDecimal walletBalance = BigDecimal.ZERO;

    @Column(name = "transaction_pin")
    private String transactionPin;

    @Column(name = "pin_attempts")
    private Integer pinAttempts = 0;

    @Column(name = "pin_locked_until")
    private LocalDateTime pinLockedUntil;

    @Column(name = "referral_code", unique = true, length = 20)
    private String referralCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "referred_by_user_id")
    private User referredBy;

    @Column(name = "referral_reward_balance", nullable = false)
    @Builder.Default
    private BigDecimal referralRewardBalance = BigDecimal.ZERO;

    @Column(name = "referral_milestones_paid", nullable = false)
    @Builder.Default
    private Integer referralMilestonesPaid = 0;

    @Column(name = "pnd_enabled", nullable = false)
    @Builder.Default
    private boolean pndEnabled = false;

    @Column(name = "pnd_reason")
    private String pndReason;

    @Column(name = "pnd_flagged_at")
    private LocalDateTime pndFlaggedAt;

    @Column(name = "risk_level")
    private String riskLevel; // LOW, MEDIUM, HIGH

    @Column(name = "password_reset_otp")
    private String passwordResetOtp;

    @Column(name = "password_reset_otp_expires_at")
    private LocalDateTime passwordResetOtpExpiresAt;

    // ✅ Automatically track when the user was created
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // ✅ Transaction history
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Transaction> transactions;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

}
