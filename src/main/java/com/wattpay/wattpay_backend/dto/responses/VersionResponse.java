package com.wattpay.wattpay_backend.dto.responses;

public class VersionResponse {
    private String latestVersion;
    private boolean forceUpdate;
    private String title;
    private String message;

    // Constructor
    public VersionResponse(String latestVersion, boolean forceUpdate, String title, String message) {
        this.latestVersion = latestVersion;
        this.forceUpdate = forceUpdate;
        this.title = title;
        this.message = message;
    }

    // Getters and Setters
    public String getLatestVersion() { return latestVersion; }
    public void setLatestVersion(String latestVersion) { this.latestVersion = latestVersion; }

    public boolean isForceUpdate() { return forceUpdate; }
    public void setForceUpdate(boolean forceUpdate) { this.forceUpdate = forceUpdate; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
