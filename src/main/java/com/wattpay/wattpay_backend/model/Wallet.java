package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wallets")
@Builder
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId; // reference to your User entity
    private String fwCustomerId;
    private String virtualAccountId;
    private String accountNumber;
    private String accountBankName;
    private String accountType;
    private String reference;
    private double amount;
    private String status;
    private LocalDateTime accountExpiration;
    private String note;
    private LocalDateTime createdAt;
    @Column(nullable = false)
    @Builder.Default
    private BigDecimal balance = BigDecimal.ZERO;

    private LocalDateTime lastReconciledAt;

}
