package com.wattpay.wattpay_backend.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class BillPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String reference;          // WTP_XXXX

    private String paymentReference;
    private String providerReference;  // optional, e.g., CoralPay internal ref
    private String provider;           // CORALPAY
    private Long userId;

    private String billerSlug;         // e.g., "AEDC"
    private String packageSlug;        // e.g., "AEDC_PREPAID"
    private String packageName;        // e.g., "AEDC Prepaid"
    private String customerId;

    private BigDecimal amount;
    private BigDecimal commission;     // optional, e.g., service fee
    private BigDecimal convenienceFee;
    private BigDecimal walletBalance;  // user wallet after payment

    private String status;             // PENDING / SUCCESS / FAILED
    private String channel;            // WEB / APP

    private String customerName;
    private String phone;
    private String email;
    private String accountNumber;

    @Column(columnDefinition = "TEXT")
    private String narration;          // e.g., "Vending Successful"

    @Column(columnDefinition = "TEXT")
    private String customerMessage;    // full message from CoralPay

    @Column(columnDefinition = "TEXT")
    private String tokenData;          // JSON string of tokenData object

    private String transactionId;      // CoralPay transaction ID

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}