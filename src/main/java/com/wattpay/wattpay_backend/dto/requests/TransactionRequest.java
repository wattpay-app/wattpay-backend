package com.wattpay.wattpay_backend.dto.requests;

import java.math.BigDecimal;
import java.util.Map;
import lombok.Data;

@Data
public class TransactionRequest {
    private BigDecimal amount;
    private BigDecimal serviceFee;
    private String description;
    private String paymentType;
    private String paymentMethod;
    private Map<String, Object> metadata;  // ✅ New field
}
