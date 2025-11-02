package com.wattpay.wattpay_backend.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

@Data
public class AuthRequest {
    @NotBlank @Email
    private String email;
    @NotBlank
    private String password;
}
