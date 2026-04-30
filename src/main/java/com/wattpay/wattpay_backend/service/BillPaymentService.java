package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.model.BillPayment;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.math.RoundingMode;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillPaymentService {

    private final CoralPayService coralPayService;
    private final WalletService walletService;
    private final BillPaymentRepository billPaymentRepository;
    private final UserRepository userRepository;
    private final FirebaseNotificationService firebaseNotificationService;
    private final UserDeviceTokenRepository userDeviceTokenRepository;

    @Transactional
    public Object vendBill(String userEmail, Map<String, Object> payload) {

        log.info("🔹 Starting bill vending for user: {}", userEmail);

        try {
            // 🔹 Fetch user
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));
            Long userId = user.getId();
            log.info("User found. ID: {}", userId);

            BigDecimal amount = new BigDecimal(payload.get("amount").toString());
            String reference = "WTP_" + UUID.randomUUID();

            log.info("Generated payment reference: {}", reference);
            log.info("Bill amount: {}", amount);

            // 🔹 Debit wallet
            log.info("Debiting wallet for userId: {} amount: {}", userId, amount);
            // walletService.debitWallet(userId, amount);
            walletService.debitWallet(
                userId,
                amount,
                "Bill payment: " + payload.get("packageSlug")
            );

            log.info("Wallet debit successful");

            // 🔹 Create initial payment record with PENDING
            BillPayment payment = new BillPayment();
            payment.setReference(reference);
            payment.setUserId(userId);
            payment.setProvider("CORALPAY");
            payment.setCustomerId(payload.get("customerId").toString());
            payment.setPackageSlug(payload.get("packageSlug").toString());
            payment.setAmount(amount);
            payment.setStatus("PENDING");
            payment.setCreatedAt(LocalDateTime.now());

            billPaymentRepository.save(payment);
            log.info("Bill payment record saved with status PENDING. Ref: {}", reference);

            payload.put("paymentReference", reference);
            payload.put("channel", "WEB");

            log.info("Calling CoralPay API with payload: {}", payload);

            // 🔹 Call CoralPay
            Map<String, Object> response = (Map<String, Object>) coralPayService.processPayment(payload);

            log.info("CoralPay response received for ref {}: {}", reference, response);

            // 🔹 Save full CoralPay response into BillPayment
            Map<String, Object> responseData = (Map<String, Object>) response.get("responseData");

            payment.setStatus("SUCCESS");
            payment.setTransactionId(responseData.get("transactionId") != null
                    ? responseData.get("transactionId").toString() : null);
            payment.setPaymentReference(responseData.get("paymentReference") != null
                    ? responseData.get("paymentReference").toString() : reference);
            payment.setPackageName(responseData.get("packageName") != null
                    ? responseData.get("packageName").toString() : null);
            payment.setWalletBalance(responseData.get("walletBalance") != null
                    ? new BigDecimal(responseData.get("walletBalance").toString()) : null);
            payment.setNarration(responseData.get("narration") != null
                    ? responseData.get("narration").toString() : null);
            payment.setConvenienceFee(responseData.get("convenienceFee") != null
                    ? new BigDecimal(responseData.get("convenienceFee").toString()) : null);
            payment.setCustomerMessage(responseData.get("customerMessage") != null
                    ? responseData.get("customerMessage").toString() : null);

            // Save token info as JSON string (optional: create a separate Token entity)
            if (responseData.get("tokenData") != null) {
                payment.setTokenData(new ObjectMapper().writeValueAsString(responseData.get("tokenData")));
            }

            billPaymentRepository.save(payment);
            log.info("Payment SUCCESS for reference {} saved with full response", reference);

            // ✅ Apply cashback/referral reward after successful vend
            applyReferralAndCashbackRewards(user, payment, responseData);

            return response;


        } catch (Exception e) {
            log.error("❌ Bill payment failed for user {}. Error: {}", userEmail, e.getMessage(), e);

            // 🔹 Attempt rollback
            try {
                String reference = payload.getOrDefault("paymentReference", "UNKNOWN").toString();
                Optional<BillPayment> optionalPayment = billPaymentRepository.findByReference(reference);
                BillPayment payment = optionalPayment.orElse(null);

                if (payment != null) {
                    payment.setStatus("FAILED");
                    billPaymentRepository.save(payment);
                    log.info("Payment status updated to FAILED for ref {}", reference);
                }

                BigDecimal amount = new BigDecimal(payload.get("amount").toString());
                User user = userRepository.findByEmail(userEmail).orElse(null);
                if (user != null) {
                    walletService.creditWallet(
                        user.getId(),
                        amount,
                        "Reversal",
                        "REVERSAL"
                    );
                    log.info("Wallet reversal completed for userId {}", user.getId());
                }

            } catch (Exception rollbackError) {
                log.error("⚠️ Wallet reversal failed: {}", rollbackError.getMessage(), rollbackError);
            }

            throw new RuntimeException("Payment failed: " + e.getMessage());
        }
    }


    private void applyReferralAndCashbackRewards(
        User user,
        BillPayment payment,
        Map<String, Object> responseData
    ) {
        try {
            String billerName = resolveBillerName(payment, responseData);
            BigDecimal amount = payment.getAmount();

            BigDecimal commission = calculateCommission(billerName, amount);

            if (commission.compareTo(BigDecimal.ZERO) <= 0) {
                log.info("No commission reward configured for biller: {}", billerName);
                return;
            }

            // ✅ Cashback is always 50% of commission
            BigDecimal cashbackReward = percentageOf(commission, BigDecimal.valueOf(50));

            walletService.creditWallet(
                    user.getId(),
                    cashbackReward,
                    "Cashback reward",
                    "CASHBACK"
            );

            firebaseNotificationService.sendCashbackReward(
                    userDeviceTokenRepository.findAllByUser(user),
                    cashbackReward.toPlainString()
            );

            user.setReferralRewardBalance(
                    user.getReferralRewardBalance() == null
                            ? cashbackReward
                            : user.getReferralRewardBalance().add(cashbackReward)
            );

            userRepository.save(user);

            log.info(
                    "Cashback reward applied | user={} cashback={} commission={}",
                    user.getEmail(),
                    cashbackReward,
                    commission
            );

            // ✅ Referral milestone reward
            processReferralMilestoneReward(user);

        } catch (Exception e) {
            log.error(
                    "⚠️ Reward processing failed for payment {}: {}",
                    payment.getReference(),
                    e.getMessage(),
                    e
            );
        }
    }

    private void processReferralMilestoneReward(User transactingUser) {
        User referrer = transactingUser.getReferredBy();

        if (referrer == null) {
            return;
        }

        List<User> referredUsers = userRepository.findByReferredBy(referrer);

        long qualifiedReferralCount = referredUsers.stream()
                .filter(referredUser ->
                        billPaymentRepository.existsByUserIdAndStatus(
                                referredUser.getId(),
                                "SUCCESS"
                        )
                )
                .count();

        int eligibleMilestones = (int) (qualifiedReferralCount / 5);
        int alreadyPaidMilestones = referrer.getReferralMilestonesPaid() == null
                ? 0
                : referrer.getReferralMilestonesPaid();

        int unpaidMilestones = eligibleMilestones - alreadyPaidMilestones;

        if (unpaidMilestones <= 0) {
            log.info(
                    "No referral milestone due | referrer={} qualified={} paidMilestones={}",
                    referrer.getEmail(),
                    qualifiedReferralCount,
                    alreadyPaidMilestones
            );
            return;
        }

        BigDecimal referralReward = BigDecimal.valueOf(1000L)
                .multiply(BigDecimal.valueOf(unpaidMilestones));

        walletService.creditWallet(
                referrer.getId(),
                referralReward,
                "Referral milestone reward: " + (unpaidMilestones * 5) + " qualified referrals",
                "REFERRAL"
        );

        firebaseNotificationService.sendReferralReward(
                userDeviceTokenRepository.findAllByUser(referrer),
                referralReward.toPlainString()
        );

        referrer.setReferralMilestonesPaid(eligibleMilestones);
        referrer.setReferralRewardBalance(
                referrer.getReferralRewardBalance() == null
                        ? referralReward
                        : referrer.getReferralRewardBalance().add(referralReward)
        );

        userRepository.save(referrer);

        log.info(
                "Referral milestone reward applied | referrer={} qualified={} milestonesPaid={} reward={}",
                referrer.getEmail(),
                qualifiedReferralCount,
                eligibleMilestones,
                referralReward
        );
    }

    private String resolveBillerName(BillPayment payment, Map<String, Object> responseData) {
        if (payment.getPackageName() != null && !payment.getPackageName().isBlank()) {
            return payment.getPackageName();
        }

        if (responseData.get("packageName") != null) {
            return responseData.get("packageName").toString();
        }

        if (payment.getPackageSlug() != null) {
            return payment.getPackageSlug();
        }

        return "";
    }

    private BigDecimal percentageOf(BigDecimal amount, BigDecimal percent) {
        return amount
                .multiply(percent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateCommission(String billerName, BigDecimal amount) {
        String name = normalizeBillerName(billerName);

        // Cable TV
        if (containsAny(name, "DSTV", "GOTV", "STARTIMES", "SHOWMAX")) {
            return percentCapped(amount, "1.50", null);
        }

        // DISCOs
        if (containsAny(name, "EKEDC")) return percentCapped(amount, "2.00", "4000");
        if (containsAny(name, "ABA POWER", "APLE")) return percentCapped(amount, "2.00", "1000");
        if (containsAny(name, "BEDC")) return percentCapped(amount, "2.00", "4000");
        if (containsAny(name, "EEDC")) return percentCapped(amount, "1.30", "1000");
        if (containsAny(name, "YEDC")) return percentCapped(amount, "0.70", "500");
        if (containsAny(name, "PHEDC")) return percentCapped(amount, "1.10", "2000");
        if (containsAny(name, "AEDC")) return percentCapped(amount, "1.80", null);
        if (containsAny(name, "KEDCO")) return percentCapped(amount, "1.00", null);
        if (containsAny(name, "IKEDC")) return percentCapped(amount, "0.70", null);
        if (containsAny(name, "KAEDCO")) return percentCapped(amount, "2.30", null);
        if (containsAny(name, "JEDC")) return percentCapped(amount, "1.30", "2000");
        if (containsAny(name, "IBEDC")) return percentCapped(amount, "0.90", null);

        // Telco
        if (containsAny(name, "MTN POSTPAID")) return percentCapped(amount, "0.50", "500");
        if (containsAny(name, "MTN", "AIRTEL NIGERIA")) return percentCapped(amount, "3.00", null);
        if (containsAny(name, "GLO NIGERIA", "9MOBILE NIGERIA")) return percentCapped(amount, "4.00", null);

        // Education
        if (containsAny(name, "JAMB")) return percentCapped(amount, "3.00", null);

        // Internet
        if (containsAny(name, "IPNX")) return percentCapped(amount, "0.20", "1000");
        if (containsAny(name, "SWIFT NETWORK")) return percentCapped(amount, "0.50", null);
        if (containsAny(name, "SMILE")) return percentCapped(amount, "2.50", null);
        if (containsAny(name, "VDT")) return percentCapped(amount, "1.00", "1500");

        // Transport
        if (containsAny(name, "LASG COWRY CARD")) return BigDecimal.valueOf(50);
        if (containsAny(name, "SHUTTLERS")) return percentCapped(amount, "1.00", "1000");
        if (containsAny(name, "KARRYGO")) return percentCapped(amount, "0.50", "500");
        if (containsAny(name, "TRIPS LOCAL")) return BigDecimal.valueOf(150);
        if (containsAny(name, "TRIPS INTL")) return percentCapped(amount, "2.00", null);
        if (containsAny(name, "WAKANOW")) return percentCapped(amount, "0.50", "1000");
        if (containsAny(name, "LCC")) return BigDecimal.valueOf(30);

        // Gaming
        if (containsAny(name, "BET9JA AGENT")) return BigDecimal.valueOf(50);
        if (containsAny(name, "BET9JA", "BETKING")) return percentCapped(amount, "0.30", "500");
        if (containsAny(name, "HALLABET", "ACCESSBET")) return percentCapped(amount, "0.50", "1000");
        if (containsAny(name, "ZOOMLIFESTYLE")) return percentCapped(amount, "0.10", null);
        if (containsAny(name, "MLOTTO", "WESTERN LOTTO", "BANGBET", "NAIRABET", "BETWAY", "NAIJABET", "1XBET")) {
            return percentCapped(amount, "0.20", "1000");
        }
        if (containsAny(name, "WINNERS GOLDEN BET", "SUPABET", "LIVESCOREBET", "MERRYBET", "BETLAND", "CLOUDBET")) {
            return percentCapped(amount, "0.10", "1000");
        }
        if (containsAny(name, "25LOTTO", "BETBABA", "PREMIER LOTTO", "LUCKYBET", "GINGERBET")) {
            return percentCapped(amount, "0.50", "500");
        }
        if (containsAny(name, "MSPORT", "SPORTYBET")) return percentCapped(amount, "0.20", "200");
        if (containsAny(name, "MEGAMILLIONS NAIJA")) return percentCapped(amount, "4.00", null);
        if (containsAny(name, "WINNERS GOLDEN CHANCE")) return percentCapped(amount, "0.10", null);
        if (containsAny(name, "SUREBET")) return percentCapped(amount, "1.00", null);
        if (containsAny(name, "GREENLOTTO", "ELIESTLOTTO")) return percentCapped(amount, "0.30", "1000");
        if (containsAny(name, "BETPAWA")) return percentCapped(amount, "2.00", "1000");
        if (containsAny(name, "FOOTBALL.COM")) return percentCapped(amount, "0.25", "400");

        // Solar
        if (containsAny(name, "LUMOS")) return percentCapped(amount, "0.20", "500");
        if (containsAny(name, "HUSK POWER")) return percentCapped(amount, "3.00", null);
        if (containsAny(name, "GREEN LIGHT PLANET")) return percentCapped(amount, "0.50", "500");

        if (containsAny(name, "BUYPOWER GRID", "SOSSAI", "A4T", "BEE BEE JUMP", "CLOUD ENERGY", "9SOLAR")) {
            return percentCapped(amount, "5.00", null);
        }

        if (containsAny(name, "ZOLA ELECTRIC")) return percentCapped(amount, "4.00", null);
        if (containsAny(name, "ASOLAR")) return percentCapped(amount, "1.00", null);

        if (containsAny(name, "A1 POWER TECHNOLOGIES", "WAVELENGTH")) {
            return percentCapped(amount, "0.30", "1000");
        }

        if (containsAny(name, "SWITCH SOLAR", "PRIVIDA")) {
            return percentCapped(amount, "0.30", "500");
        }

        return BigDecimal.ZERO;
    }

    private BigDecimal percentCapped(BigDecimal amount, String percent, String cap) {
        BigDecimal commission = amount
                .multiply(new BigDecimal(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        if (cap == null) {
            return commission;
        }

        BigDecimal capAmount = new BigDecimal(cap);

        return commission.compareTo(capAmount) > 0 ? capAmount : commission;
    }

    private String normalizeBillerName(String value) {
        if (value == null) return "";

        return value
                .toUpperCase()
                .replace("-", " ")
                .replace("_", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword.toUpperCase())) {
                return true;
            }
        }

        return false;
    }


}