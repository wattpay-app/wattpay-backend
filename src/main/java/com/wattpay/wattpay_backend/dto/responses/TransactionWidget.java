package com.wattpay.wattpay_backend.dto.responses;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class TransactionWidget {
    private String title;
    private BigDecimal totalAmount; // changed from double to BigDecimal
    private double percentage;
    private boolean isLoss;
    private long transactionCount;
}