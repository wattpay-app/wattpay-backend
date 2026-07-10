package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.requests.ChangePasswordRequest;
import com.wattpay.wattpay_backend.dto.requests.UpdateFcmTokenRequest;
import com.wattpay.wattpay_backend.dto.requests.UserProfileUpdateRequest;
import com.wattpay.wattpay_backend.dto.responses.ReferralProfileDTO;
import com.wattpay.wattpay_backend.dto.responses.TransactionDTO;
import com.wattpay.wattpay_backend.dto.responses.UserProfileDTO;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserDeviceToken;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;
    private final WalletRepository walletRepository;
    private final UserDeviceTokenRepository userDeviceTokenRepository;
    private final BillPaymentRepository billPaymentRepository;


    // ✅ Inject upload directory path from application.yml
    @Value("${file.upload-dir}")
    private String uploadDir;

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
    }

    // ✅ Convert to DTO
    public UserProfileDTO getUserProfileDTO(String email) {
        User user = getUserByEmail(email);

        // fetch wallet (may return empty)
        Optional<Wallet> walletOpt = walletRepository.findByUserId(user.getId());
        Wallet wallet = walletOpt.orElse(null); // unwrap or null if not present

        return UserProfileDTO.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .profileImageUrl(user.getProfileImageUrl())
                .walletBalance(wallet.getBalance())
                .fwCustomerId(user.getFwCustomerId())
                .isVerified(user.isVerified())
                .hasVirtualAccount(user.isHasVirtualAccount())
                .bvn(user.getBvn())
                .createdAt(user.getCreatedAt() != null ? user.getCreatedAt().toString() : null)

                // ✅ Wallet fields (safely handle null)
                .walletAccountNumber(wallet != null ? wallet.getAccountNumber() : null)
                .walletAccountBank(wallet != null ? wallet.getAccountBankName() : null)

                .pndEnabled(user.isPndEnabled())
                .pndReason(user.getPndReason())
                .riskLevel(user.getRiskLevel())

                .hasTransactionPin(user.getTransactionPin() != null && !user.getTransactionPin().isEmpty())
                .build();
    }


    private TransactionDTO toTransactionDTO(Transaction tx) {
        return TransactionDTO.builder()
                .reference(tx.getReference())
                .description(tx.getDescription())
                .amount(tx.getAmount())
                .type(tx.getType().name())
                .timestamp(tx.getTimestamp())
                .build();
    }

    @Transactional
    public User updateUserProfile(String email, UserProfileUpdateRequest request) {
        User user = getUserByEmail(email);

        if (request.getName() != null && !request.getName().isEmpty()) {
            user.setFullName(request.getName());
        }

        if (request.getPhone() != null && !request.getPhone().isEmpty()) {
            user.setPhone(request.getPhone());
        }

         if (request.getBvn() != null && !request.getBvn().isEmpty()) {
            user.setBvn(request.getBvn());
        }

        return userRepository.save(user);
    }

    // 💰 Add or deduct wallet balance
    @Transactional
    public User updateWalletBalance(String email, BigDecimal amount, String typeStr, String description) {
        User user = getUserByEmail(email);

        // parse transaction type safely
        TransactionType txType;
        try {
            txType = TransactionType.valueOf(typeStr.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid transaction type. Expected CREDIT or DEBIT");
        }

        // apply balance change
        // if (txType == TransactionType.CREDIT) {
        //     user.setWalletBalance(user.getWalletBalance().add(amount));
        // } else if (txType == TransactionType.DEBIT) {
        //     if (user.getWalletBalance().compareTo(amount) < 0) {
        //         throw new IllegalArgumentException("Insufficient balance");
        //     }
        //     user.setWalletBalance(user.getWalletBalance().subtract(amount));
        // }

        Optional<Wallet> walletOpt = walletRepository.findByUserId(user.getId());
        Wallet wallet = walletOpt.orElse(null); // unwrap or null if not present

        if (txType == TransactionType.CREDIT) {
            wallet.setBalance(wallet.getBalance().add(amount));
        } else if (txType == TransactionType.DEBIT) {
            if (wallet.getBalance().compareTo(amount) < 0) {
                throw new IllegalArgumentException("Insufficient balance");
            }
            wallet.setBalance(wallet.getBalance().subtract(amount));
        }

        // persist updated user
        final User savedUser = userRepository.save(user);

        // create and save transaction record
        Transaction tx = Transaction.builder()
                .user(savedUser)
                .amount(amount)
                .type(txType)
                .description(description)
                .reference("TXN-" + System.currentTimeMillis())
                .build();

        transactionRepository.save(tx);

        return savedUser;
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = getUserByEmail(email);

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        if (request.getNewPassword() == null || request.getNewPassword().length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters long");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public String uploadProfilePhoto(String email, MultipartFile file) {
        User user = getUserByEmail(email);

        if (file.isEmpty()) {
            throw new IllegalArgumentException("File cannot be empty");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String fileName = UUID.randomUUID() + extension;

        // Define the upload directory path (from your application.yml)
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();

        try {
            // ✅ Create folder if it doesn't exist
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
                System.out.println("[UPLOAD] Created directory: " + uploadPath);
            }

            Path filePath = uploadPath.resolve(fileName);
            Files.copy(file.getInputStream(), filePath);

            System.out.println("[UPLOAD] File saved to: " + filePath.toString());

            // Build the public URL (relative to server)
            String fileUrl = "/uploads/profile_photos/" + fileName;
            user.setProfileImageUrl(fileUrl);
            userRepository.save(user);

            System.out.println("[UPLOAD] File URL: " + fileUrl);

            return fileUrl;
        } catch (IOException e) {
            e.printStackTrace();
            throw new RuntimeException("Failed to save image file", e);
        }
    }

    @Transactional
    public void saveOrUpdateFcmToken(String email, UpdateFcmTokenRequest request) {
        User user = getUserByEmail(email);
        String fcmToken = request.getFcmToken() == null ? null : request.getFcmToken().trim();

        if (fcmToken == null || fcmToken.isBlank()) {
            throw new IllegalArgumentException("FCM token is required");
        }

        userDeviceTokenRepository.deleteByUserAndFcmTokenNot(user, fcmToken);

        userDeviceTokenRepository
            .findByUserAndFcmToken(user, fcmToken)
            .ifPresentOrElse(
                token -> {
                    token.setLastUsedAt(LocalDateTime.now());
                    token.setDeviceId(request.getDeviceId());
                    token.setPlatform(request.getPlatform());
                },
                () -> {
                    UserDeviceToken token = UserDeviceToken.builder()
                            .user(user)
                            .fcmToken(fcmToken)
                            .deviceId(request.getDeviceId())
                            .platform(request.getPlatform())
                            .createdAt(LocalDateTime.now())
                            .lastUsedAt(LocalDateTime.now())
                            .build();
                    userDeviceTokenRepository.save(token);
                }
            );
    }


    @Transactional
    public void removeFcmToken(String fcmToken) {
        userDeviceTokenRepository.deleteByFcmToken(fcmToken);
    }


    public List<String> getUserFcmTokens(User user) {
        return userDeviceTokenRepository.findLatestByUser(user)
                .stream()
                .map(UserDeviceToken::getFcmToken)
                .toList();
    }


    public ReferralProfileDTO getReferralProfile(String email) {
        User user = getUserByEmail(email);

        Long totalReferrals = userRepository.countByReferredBy(user);
        Long qualifiedReferrals = userRepository.findByReferredBy(user)
                .stream()
                .filter(referredUser ->
                        billPaymentRepository.existsByUserIdAndStatus(
                                referredUser.getId(),
                                "SUCCESS"
                        )
                )
                .count();
        Integer milestonesPaid = user.getReferralMilestonesPaid() == null
                ? 0
                : user.getReferralMilestonesPaid();
        int progressInCurrentMilestone = (int) (qualifiedReferrals % 5);
        int nextMilestoneRemaining = progressInCurrentMilestone == 0 && qualifiedReferrals > 0
                ? 5
                : 5 - progressInCurrentMilestone;

        return ReferralProfileDTO.builder()
                .referralCode(user.getReferralCode())
                .referralRewardBalance(user.getReferralRewardBalance() != null
                        ? user.getReferralRewardBalance()
                        : BigDecimal.ZERO)
                .totalReferrals(totalReferrals)
                .qualifiedReferrals(qualifiedReferrals)
                .referralMilestonesPaid(milestonesPaid)
                .nextMilestoneRemaining(nextMilestoneRemaining)
                .nextMilestoneReward(BigDecimal.valueOf(1000L))
                .build();
    }

    @Transactional
    public void applyReferralCode(User newUser, String referralCode) {
        if (referralCode == null || referralCode.isBlank()) return;

        User referrer = userRepository.findByReferralCode(referralCode.trim().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Invalid referral code"));

        if (newUser.getEmail().equalsIgnoreCase(referrer.getEmail())) {
            throw new IllegalArgumentException("You cannot use your own referral code");
        }

        newUser.setReferredBy(referrer);
    }

}
