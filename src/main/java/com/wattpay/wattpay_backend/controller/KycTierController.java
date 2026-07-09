package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.responses.KycRequirementsResponse;
import com.wattpay.wattpay_backend.dto.responses.KycTierResponse;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.service.KycTierService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/kyc")
public class KycTierController {

    private final UserRepository userRepository;
    private final KycTierService kycTierService;

    @GetMapping("/tier")
    public ResponseEntity<KycTierResponse> tier(Authentication authentication) {
        User user = currentUser(authentication);
        return ResponseEntity.ok(kycTierService.tierResponse(user));
    }

    @GetMapping("/requirements")
    public ResponseEntity<KycRequirementsResponse> requirements(Authentication authentication) {
        User user = currentUser(authentication);
        return ResponseEntity.ok(kycTierService.requirementsForNextTier(kycTierService.resolveTier(user)));
    }

    @PostMapping("/recalculate")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<KycTierResponse> recalculate(
            @RequestParam Long userId,
            Authentication authentication
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userId));
        User recalculated = kycTierService.recalculate(user, kycTierService.actor(authentication));
        return ResponseEntity.ok(kycTierService.tierResponse(recalculated));
    }

    private User currentUser(Authentication authentication) {
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + authentication.getName()));
    }
}
