package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.dto.Enums.KycStatus;
import com.wattpay.wattpay_backend.dto.Enums.KycTier;
import com.wattpay.wattpay_backend.dto.Enums.KycUpgradeRequestStatus;
import com.wattpay.wattpay_backend.dto.requests.AdminKycUpgradeReviewRequest;
import com.wattpay.wattpay_backend.dto.responses.KycUpgradeRequestDto;
import com.wattpay.wattpay_backend.model.KycUpgradeRequest;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.KycUpgradeRequestRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.service.Admin.AdminAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class KycUpgradeRequestService {

    private final KycUpgradeRequestRepository repository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PinService pinService;
    private final AdminAuditLogService auditLogService;
    private final FirebaseNotificationService firebaseNotificationService;
    private final UserDeviceTokenRepository userDeviceTokenRepository;

    @Value("${file.upload-dir}")
    private String uploadDir;

    @Transactional
    public KycUpgradeRequestDto submit(
            String email,
            String pin,
            BigDecimal requestedWalletBalanceLimit,
            MultipartFile idDocument,
            MultipartFile proofOfAddress,
            String note
    ) {
        User user = currentUser(email);
        boolean tier3User = user.getKycTier() == KycTier.TIER_3;

        if (pin == null || pin.isBlank() || !pinService.validatePin(email, pin)) {
            throw new IllegalArgumentException("Invalid transaction PIN");
        }

        repository.findFirstByUserAndStatusOrderByCreatedAtDesc(user, KycUpgradeRequestStatus.PENDING)
                .ifPresent(existing -> {
                    throw new IllegalStateException("You already have a pending upgrade request");
                });

        if (!tier3User) {
            if (idDocument == null || idDocument.isEmpty()) {
                throw new IllegalArgumentException("Valid ID document is required for Tier 3 upgrade");
            }
            if (proofOfAddress == null || proofOfAddress.isEmpty()) {
                throw new IllegalArgumentException("Proof of address is required for Tier 3 upgrade");
            }
        }

        if (requestedWalletBalanceLimit != null && requestedWalletBalanceLimit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Wallet balance limit cannot be negative");
        }

        KycUpgradeRequest request = KycUpgradeRequest.builder()
                .user(user)
                .requestedTier(KycTier.TIER_3)
                .requestedWalletBalanceLimit(requestedWalletBalanceLimit)
                .status(KycUpgradeRequestStatus.PENDING)
                .idDocumentUrl(storeDocument(idDocument))
                .proofOfAddressUrl(storeDocument(proofOfAddress))
                .requestNote(clean(note))
                .build();

        return toDto(repository.save(request));
    }

    public KycUpgradeRequestDto latestForUser(String email) {
        User user = currentUser(email);
        return repository.findFirstByUserOrderByCreatedAtDesc(user)
                .map(this::toDto)
                .orElse(null);
    }

    public List<KycUpgradeRequestDto> list(String status) {
        KycUpgradeRequestStatus parsed = parseStatus(status);
        List<KycUpgradeRequest> requests = parsed != null
                ? repository.findAllByStatusOrderByCreatedAtDesc(parsed)
                : repository.findAllByOrderByCreatedAtDesc();
        return requests.stream().map(this::toDto).toList();
    }

    @Transactional
    public KycUpgradeRequestDto review(Long requestId, AdminKycUpgradeReviewRequest review, String actorEmail) {
        KycUpgradeRequest request = repository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Upgrade request not found"));

        if (request.getStatus() != KycUpgradeRequestStatus.PENDING) {
            throw new IllegalStateException("Upgrade request has already been reviewed");
        }

        User user = request.getUser();
        BigDecimal approvedLimit = review.getWalletBalanceLimit() != null
                ? review.getWalletBalanceLimit()
                : request.getRequestedWalletBalanceLimit();

        if (approvedLimit != null) {
            BigDecimal currentBalance = walletRepository.findByUserId(user.getId())
                    .map(Wallet::getBalance)
                    .orElse(user.getWalletBalance() != null ? user.getWalletBalance() : BigDecimal.ZERO);
            if (approvedLimit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Wallet balance limit cannot be negative");
            }
            if (approvedLimit.compareTo(currentBalance) < 0) {
                throw new IllegalArgumentException("Wallet balance limit cannot be lower than the user's current balance");
            }
        }

        request.setAdminNote(clean(review.getNote()));
        request.setReviewedBy(actorEmail);
        request.setReviewedAt(LocalDateTime.now());

        if (review.isApproved()) {
            user.setKycTier(KycTier.TIER_3);
            user.setKycStatus(KycStatus.VERIFIED);
            user.setIdDocumentVerified(true);
            user.setProofOfAddressVerified(true);
            user.setComplianceApproved(true);
            user.setTierUpdatedAt(LocalDateTime.now());
            user.setWalletBalanceLimit(approvedLimit);
            userRepository.save(user);
            request.setStatus(KycUpgradeRequestStatus.APPROVED);
        } else {
            request.setStatus(KycUpgradeRequestStatus.REJECTED);
        }

        KycUpgradeRequest saved = repository.save(request);
        auditLogService.record(
                actorEmail,
                review.isApproved() ? "KYC_UPGRADE_APPROVED" : "KYC_UPGRADE_REJECTED",
                "KYC_UPGRADE_REQUEST",
                String.valueOf(saved.getId()),
                (review.isApproved() ? "Approved" : "Rejected") + " Tier 3 request for " + user.getEmail(),
                "{\"userId\":\"" + user.getId()
                        + "\",\"status\":\"" + saved.getStatus()
                        + "\",\"walletBalanceLimit\":\"" + user.getWalletBalanceLimit()
                        + "\"}"
        );

        runAfterCommitAsync(() -> firebaseNotificationService.sendTierUpgradeReviewUpdate(
                userDeviceTokenRepository.findLatestByUser(user),
                saved.getStatus().name(),
                user.getKycTier().name(),
                user.getWalletBalanceLimit() != null ? user.getWalletBalanceLimit().toPlainString() : null
        ));

        return toDto(saved);
    }

    private KycUpgradeRequestDto toDto(KycUpgradeRequest request) {
        User user = request.getUser();
        return KycUpgradeRequestDto.builder()
                .id(request.getId())
                .userId(user != null ? user.getId() : null)
                .email(user != null ? user.getEmail() : null)
                .fullName(user != null ? user.getFullName() : null)
                .phone(user != null ? user.getPhone() : null)
                .currentTier(user != null ? user.getKycTier() : null)
                .requestedTier(request.getRequestedTier())
                .currentWalletBalanceLimit(user != null ? user.getWalletBalanceLimit() : null)
                .requestedWalletBalanceLimit(request.getRequestedWalletBalanceLimit())
                .status(request.getStatus())
                .idDocumentUrl(request.getIdDocumentUrl())
                .proofOfAddressUrl(request.getProofOfAddressUrl())
                .requestNote(request.getRequestNote())
                .adminNote(request.getAdminNote())
                .reviewedBy(request.getReviewedBy())
                .reviewedAt(request.getReviewedAt())
                .createdAt(request.getCreatedAt())
                .updatedAt(request.getUpdatedAt())
                .build();
    }

    private String storeDocument(MultipartFile file) {
        if (file == null || file.isEmpty()) return null;

        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.lastIndexOf('.') >= 0) {
            extension = originalFilename.substring(originalFilename.lastIndexOf('.'));
        }
        String fileName = UUID.randomUUID() + extension;
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize().resolve("kyc_requests");

        try {
            Files.createDirectories(uploadPath);
            Files.copy(file.getInputStream(), uploadPath.resolve(fileName));
            return "/uploads/profile_photos/kyc_requests/" + fileName;
        } catch (IOException e) {
            throw new RuntimeException("Failed to save KYC document", e);
        }
    }

    private User currentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
    }

    private KycUpgradeRequestStatus parseStatus(String status) {
        if (status == null || status.isBlank()) return null;
        try {
            return KycUpgradeRequestStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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
