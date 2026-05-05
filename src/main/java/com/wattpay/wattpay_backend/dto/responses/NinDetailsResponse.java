package com.wattpay.wattpay_backend.dto.responses;

import lombok.Data;

@Data
public class NinDetailsResponse {
    private String status;
    private String message;
    private Object data;
}