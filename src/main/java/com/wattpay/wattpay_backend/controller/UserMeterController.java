package com.wattpay.wattpay_backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.wattpay.wattpay_backend.dto.requests.UserMeterRequest;
import com.wattpay.wattpay_backend.dto.responses.UserMeterDTO;
import com.wattpay.wattpay_backend.model.UserMeter;
import com.wattpay.wattpay_backend.service.UserMeterService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/meters")
@RequiredArgsConstructor
public class UserMeterController {

    private final UserMeterService userMeterService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getUserMeters(Authentication authentication) {
        String email = authentication.getName();
        List<UserMeterDTO> meters = userMeterService.getUserMeters(email);
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "User meters fetched successfully",
                "data", meters
        ));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> saveUserMeter(
            @RequestBody UserMeterRequest request,
            Authentication authentication
    ) {
        String email = authentication.getName();
        UserMeterDTO savedMeter = userMeterService.saveUserMeter(email, request);
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "User meter saved successfully",
                "data", savedMeter
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteUserMeter(
            @PathVariable Long id,
            Authentication authentication
    ) {
        String email = authentication.getName();
        userMeterService.deleteUserMeter(email, id);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "User meter deleted successfully"
        ));
    }

    
}
