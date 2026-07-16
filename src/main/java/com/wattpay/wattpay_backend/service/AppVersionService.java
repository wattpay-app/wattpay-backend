package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.dto.requests.UpdateAppVersionRequest;
import com.wattpay.wattpay_backend.dto.responses.VersionResponse;
import com.wattpay.wattpay_backend.model.AppVersion;
import com.wattpay.wattpay_backend.repository.AppVersionRepository;
import com.wattpay.wattpay_backend.service.Admin.AdminAuditLogService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AppVersionService {

    private final AppVersionRepository repository;
    private final AdminAuditLogService auditLogService;

    public VersionResponse getAppVersion() {
        AppVersion version = repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseThrow(() -> new RuntimeException("No active app version configured"));

        return toResponse(version);
    }

    @Transactional
    public VersionResponse updateAppVersion(UpdateAppVersionRequest request, String actorEmail) {
        AppVersion version = repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseGet(() -> AppVersion.builder().active(true).build());

        String androidLatestVersion = firstNonBlank(request.getAndroidLatestVersion(), request.getLatestVersion());
        String iosLatestVersion = firstNonBlank(request.getIosLatestVersion(), request.getLatestVersion());
        String sharedLatestVersion = firstNonBlank(request.getLatestVersion(), androidLatestVersion, iosLatestVersion);

        version.setLatestVersion(sharedLatestVersion);
        version.setAndroidLatestVersion(androidLatestVersion);
        version.setIosLatestVersion(iosLatestVersion);
        version.setForceUpdate(request.isForceUpdate());
        version.setTitle(request.getTitle());
        version.setMessage(request.getMessage());
        version.setAndroidUpdateUrl(request.getAndroidUpdateUrl());
        version.setIosUpdateUrl(request.getIosUpdateUrl());
        version.setFallbackUpdateUrl(request.getFallbackUpdateUrl());
        version.setActive(true);

        AppVersion saved = repository.save(version);
        auditLogService.record(
                actorEmail,
                "APP_VERSION_UPDATED",
                "APP_VERSION",
                saved.getId() != null ? saved.getId().toString() : null,
                "Updated mobile app version settings to Android " + saved.getAndroidLatestVersion()
                        + " / iOS " + saved.getIosLatestVersion(),
                "{\"forceUpdate\":" + Boolean.TRUE.equals(saved.getForceUpdate()) + "}"
        );

        return toResponse(saved);
    }

    private VersionResponse toResponse(AppVersion version) {
        String androidLatestVersion = firstNonBlank(version.getAndroidLatestVersion(), version.getLatestVersion());
        String iosLatestVersion = firstNonBlank(version.getIosLatestVersion(), version.getLatestVersion());
        String sharedLatestVersion = firstNonBlank(version.getLatestVersion(), androidLatestVersion, iosLatestVersion);

        return new VersionResponse(
            sharedLatestVersion,
            androidLatestVersion,
            iosLatestVersion,
            Boolean.TRUE.equals(version.getForceUpdate()),
            version.getTitle(),
            version.getMessage(),
            version.getAndroidUpdateUrl(),
            version.getIosUpdateUrl(),
            version.getFallbackUpdateUrl()
        );
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }

        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }

        return null;
    }
}
