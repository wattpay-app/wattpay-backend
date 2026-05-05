package com.wattpay.wattpay_backend.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class NinKycInitiateRequest {

    @NotBlank(message = "NIN is required")
    @Pattern(regexp = "\\d{11}", message = "NIN must be 11 digits")
    private String nin;
}