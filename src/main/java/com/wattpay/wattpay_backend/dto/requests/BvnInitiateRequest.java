package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class BvnInitiateRequest {
    private String bvn;
    private String scope = "identity";
}
