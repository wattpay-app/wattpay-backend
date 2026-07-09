package com.wattpay.wattpay_backend.service.Admin;

import com.wattpay.wattpay_backend.dto.*;
import com.wattpay.wattpay_backend.dto.responses.AdminUserDto;
import com.wattpay.wattpay_backend.dto.responses.CustomerUserDto;
import com.wattpay.wattpay_backend.dto.responses.CustomerUsersResponse;
import com.wattpay.wattpay_backend.dto.responses.UserStatusResponse;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAccountService {

    private final UserRepository userRepo;
    private final AdminAuditLogService auditLogService;

    public AdminUserDto getMe(String email) {

        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        // ✅ Ensure admin (role_id != 1)
        boolean isAdmin = user.getRoles().stream()
                .anyMatch(role -> role.getId() != 1);

        if (!isAdmin) {
            throw new AccessDeniedException("Admin access only");
        }

        return new AdminUserDto(
                        user.getId().toString(),
                        user.getEmail(),
                        user.getFullName(),
                        "Admin"
                );
    }

    public CustomerUsersResponse getAllCustomers() {

        List<CustomerUserDto> customers = userRepo.findAllCustomersWithWallet()
                .stream()
                .map(this::mapToDto)
                .toList();

        return new CustomerUsersResponse(customers);
    }

    private CustomerUserDto mapToDto(Object[] row) {

        User user = (User) row[0];
        Wallet wallet = (Wallet) row[1]; // may be null

        return new CustomerUserDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.isEnabled(),
                user.isVerified(),
                user.isHasVirtualAccount(),
                user.getWalletBalance(),
                user.getCreatedAt(),

                // ✅ Wallet fields (nullable-safe)
                wallet != null ? wallet.getAccountBankName() : null,
                wallet != null ? wallet.getAccountNumber() : null
        );
    }


    @Transactional
    public UserStatusResponse updateUserStatus(Long userId, boolean enabled, String actorEmail) {

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (user.isEnabled() == enabled) {
            return new UserStatusResponse(
                    user.getId(),
                    user.getEmail(),
                    user.isEnabled(),
                    enabled
                        ? "User is already enabled"
                        : "User is already disabled"
            );
        }

        user.setEnabled(enabled);
        userRepo.save(user);
        auditLogService.record(
                actorEmail,
                enabled ? "USER_ENABLED" : "USER_DISABLED",
                "USER",
                user.getId().toString(),
                enabled ? "Enabled customer account " + user.getEmail() : "Disabled customer account " + user.getEmail(),
                "{\"enabled\":" + enabled + "}"
        );

        return new UserStatusResponse(
                user.getId(),
                user.getEmail(),
                enabled,
                enabled
                    ? "User enabled successfully"
                    : "User disabled successfully"
        );
    }

}
