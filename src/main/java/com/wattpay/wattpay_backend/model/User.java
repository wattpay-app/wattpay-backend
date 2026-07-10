package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_tier", nullable = false, columnDefinition = "varchar(20) default 'TIER_1'")
    @Builder.Default
    private KycTier kycTier = KycTier.TIER_1;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_status", nullable = false, columnDefinition = "varchar(20) default 'PENDING'")
    @Builder.Default
    private KycStatus kycStatus = KycStatus.PENDING;

    @Column(name = "nin_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean ninVerified = false;

    @Column(name = "bvn_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean bvnVerified = false;

    @Column(name = "address_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean addressVerified = false;

    @Column(name = "selfie_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean selfieVerified = false;

    @Column(name = "id_document_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean idDocumentVerified = false;

    @Column(name = "proof_of_address_verified", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean proofOfAddressVerified = false;

    @Column(name = "compliance_approved", nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean complianceApproved = false;

    @Column(name = "tier_updated_at")
    private LocalDateTime tierUpdatedAt;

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

    @Column(name = "wallet_balance_limit")
    private BigDecimal walletBalanceLimit;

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
        if (kycTier == null) kycTier = KycTier.TIER_1;
        if (kycStatus == null) kycStatus = KycStatus.PENDING;
        if (tierUpdatedAt == null) tierUpdatedAt = LocalDateTime.now();
    }

}
