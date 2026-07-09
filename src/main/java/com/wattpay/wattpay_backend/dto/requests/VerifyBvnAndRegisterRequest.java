package com.wattpay.wattpay_backend.dto.requests;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerifyBvnAndRegisterRequest {

    @NotBlank
    private String sessionId;

    @NotBlank
    private String otp;

    @NotBlank
    private String email;

    @NotBlank
    private String phone;

    @NotBlank
    private String password;

    private String referralCode;
}
