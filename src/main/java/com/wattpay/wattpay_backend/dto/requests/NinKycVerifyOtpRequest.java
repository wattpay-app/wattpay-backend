package com.wattpay.wattpay_backend.dto.requests;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NinKycVerifyOtpRequest {

    @NotBlank(message = "Session ID is required")
    private String sessionId;

    @NotBlank(message = "OTP is required")
    private String otp;

    private String email;
    private String phone;
    private String password;
    private String referralCode;
}