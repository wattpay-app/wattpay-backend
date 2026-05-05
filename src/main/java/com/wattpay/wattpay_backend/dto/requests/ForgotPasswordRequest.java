package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class ForgotPasswordRequest {
    private String email;
}