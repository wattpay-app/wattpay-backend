package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.UserProfileUpdateRequest;
import com.wattpay.wattpay_backend.dto.responses.UserProfileDTO;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping("/profile")
    public ResponseEntity<UserProfileDTO> getUserProfile(Authentication authentication) {
        String email = authentication.getName();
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

    @GetMapping("/transactions")
    public ResponseEntity<List<Transaction>> getUserTransactions(Authentication authentication) {
        String email = authentication.getName();
        return ResponseEntity.ok(userService.getUserTransactions(email));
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
}
