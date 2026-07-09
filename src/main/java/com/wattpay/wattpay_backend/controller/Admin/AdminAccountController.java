package com.wattpay.wattpay_backend.controller.Admin;


import com.wattpay.wattpay_backend.dto.requests.UpdateUserStatusRequest;
// import com.wattpay.wattpay_backend.dto.AdminMeResponse;
import com.wattpay.wattpay_backend.dto.responses.AdminUserDto;
import com.wattpay.wattpay_backend.dto.responses.CustomerUsersResponse;
import com.wattpay.wattpay_backend.dto.responses.UserStatusResponse;
import com.wattpay.wattpay_backend.service.Admin.AdminAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/account")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    @GetMapping("/me")
    public ResponseEntity<AdminUserDto> me(Authentication authentication) {

        // email extracted from JWT subject
        String email = authentication.getName();

        return ResponseEntity.ok(adminAccountService.getMe(email));
    }

    @GetMapping("/customers")
    public ResponseEntity<CustomerUsersResponse> getAllCustomers() {
        return ResponseEntity.ok(adminAccountService.getAllCustomers());
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<UserStatusResponse> updateUserStatus(
            @PathVariable Long userId,
            @RequestBody UpdateUserStatusRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                adminAccountService.updateUserStatus(userId, request.isEnabled(), authentication.getName())
        );
    }
}
