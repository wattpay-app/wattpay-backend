package com.wattpay.wattpay_backend.service.Admin;

import com.wattpay.wattpay_backend.config.KycTierProperties;
import com.wattpay.wattpay_backend.dto.*;
import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.dto.requests.AdminUserControlsUpdateRequest;
import com.wattpay.wattpay_backend.dto.responses.AdminUserControlsResponse;
import com.wattpay.wattpay_backend.dto.responses.AdminUserDto;
import com.wattpay.wattpay_backend.dto.responses.CustomerUserDto;
import com.wattpay.wattpay_backend.dto.responses.CustomerUsersResponse;
import com.wattpay.wattpay_backend.dto.responses.UserStatusResponse;
import com.wattpay.wattpay_backend.model.Role;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.service.FirebaseNotificationService;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class AdminAccountService {

    private final UserRepository userRepo;
    private final AdminAuditLogService auditLogService;
    private final KycTierProperties kycTierProperties;
    private final FirebaseNotificationService firebaseNotificationService;
    private final UserDeviceTokenRepository userDeviceTokenRepository;
    private final WalletRepository walletRepository;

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
                        displayRole(user)
                );
    }

    private String displayRole(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .filter(role -> !"ROLE_USER".equals(role))
                .findFirst()
                .map(role -> role.replace("ROLE_", ""))
                .orElse("ADMIN");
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
                wallet != null ? wallet.getBalance() : BigDecimal.ZERO,
                user.getCreatedAt(),

                // ✅ Wallet fields (nullable-safe)
                wallet != null ? wallet.getAccountBankName() : null,
                wallet != null ? wallet.getAccountNumber() : null,
                user.getKycTier(),
                user.getKycStatus(),
                kycTierProperties.limitFor(user.getKycTier()).getDailyOutflowLimit(),
                user.getWalletBalanceLimit(),
                user.getWalletBalanceLimit() == null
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

    @Transactional
    public AdminUserControlsResponse updateUserControls(
            Long userId,
            AdminUserControlsUpdateRequest request,
            String actorEmail
    ) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        KycTier oldTier = user.getKycTier();
        BigDecimal oldWalletBalanceLimit = user.getWalletBalanceLimit();
        KycTier newTier = request.getKycTier() != null ? request.getKycTier() : oldTier;
        BigDecimal newWalletBalanceLimit = request.getWalletBalanceLimit();
        BigDecimal currentBalance = walletRepository.findByUserId(user.getId())
                .map(Wallet::getBalance)
                .orElse(user.getWalletBalance() != null ? user.getWalletBalance() : BigDecimal.ZERO);

        if (newWalletBalanceLimit != null && newWalletBalanceLimit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Wallet balance limit cannot be negative");
        }

        if (newWalletBalanceLimit != null && newWalletBalanceLimit.compareTo(currentBalance) < 0) {
            throw new IllegalArgumentException("Wallet balance limit cannot be lower than the user's current balance");
        }

        user.setKycTier(newTier);
        user.setKycStatus(newTier == KycTier.TIER_1 ? KycStatus.PENDING : KycStatus.VERIFIED);
        user.setTierUpdatedAt(LocalDateTime.now());
        user.setWalletBalanceLimit(newWalletBalanceLimit);

        User saved = userRepo.save(user);

        auditLogService.record(
                actorEmail,
                "USER_CONTROLS_UPDATED",
                "USER",
                saved.getId().toString(),
                "Updated tier and wallet balance limit for " + saved.getEmail(),
                "{\"oldTier\":\"" + oldTier
                        + "\",\"newTier\":\"" + saved.getKycTier()
                        + "\",\"oldWalletBalanceLimit\":\"" + oldWalletBalanceLimit
                        + "\",\"newWalletBalanceLimit\":\"" + saved.getWalletBalanceLimit()
                        + "\"}"
        );

        runAfterCommitAsync(() -> firebaseNotificationService.sendAdminAccountControlUpdate(
                userDeviceTokenRepository.findLatestByUser(saved),
                saved.getKycTier().name(),
                saved.getWalletBalanceLimit() != null ? saved.getWalletBalanceLimit().toPlainString() : null
        ));

        return new AdminUserControlsResponse(
                saved.getId(),
                saved.getEmail(),
                saved.getKycTier(),
                saved.getKycStatus(),
                currentBalance,
                saved.getWalletBalanceLimit(),
                saved.getWalletBalanceLimit() == null,
                "User controls updated successfully"
        );
    }

    private void runAfterCommitAsync(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    CompletableFuture.runAsync(task);
                }
            });
            return;
        }

        CompletableFuture.runAsync(task);
    }

}
