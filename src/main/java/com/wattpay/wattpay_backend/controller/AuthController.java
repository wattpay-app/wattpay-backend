package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.*;
import com.wattpay.wattpay_backend.dto.requests.ForgotPasswordRequest;
import com.wattpay.wattpay_backend.dto.requests.ResetPasswordRequest;
import com.wattpay.wattpay_backend.dto.requests.SetPinRequest;
import com.wattpay.wattpay_backend.dto.requests.UpdatePinRequest;
import com.wattpay.wattpay_backend.dto.requests.ValidatePinRequest;
import com.wattpay.wattpay_backend.dto.requests.VerifyBvnAndRegisterRequest;
import com.wattpay.wattpay_backend.dto.responses.SessionResponse;
import com.wattpay.wattpay_backend.dto.responses.ValidatePinResponse;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserSession;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.service.AuthService;
import com.wattpay.wattpay_backend.service.PinService;
import com.wattpay.wattpay_backend.service.SessionService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import com.wattpay.wattpay_backend.dto.requests.VerifyNinAndRegisterRequest;

@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SessionService sessionService;
    private final UserRepository userRepo;
    
    

    @PostMapping("/verify-bvn-and-register")
    public ResponseEntity<?> verifyBvnAndRegister(
            @Valid @RequestBody VerifyBvnAndRegisterRequest request
    ) {
        log.info("➡️ Verify BVN & Register | email={}", request.getEmail());

        authService.verifyBvnAndRegister(request);

        log.info("✅ Registration completed | email={}", request.getEmail());

        return ResponseEntity.ok().build();
    }

    @PostMapping("/verify-nin-and-register")
    public ResponseEntity<?> verifyNinAndRegister(
            @Valid @RequestBody VerifyNinAndRegisterRequest request
    ) {
        log.info("➡️ Verify NIN & Register | email={}", request.getEmail());

        authService.verifyNinAndRegister(request);

        log.info("✅ NIN registration completed | email={}", request.getEmail());

        return ResponseEntity.ok().build();
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.ok(authService.register(req));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody AuthRequest req,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(authService.login(req, request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String refreshToken = body.get("refreshToken");
        return ResponseEntity.ok(authService.refreshAccessToken(refreshToken, request));
    }


    @PostMapping("/session")
    public ResponseEntity<SessionResponse> createSession(
            HttpServletRequest request,
            Authentication authentication
    ) {
        String email = authentication.getName();
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String token = request.getHeader("Authorization").substring(7);
        UserSession session = sessionService.createSession(user, token, request);

        return ResponseEntity.ok(new SessionResponse(session.getSessionId()));
    }
    

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader("X-Session-Id") String sessionId
    ) {
        sessionService.closeSession(sessionId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.getEmail());
        return ResponseEntity.ok(Map.of(
            "message", "If the email exists, a reset code has been sent."
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody ResetPasswordRequest request) {
        authService.resetPassword(
            request.getEmail(),
            request.getOtp(),
            request.getNewPassword()
        );

        return ResponseEntity.ok(Map.of(
            "message", "Password reset successful"
        ));
    }

    @GetMapping("/check-email")
    public ResponseEntity<?> checkEmail(@RequestParam String email) {
        boolean exists = userRepo.existsByEmail(email.trim());

        return ResponseEntity.ok(Map.of(
                "available", !exists,
                "message", exists
                        ? "An account already exists with this email. Please login instead."
                        : "Email is available"
        ));
    }
}
