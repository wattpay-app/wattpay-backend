package com.wattpay.wattpay_backend.controller.Admin;

import com.wattpay.wattpay_backend.dto.requests.UpdateAppVersionRequest;
import com.wattpay.wattpay_backend.dto.responses.VersionResponse;
import com.wattpay.wattpay_backend.service.AppVersionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/app-version")
@RequiredArgsConstructor
public class AdminAppVersionController {

    private final AppVersionService appVersionService;

    @GetMapping
    public ResponseEntity<VersionResponse> getCurrentVersion() {
        return ResponseEntity.ok(appVersionService.getAppVersion());
    }

    @PutMapping
    public ResponseEntity<VersionResponse> updateVersion(@RequestBody UpdateAppVersionRequest request, Authentication authentication) {
        return ResponseEntity.ok(appVersionService.updateAppVersion(request, authentication.getName()));
    }
}
