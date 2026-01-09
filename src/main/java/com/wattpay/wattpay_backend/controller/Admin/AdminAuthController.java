package com.wattpay.wattpay_backend.controller.Admin;

import com.wattpay.wattpay_backend.dto.*;
import com.wattpay.wattpay_backend.dto.responses.AdminLoginResponse;
import com.wattpay.wattpay_backend.service.Admin.AdminAuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    @PostMapping("/login")
    public ResponseEntity<AdminLoginResponse> login(
            @Valid @RequestBody AuthRequest request
    ) {
        return ResponseEntity.ok(adminAuthService.login(request));
    }
}
