package com.wattpay.wattpay_backend.provider.providus.dto;

import lombok.Data;

@Data
public class PaymentResponse {
    private String data;
    private String message;
    private String responseCode;
    private String responseMessage;
}
