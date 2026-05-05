package com.wattpay.wattpay_backend.dto.requests;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerifyNinAndRegisterRequest {

    @NotBlank(message = "Session ID is required")
    private String sessionId;

    @NotBlank(message = "OTP is required")
    private String otp;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email address")
    private String email;

    @NotBlank(message = "Phone number is required")
    private String phone;

    @NotBlank(message = "Password is required")
    private String password;

    private String referralCode;
}