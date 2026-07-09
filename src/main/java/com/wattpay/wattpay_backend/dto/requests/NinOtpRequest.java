package com.wattpay.wattpay_backend.dto.requests;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NinOtpRequest {

    @NotBlank(message = "Session ID is required")
    private String sessionId;

    @NotBlank(message = "OTP is required")
    private String otp;
}