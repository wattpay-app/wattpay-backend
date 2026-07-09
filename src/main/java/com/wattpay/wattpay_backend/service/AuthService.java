package com.wattpay.wattpay_backend.service;


import com.wattpay.wattpay_backend.config.ECitizenClient;
import com.wattpay.wattpay_backend.config.MonoClient;
import com.wattpay.wattpay_backend.dto.*;
import com.wattpay.wattpay_backend.dto.requests.NinKycVerifyOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.VerifyBvnAndRegisterRequest;
import com.wattpay.wattpay_backend.dto.requests.VerifyNinAndRegisterRequest;
import com.wattpay.wattpay_backend.dto.responses.BvnDetailsResponse;
import com.wattpay.wattpay_backend.helpers.ImageUtil;
import com.wattpay.wattpay_backend.model.*;
import com.wattpay.wattpay_backend.repository.*;
import com.wattpay.wattpay_backend.security.JwtUtil;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.security.SecureRandom;
import java.time.LocalDateTime;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;


@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

        private final AuthenticationManager authManager;
        private final UserRepository userRepo;
        private final RoleRepository roleRepo;
        private final PasswordEncoder passwordEncoder;
        private final JwtUtil jwtUtil;
        private final RefreshTokenService refreshTokenService;
        private final RefreshTokenRepository refreshTokenRepo;
        private final SessionService sessionService;
        private final TransactionService transactionService;
        private final EmailNotificationService emailNotificationService;

        private final ECitizenClient eCitizenClient;
        

        private final MonoClient monoClient;

        private static final SecureRandom SECURE_RANDOM = new SecureRandom();

        @Value("${file.upload-dir}")
        private String uploadDir;
    

        public AuthResponse login(AuthRequest req, HttpServletRequest request) {

                authManager.authenticate(
                        new UsernamePasswordAuthenticationToken(req.getEmail(), req.getPassword())
                );

                User user = userRepo.findByEmail(req.getEmail())
                        .orElseThrow(() -> new IllegalArgumentException("User not found"));

                String accessToken = jwtUtil.generateToken(req.getEmail());
                RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());

                UserSession session = sessionService.createSession(user, accessToken, request);

                return new AuthResponse(
                        accessToken,
                        jwtUtil.getExpiryMillis(),
                        "Bearer",
                        refreshToken.getToken(),
                        session.getSessionId() // 👈 critical
                );
        }


        @Transactional
        public ResponseEntity<?> register(RegisterRequest req) {

                if (userRepo.existsByEmail(req.getEmail())) {
                        throw new IllegalArgumentException("Account already linked to this email");
                }

                Role userRole = roleRepo.findByName("ROLE_USER")
                        .orElseGet(() -> roleRepo.save(new Role(null, "ROLE_USER")));

                // 1️⃣ Create User
                User referrer = resolveReferrer(req.getReferralCode(), req.getEmail());

                User user = User.builder()
                        .email(req.getEmail())
                        .password(passwordEncoder.encode(req.getPassword()))
                        .fullName(req.getFullName())
                        .bvn(req.getBvn())
                        .phone(req.getPhone())
                        .referredBy(referrer)
                        .roles(new HashSet<>(Set.of(userRole)))
                        .enabled(true)
                        .isVerified(true)
                        .kycStatus(com.wattpay.wattpay_backend.dto.Enums.KycStatus.PENDING)
                        .kycTier(com.wattpay.wattpay_backend.dto.Enums.KycTier.TIER_1)
                        .hasVirtualAccount(false)
                        .walletBalance(BigDecimal.ZERO)
                        .build();

                user = userRepo.save(user);

                user.setReferralCode(generateUniqueReferralCode(user.getId()));
                user = userRepo.save(user);

                log.info("✅ User created | email={}", user.getEmail());

                // 2️⃣ Create Flutterwave Customer
                transactionService.createFwCustomer(user);

                // 3️⃣ Create Virtual Account
                transactionService.createVirtualAccountForUser(user);

                log.info("🎉 Registration complete | user={}", user.getEmail());

                return ResponseEntity.ok().build();
        }


        @Transactional
        public ResponseEntity<?> verifyBvnAndRegister(VerifyBvnAndRegisterRequest req) {

                BvnDetailsResponse bvnResponse =
                        monoClient.verifyBvnOtp(req.getSessionId(), req.getOtp());

                if (bvnResponse == null || bvnResponse.getData() == null) {
                        throw new IllegalArgumentException("BVN verification failed");
                }

                var bvn = bvnResponse.getData();

                if (userRepo.existsByEmail(req.getEmail())) {
                        throw new IllegalArgumentException("Account already linked to this email");
                }

                Role userRole = roleRepo.findByName("ROLE_USER")
                        .orElseGet(() -> roleRepo.save(new Role(null, "ROLE_USER")));

                // ✅ Save BVN photo
                String profileImagePath = null;
                if (bvn.getPhotoId() != null && !bvn.getPhotoId().isBlank()) {
                        String fileName = "bvn_" + bvn.getBvn() + "_" + System.currentTimeMillis() + ".jpg";

                        profileImagePath = ImageUtil.saveBase64Image(
                                bvn.getPhotoId(),
                                uploadDir,
                                fileName
                        );
                }

                String fullName = bvn.getFirst_name() + " " + bvn.getLast_name();
                User referrer = resolveReferrer(req.getReferralCode(), req.getEmail());

                // ✅ Create user
                User user = User.builder()
                .email(req.getEmail())
                .password(passwordEncoder.encode(req.getPassword()))
                .fullName(fullName)
                .phone(req.getPhone())
                .bvn(bvn.getBvn())
                .profileImageUrl(profileImagePath)
                .referredBy(referrer)
                .roles(new HashSet<>(Set.of(userRole)))
                .enabled(true)
                .isVerified(true)
                .bvnVerified(true)
                .kycStatus(com.wattpay.wattpay_backend.dto.Enums.KycStatus.VERIFIED)
                .kycTier(com.wattpay.wattpay_backend.dto.Enums.KycTier.TIER_2)
                .tierUpdatedAt(LocalDateTime.now())
                .hasVirtualAccount(false)
                .walletBalance(BigDecimal.ZERO)
                .build();

                user = userRepo.save(user);
                
                user.setReferralCode(generateUniqueReferralCode(user.getId()));
                user = userRepo.save(user);

                // External services
                transactionService.createFwCustomer(user);
                transactionService.createVirtualAccountForUser(user);

                user.setHasVirtualAccount(true);
                userRepo.save(user);

                return ResponseEntity.ok().build();
        }

        @Transactional
        public ResponseEntity<?> verifyNinAndRegister(VerifyNinAndRegisterRequest req) {

                if (userRepo.existsByEmail(req.getEmail())) {
                        throw new IllegalArgumentException("Account already linked to this email");
                }

                // 1️⃣ VERIFY NIN via eCitizen
                NinKycVerifyOtpRequest verifyRequest = new NinKycVerifyOtpRequest();
                verifyRequest.setSessionId(req.getSessionId());
                verifyRequest.setOtp(req.getOtp());

                Map response = eCitizenClient.verifyNinOtp(verifyRequest);

                if (response == null || response.get("data") == null) {
                        throw new IllegalArgumentException("NIN verification failed");
                }

                Map data = (Map) response.get("data");

                String nin = getString(data, "nin");
                String firstName = getString(data, "firstname");
                String lastName = getString(data, "surname");

                if (firstName == null) firstName = getString(data, "firstName");
                if (lastName == null) lastName = getString(data, "lastName");

                String fullName = buildFullName(firstName, lastName, req.getEmail());

                // 2️⃣ ROLE
                Role userRole = roleRepo.findByName("ROLE_USER")
                        .orElseGet(() -> roleRepo.save(new Role(null, "ROLE_USER")));

                // 3️⃣ REFERRAL
                User referrer = resolveReferrer(req.getReferralCode(), req.getEmail());

                // 4️⃣ CREATE USER
                User user = User.builder()
                        .email(req.getEmail())
                        .password(passwordEncoder.encode(req.getPassword()))
                        .fullName(fullName)
                        .phone(req.getPhone())
                        .nin(nin)
                        .referredBy(referrer)
                        .roles(new HashSet<>(Set.of(userRole)))
                        .enabled(true)
                        .isVerified(true)
                        .ninVerified(true)
                        .kycStatus(com.wattpay.wattpay_backend.dto.Enums.KycStatus.VERIFIED)
                        .kycTier(com.wattpay.wattpay_backend.dto.Enums.KycTier.TIER_2)
                        .tierUpdatedAt(LocalDateTime.now())
                        .hasVirtualAccount(false)
                        .walletBalance(BigDecimal.ZERO)
                        .build();

                user = userRepo.save(user);

                user.setReferralCode(generateUniqueReferralCode(user.getId()));
                user = userRepo.save(user);

                log.info("✅ User created via NIN | email={}", user.getEmail());

                // 5️⃣ CREATE FW CUSTOMER
                transactionService.createFwCustomer(user);

                // 🔥 6️⃣ CREATE VIRTUAL ACCOUNT USING NIN
                transactionService.createVirtualAccountForUser(user);

                user.setHasVirtualAccount(true);
                userRepo.save(user);

                log.info("🎉 NIN registration complete with VA | email={}", user.getEmail());

                return ResponseEntity.ok().build();
        }


        private String getString(Map data, String key) {
                Object value = data.get(key);
                return value == null ? null : value.toString();
        }

        private String buildFullName(String firstName, String lastName, String fallbackEmail) {
                String fullName = ((firstName == null ? "" : firstName) + " " +
                        (lastName == null ? "" : lastName)).trim();

                if (!fullName.isBlank()) {
                        return fullName;
                }

                return fallbackEmail.split("@")[0];
        }


        public AuthResponse refreshAccessToken(String refreshTokenStr, HttpServletRequest request) {
                RefreshToken refreshToken = refreshTokenRepo.findByToken(refreshTokenStr)
                        .map(refreshTokenService::verifyExpiration)
                        .orElseThrow(() -> new RuntimeException("Invalid refresh token"));

                var user = refreshToken.getUser();
                String newAccessToken = jwtUtil.generateToken(user.getEmail());
                UserSession session = sessionService.createSession(user, refreshTokenStr, request);

                return new AuthResponse(
                        newAccessToken,
                        jwtUtil.getExpiryMillis(),
                        "Bearer",
                        refreshToken.getToken(),
                        session.getSessionId()
                );
        }


        private String generateUniqueReferralCode(Long userId) {
                String code;

                do {
                        String random = String.format("%04d", SECURE_RANDOM.nextInt(10000));
                        code = "WP" + userId + random;
                } while (userRepo.existsByReferralCode(code));

                return code;
        }
        

        private User resolveReferrer(String referralCode, String newUserEmail) {
                if (referralCode == null || referralCode.isBlank()) {
                        return null;
                }

                User referrer = userRepo.findByReferralCode(referralCode.trim().toUpperCase())
                        .orElseThrow(() -> new IllegalArgumentException("Invalid referral code"));

                if (referrer.getEmail().equalsIgnoreCase(newUserEmail)) {
                        throw new IllegalArgumentException("You cannot use your own referral code");
                }

                return referrer;
        }

        @Transactional
        public void forgotPassword(String email) {
                Optional<User> optionalUser = userRepo.findByEmailIgnoreCase(email);

                if (optionalUser.isEmpty()) {
                        return; // prevent email enumeration
                }

                User user = optionalUser.get();

                String otp = String.valueOf(new SecureRandom().nextInt(900000) + 100000);

                user.setPasswordResetOtp(passwordEncoder.encode(otp));
                user.setPasswordResetOtpExpiresAt(LocalDateTime.now().plusMinutes(10));

                userRepo.save(user);

                emailNotificationService.sendPasswordResetEmail(user, otp);
        }

        @Transactional
        public void resetPassword(String email, String otp, String newPassword) {
                User user = userRepo.findByEmailIgnoreCase(email)
                        .orElseThrow(() -> new RuntimeException("Invalid reset request"));

                if (user.getPasswordResetOtp() == null ||
                        user.getPasswordResetOtpExpiresAt() == null ||
                        user.getPasswordResetOtpExpiresAt().isBefore(LocalDateTime.now())) {
                        throw new RuntimeException("Reset code expired");
                }

                if (!passwordEncoder.matches(otp, user.getPasswordResetOtp())) {
                        throw new RuntimeException("Invalid reset code");
                }

                user.setPassword(passwordEncoder.encode(newPassword));
                user.setPasswordResetOtp(null);
                user.setPasswordResetOtpExpiresAt(null);

                userRepo.save(user);
        }

}
