package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserStatusResponse {

    private Long userId;
    private String email;
    private boolean enabled;
    private String message;
}
