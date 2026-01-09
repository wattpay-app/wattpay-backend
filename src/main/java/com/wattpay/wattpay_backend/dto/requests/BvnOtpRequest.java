package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class BvnOtpRequest {
    private String sessionId;
    private String otp;
}
