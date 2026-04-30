package com.wattpay.wattpay_backend.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank @Email
    private String email;
    @NotBlank
    private String password;
    private String fullName;
    private String phone;
    private String bvn;
    private String referralCode;
}
