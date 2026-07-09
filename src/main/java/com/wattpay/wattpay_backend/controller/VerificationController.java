package com.wattpay.wattpay_backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wattpay.wattpay_backend.dto.requests.BvnInitiateRequest;
import com.wattpay.wattpay_backend.dto.requests.BvnMethodVerifyRequest;
import com.wattpay.wattpay_backend.dto.requests.BvnOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.VerifyAccountRequest;
import com.wattpay.wattpay_backend.dto.responses.BvnDetailsResponse;
import com.wattpay.wattpay_backend.dto.responses.BvnInitiateResponse;
import com.wattpay.wattpay_backend.dto.responses.VerifyAccountResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveService;
import com.wattpay.wattpay_backend.service.AccountVerificationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/kyc")
@RequiredArgsConstructor
public class VerificationController {


    private final AccountVerificationService service;
    private final FlutterwaveService flwService;

    @PostMapping("/verify-account")
    public ResponseEntity<VerifyAccountResponse> verifyAccount(
            @RequestBody VerifyAccountRequest request) {

            return ResponseEntity.ok(
                    // service.verifyAccount(request) // MONO account lookup service
                    flwService.verifyAccount(request) // FLW account lookup service
            );
    }


    /** STEP 1 */
    @PostMapping("/bvn/initiate")
    public ResponseEntity<BvnInitiateResponse> initiate(@RequestBody BvnInitiateRequest request) {
        return ResponseEntity.ok(service.initiate(request.getBvn()));
    }

    /** STEP 2 */
    @PostMapping("/bvn/send-otp")
    public ResponseEntity<Void> sendOtp(
            @RequestBody BvnMethodVerifyRequest request) {
        service.sendOtp(request);
        return ResponseEntity.ok().build();
    }

    /** STEP 3 */
    @PostMapping("/bvn/verify-otp")
    public ResponseEntity<BvnDetailsResponse> verifyOtp(
            @RequestBody BvnOtpRequest request) {
        return ResponseEntity.ok(service.verifyOtp(request));
    }


    
}
