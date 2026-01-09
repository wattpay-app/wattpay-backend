package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AdminTransactionDto {

    private Long id;
    private String reference;
    private String description;

    private BigDecimal amount;
    private TransactionType type;
    private String paymentType;
    private String paymentMethod;
    private TransactionStatus status;

    private String provider;
    private String providerReference;

    private LocalDateTime timestamp;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    // User summary
    private Long userId;
    private String userEmail;
}
