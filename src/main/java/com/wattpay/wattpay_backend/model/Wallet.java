package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String userId; // reference to your User entity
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

    @Lob
    private String meta; // store JSON string if needed
}
