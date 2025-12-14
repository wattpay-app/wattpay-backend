package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.ChangePasswordRequest;
import com.wattpay.wattpay_backend.dto.requests.UpdateFcmTokenRequest;
import com.wattpay.wattpay_backend.dto.requests.UserProfileUpdateRequest;
import com.wattpay.wattpay_backend.dto.responses.UserProfileDTO;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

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


}
