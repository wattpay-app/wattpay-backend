package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.responses.VersionResponse;
import com.wattpay.wattpay_backend.service.AppVersionService;
import com.wattpay.wattpay_backend.service.EmailNotificationService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/app")
@RequiredArgsConstructor
public class AppController {

    private final AppVersionService appVersionService;
    private final EmailNotificationService emailNotificationService;

    @GetMapping("/version")
    public VersionResponse getAppVersion() {
        return appVersionService.getAppVersion();
    }

    @GetMapping("/test-email")
    public String testEmail(@RequestParam String email) {
        emailNotificationService.sendTestEmail(email);
        return "Email sent to " + email;
    }
}