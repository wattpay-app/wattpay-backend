package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class UpdateFcmTokenRequest {
    private String fcmToken;
    private String deviceId;
    private String platform; // ANDROID / IOS
}
