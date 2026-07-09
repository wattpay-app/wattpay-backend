package com.wattpay.wattpay_backend.dto.requests;

import java.math.BigDecimal;
import java.util.Map;

import lombok.Data;

@Data
public class PayoutRequest {
    private BigDecimal amount;
    private BigDecimal serviceFee;
    private String description;
    private String payoutMethod;  // WALLET or EXTERNAL
    private String narration;

    private String sourceCurrency;        // e.g. USD
    private String destinationCurrency;   // e.g. NGN
    private String bankCode;              // 044
    private String accountNumber;         // 0123456789

    private Map<String, Object> metadata;
}
