package com.wattpay.wattpay_backend.dto.responses;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ValidatePinResponse {

    private String status;
    private String message;

}