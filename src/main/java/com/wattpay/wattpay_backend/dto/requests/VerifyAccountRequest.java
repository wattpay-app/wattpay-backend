package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class VerifyAccountRequest {
    private String bankName;
    private String bankCode;
    private String accountNumber;
}