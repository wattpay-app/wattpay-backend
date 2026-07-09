package com.wattpay.wattpay_backend.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import lombok.Data;

@Entity
@Data
public class WalletTransaction {

    @Id
    @GeneratedValue
    private Long id;

    private Long userId;

    private BigDecimal amount;

    private BigDecimal balance; // balance after transaction

    private String type; // DEBIT CREDIT REVERSAL

    private String reference;

    private String status; // SUCCESS PENDING
    

    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}