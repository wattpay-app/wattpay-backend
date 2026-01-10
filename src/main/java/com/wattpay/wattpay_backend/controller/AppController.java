package com.wattpay.wattpay_backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wattpay.wattpay_backend.dto.responses.VersionResponse;

@RestController
@RequestMapping("/api/app")
public class AppController {

    @GetMapping("/version")
    public VersionResponse getAppVersion() {
        return new VersionResponse(
                "1.0.10",              // latest version
                true,                 // force update or not
                "Update Available",   // dialog title
                "A new version of WattPay is available. Please update to continue." // dialog message
        );
    }
}
