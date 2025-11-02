package com.wattpay.wattpay_backend.provider.providus.dto;

import lombok.Data;

@Data
public class ValidateResponse {
    private String balance;
    private String customer_name;
    private String message;
    private boolean successful;
}
