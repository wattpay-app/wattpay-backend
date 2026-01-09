package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class BvnMethodVerifyRequest {
    private String sessionId;
    private String method; // phone | email | alternate_phone
    private String phoneNumber; // only required for phone
}
