package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;

/**
 * Represents a financial transaction in the system.
 * Handles wallet charges, payments, and related metadata.
 */
@Entity
@Table(name = "transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String reference;
    private String description;

    /** Amount of the transaction (cannot be null) */
    @Column(nullable = false)
    private BigDecimal amount;

    /**
     * Service fee applied to the transaction.
     * Default is zero if not provided.
     */
    @Column(
        name = "service_fee",
        nullable = false
    )
    private BigDecimal serviceFee;


    /** Type of transaction: CREDIT or DEBIT */
    @Enumerated(EnumType.STRING)
    private TransactionType type;

    @Column(name = "payment_type", nullable = false)
    private String paymentType;

    @Column(name = "payment_method", nullable = false)
    private String paymentMethod;

    /** Status of transaction: PENDING, SUCCESS, FAILED */
    @Enumerated(EnumType.STRING)
    private TransactionStatus status;

    private String provider;
    private String providerReference;

    private LocalDateTime timestamp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    @JsonIgnore
    private User user;

    /** Auto-set to current timestamp on insert */
    @Column(nullable = false, updatable = false, columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime createdAt;

    @Column(nullable = true)
    private LocalDateTime updatedAt;

    @Column(nullable = true)
    private LocalDateTime completedAt;

    /** JSON metadata stored as text */
    @Column(columnDefinition = "TEXT")
    private String metadata;

    /**
     * Ensures default values before persisting.
     */
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (timestamp == null) timestamp = LocalDateTime.now();
        if (serviceFee == null) serviceFee = BigDecimal.ZERO;

        if (paymentMethod == null) paymentMethod = "WALLET";
        if (paymentType == null) paymentType = "UNKNOWN";
        if (status == null) status = TransactionStatus.PENDING;
    }

    /**
     * Update timestamp when modifying.
     */
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
