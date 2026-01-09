package com.wattpay.wattpay_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {
    private String accessToken;
    private long expiresIn;
    private String tokenType;
    private String refreshToken;
    private String sessionId;
}