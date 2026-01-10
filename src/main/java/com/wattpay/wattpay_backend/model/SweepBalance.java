package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "sweep_balances")
public class SweepBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Original verified wallet amount before fees
    @Column(nullable = false)
    private BigDecimal originalAmount;

    // Amount after deducting effective fees
    @Column(nullable = false)
    private BigDecimal amountAfterFee;

    // Currency (e.g., NGN)
    @Column(nullable = false, length = 3)
    private String currency;

    // Reference for traceability (e.g., wallet transaction reference)
    @Column(nullable = false, unique = true)
    private String reference;

    // Status: PENDING, SUCCESS, FAILED
    @Column(nullable = false, length = 20)
    private String status;

    // Timestamp
    @Column(nullable = false)
    private LocalDateTime createdAt;

    public SweepBalance() {
        this.createdAt = LocalDateTime.now();
        this.status = "PENDING";
    }

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public BigDecimal getOriginalAmount() { return originalAmount; }
    public void setOriginalAmount(BigDecimal originalAmount) { this.originalAmount = originalAmount; }

    public BigDecimal getAmountAfterFee() { return amountAfterFee; }
    public void setAmountAfterFee(BigDecimal amountAfterFee) { this.amountAfterFee = amountAfterFee; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
