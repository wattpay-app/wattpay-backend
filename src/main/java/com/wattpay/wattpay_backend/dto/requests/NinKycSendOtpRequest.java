package com.wattpay.wattpay_backend.dto.requests;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NinKycSendOtpRequest {

    @NotBlank(message = "Session ID is required")
    private String sessionId;

    @NotBlank(message = "OTP method is required")
    private String method;
}