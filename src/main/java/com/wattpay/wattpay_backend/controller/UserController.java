package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.ChangePasswordRequest;
import com.wattpay.wattpay_backend.dto.requests.SetPinRequest;
import com.wattpay.wattpay_backend.dto.requests.UpdateFcmTokenRequest;
import com.wattpay.wattpay_backend.dto.requests.UpdatePinRequest;
import com.wattpay.wattpay_backend.dto.requests.UserProfileUpdateRequest;
import com.wattpay.wattpay_backend.dto.requests.ValidatePinRequest;
import com.wattpay.wattpay_backend.dto.responses.UserProfileDTO;
import com.wattpay.wattpay_backend.dto.responses.ValidatePinResponse;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.service.PinService;
import com.wattpay.wattpay_backend.service.UserService;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.wattpay.wattpay_backend.dto.responses.ReferralProfileDTO;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final PinService pinService;

    @GetMapping("/profile")
    public ResponseEntity<UserProfileDTO> getUserProfile(Authentication authentication) {
        System.out.println("✅ Authenticating user...");
        String email = authentication.getName();
        System.out.println("✅ Authenticated user:");
        System.out.println(authentication.getName());
        UserProfileDTO dto = userService.getUserProfileDTO(email);
        return ResponseEntity.ok(dto);
    }

    @PatchMapping("/profile")
    public ResponseEntity<User> updateProfile(
            Authentication authentication,
            @RequestBody UserProfileUpdateRequest request) {
        String email = authentication.getName();
        return ResponseEntity.ok(userService.updateUserProfile(email, request));
    }

    // ✅ Change Password Endpoint
    @PostMapping("/change-password")
    public ResponseEntity<String> changePassword(
            Authentication authentication,
            @RequestBody ChangePasswordRequest request) {
        String email = authentication.getName();
        userService.changePassword(email, request);
        return ResponseEntity.ok("Password updated successfully");
    }

    // ✅ Update Profile Photo Endpoint
    @PostMapping("/profile/photo")
    public ResponseEntity<Map<String, String>> uploadProfilePhoto(
            Authentication authentication,
            @RequestParam("file") MultipartFile file
    ) {
        String email = authentication.getName();
        String imageUrl = userService.uploadProfilePhoto(email, file);

        Map<String, String> response = new HashMap<>();
        response.put("profilePhotoUrl", imageUrl);

        return ResponseEntity.ok(response);
    }


    @PostMapping("/wallet/update")
    public ResponseEntity<User> updateWalletBalance(
            Authentication authentication,
            @RequestParam BigDecimal amount,
            @RequestParam String type, // "CREDIT" or "DEBIT"
            @RequestParam(required = false) String description
    ) {
        String email = authentication.getName();
        return ResponseEntity.ok(userService.updateWalletBalance(email, amount, type, description));
    }


    @PostMapping("/fcm-token")
    public ResponseEntity<Void> updateFcmToken(
            Authentication authentication,
            @RequestBody UpdateFcmTokenRequest request
    ) {
        String email = authentication.getName();
        userService.saveOrUpdateFcmToken(email, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/fcm-token/remove")
    public ResponseEntity<Void> removeFcmToken(
            @RequestParam String fcmToken
    ) {
        userService.removeFcmToken(fcmToken);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/validate-pin")
    public ResponseEntity<ValidatePinResponse> validatePin(
            Authentication authentication,
            @RequestBody ValidatePinRequest request) {

        try {
            System.out.println("🔐 /validate-pin called");

            String email = authentication.getName();
            System.out.println("👤 User: " + email);

            boolean valid = pinService.validatePin(email, request.getPin());

            System.out.println("🔐 PIN valid: " + valid);

            if (!valid) {
                return ResponseEntity.ok(
                        new ValidatePinResponse(
                                "error",
                                "Invalid transaction PIN"
                        )
                );
            }

            return ResponseEntity.ok(
                    new ValidatePinResponse(
                            "success",
                            "PIN validated successfully"
                    )
            );

        } catch (Exception e) {
            e.printStackTrace();

            return ResponseEntity.ok( // 👈 keep consistent (no 500)
                    new ValidatePinResponse(
                            "error",
                            "Unable to validate PIN"
                    )
            );
        }
    }


    /// --------------------------------
    /// SET PIN
    /// --------------------------------
    @PostMapping("/set-pin")
    public ResponseEntity<?> setPin(
            Authentication authentication,
            @RequestBody SetPinRequest request) {

        try {
            String email = authentication.getName();
            pinService.setPin(email, request.getPin());

            return ResponseEntity.ok(
                    Map.of(
                            "status", "success",
                            "message", "Transaction PIN set successfully"
                    )
            );

        } catch (Exception e) {

            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "error",
                            "message", e.getMessage()
                    )
            );
        }
    }

    /// --------------------------------
    /// UPDATE PIN
    /// --------------------------------
    @PostMapping("/update-pin")
    public ResponseEntity<?> updatePin(
            Authentication authentication,
            @RequestBody UpdatePinRequest request) {

        try {
            String email = authentication.getName();
            pinService.updatePin(
                    email,
                    request.getCurrentPin(),
                    request.getNewPin()
            );

            return ResponseEntity.ok(
                    Map.of(
                            "status", "success",
                            "message", "Transaction PIN updated successfully"
                    )
            );

        } catch (Exception e) {

            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "error",
                            "message", e.getMessage()
                    )
            );
        }
    }


    @GetMapping("/referral")
    public ResponseEntity<ReferralProfileDTO> getReferralProfile(Authentication authentication) {
        String email = authentication.getName();
        return ResponseEntity.ok(userService.getReferralProfile(email));
    }

}
