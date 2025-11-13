package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class BillPaymentRequest {
    private String billerCode;   // e.g. "BIL099"
    private String itemCode;     // e.g. "AT099"
    private String customerId;     // e.g. "+23490803840303"
    private BigDecimal amount;       // e.g. 500
    private String callbackUrl;  // optional
    private String service;     // auto generated
    private String reference;     // auto generated
    private String paymentMethod;
    
}