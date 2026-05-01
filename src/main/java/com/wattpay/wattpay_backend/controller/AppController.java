package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.responses.VersionResponse;
import com.wattpay.wattpay_backend.service.AppVersionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/app")
@RequiredArgsConstructor
public class AppController {

    private final AppVersionService appVersionService;

    @GetMapping("/version")
    public VersionResponse getAppVersion() {
        return appVersionService.getAppVersion();
    }
}