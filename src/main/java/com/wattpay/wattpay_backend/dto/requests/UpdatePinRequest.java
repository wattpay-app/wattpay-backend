package com.wattpay.wattpay_backend.dto.requests;
import lombok.Data;

@Data
public class UpdatePinRequest {

    private String currentPin;
    private String newPin;

}