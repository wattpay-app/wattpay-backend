package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class UpdateAppVersionRequest {
    private String latestVersion;
    private String androidLatestVersion;
    private String iosLatestVersion;
    private boolean forceUpdate;
    private String title;
    private String message;
    private String androidUpdateUrl;
    private String iosUpdateUrl;
    private String fallbackUpdateUrl;
}
