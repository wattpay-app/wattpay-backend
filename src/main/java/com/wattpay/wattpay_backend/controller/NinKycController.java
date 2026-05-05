package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.NinKycInitiateRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycSendOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycVerifyOtpRequest;
import com.wattpay.wattpay_backend.service.AccountVerificationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v2/kyc/nin")
public class NinKycController {

    private final AccountVerificationService accountVerificationService;

    @PostMapping("/initiate")
    public ResponseEntity<?> initiate(
            @Valid @RequestBody NinKycInitiateRequest request
    ) {
        try {
            return ResponseEntity.ok(accountVerificationService.initiateNin(request));
        } catch (Exception e) {
            log.error("[NIN KYC][INITIATE] Failed", e);

            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "failed",
                    "message", "Unable to initiate NIN KYC. Please try again later.",
                    "data", null
            ));
        }
    }

    @PostMapping("/send-otp")
    public ResponseEntity<?> sendOtp(
            @Valid @RequestBody NinKycSendOtpRequest request
    ) {
        try {
            return ResponseEntity.ok(accountVerificationService.sendNinOtp(request));
        } catch (Exception e) {
            log.error("[NIN KYC][SEND OTP] Failed", e);

            Map<String, Object> response = new HashMap<>();
            response.put("status", "failed");
            response.put("message", "Unable to send OTP. Please try again later.");
            response.put("data", null);

            return ResponseEntity.internalServerError().body(response);
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<?> verifyOtp(
            @Valid @RequestBody NinKycVerifyOtpRequest request
    ) {
        try {
            return ResponseEntity.ok(accountVerificationService.verifyNinOtp(request));
        } catch (Exception e) {
            log.error("[NIN KYC][VERIFY OTP] Failed", e);

            Map<String, Object> response = new HashMap<>();
            response.put("status", "failed");
            response.put("message", "Unable to verify OTP. Please try again later.");
            response.put("data", null);

            return ResponseEntity.internalServerError().body(response);
        }
    }
}