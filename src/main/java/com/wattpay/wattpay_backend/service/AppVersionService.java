package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.dto.responses.VersionResponse;
import com.wattpay.wattpay_backend.model.AppVersion;
import com.wattpay.wattpay_backend.repository.AppVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AppVersionService {

    private final AppVersionRepository repository;

    public VersionResponse getAppVersion() {
        AppVersion version = repository.findFirstByActiveTrueOrderByIdDesc()
                .orElseThrow(() -> new RuntimeException("No active app version configured"));

        return new VersionResponse(
            version.getLatestVersion(),
            Boolean.TRUE.equals(version.getForceUpdate()),
            version.getTitle(),
            version.getMessage(),
            version.getAndroidUpdateUrl(),
            version.getIosUpdateUrl(),
            version.getFallbackUpdateUrl()
        );
    }
}