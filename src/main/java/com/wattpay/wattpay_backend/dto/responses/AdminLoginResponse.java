package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdminLoginResponse {

    private String serviceToken;
    private AdminUserDto user;
}
