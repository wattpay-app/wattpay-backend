package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class UpdateUserStatusRequest {
    private boolean enabled;
}
