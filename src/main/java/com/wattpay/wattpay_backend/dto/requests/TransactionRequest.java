package com.wattpay.wattpay_backend.dto.requests;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class TransactionRequest {
    private BigDecimal amount;
    private String description;
    private String paymentType;
}