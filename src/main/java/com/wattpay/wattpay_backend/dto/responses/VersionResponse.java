package com.wattpay.wattpay_backend.dto.responses;

public class VersionResponse {
    private String latestVersion;
    private boolean forceUpdate;
    private String title;
    private String message;
    private String androidUpdateUrl;
    private String iosUpdateUrl;
    private String fallbackUpdateUrl;

    public VersionResponse(
            String latestVersion,
            boolean forceUpdate,
            String title,
            String message,
            String androidUpdateUrl,
            String iosUpdateUrl,
            String fallbackUpdateUrl
    ) {
        this.latestVersion = latestVersion;
        this.forceUpdate = forceUpdate;
        this.title = title;
        this.message = message;
        this.androidUpdateUrl = androidUpdateUrl;
        this.iosUpdateUrl = iosUpdateUrl;
        this.fallbackUpdateUrl = fallbackUpdateUrl;
    }

    public String getLatestVersion() { return latestVersion; }
    public boolean isForceUpdate() { return forceUpdate; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getAndroidUpdateUrl() { return androidUpdateUrl; }
    public String getIosUpdateUrl() { return iosUpdateUrl; }
    public String getFallbackUpdateUrl() { return fallbackUpdateUrl; }
}