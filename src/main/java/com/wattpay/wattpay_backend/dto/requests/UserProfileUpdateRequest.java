package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class UserProfileUpdateRequest {
    private String name;
    private String phone;
    private String bvn;
}