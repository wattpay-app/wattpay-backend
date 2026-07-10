package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.model.BillPayment;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserMeterRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.math.RoundingMode;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.repository.TransactionRepository;

import com.wattpay.wattpay_backend.model.UserMeter;
import com.wattpay.wattpay_backend.repository.UserMeterRepository;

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
    private final TransactionRepository transactionRepository;
    private final UserMeterRepository userMeterRepository;

    @Transactional
    public Object vendBill(String userEmail, Map<String, Object> payload) {

        log.info("🔹 Starting bill vending for user: {}", userEmail);

        ObjectMapper objectMapper = new ObjectMapper();

        String reference = "WTP_" + UUID.randomUUID();
        Transaction tx = null;

        try {
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

            Long userId = user.getId();

            BigDecimal amount = new BigDecimal(payload.get("amount").toString());

            log.info("Generated payment reference: {}", reference);
            log.info("Bill amount: {}", amount);

            walletService.debitWallet(
                    userId,
                    amount,
                    "Bill payment: " + payload.get("packageSlug")
            );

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

            tx = Transaction.builder()
                    .reference(reference)
                    .description("Bill payment: " + payload.get("packageSlug"))
                    .amount(amount)
                    .serviceFee(BigDecimal.ZERO)
                    .type(TransactionType.DEBIT)
                    .paymentType(payload.get("packageSlug").toString())
                    .paymentMethod("WALLET")
                    .status(TransactionStatus.PENDING)
                    .provider("CORALPAY")
                    .user(user)
                    .metadata(objectMapper.writeValueAsString(payload))
                    .createdAt(LocalDateTime.now())
                    .timestamp(LocalDateTime.now())
                    .build();

            transactionRepository.saveAndFlush(tx);

            payload.put("paymentReference", reference);
            payload.put("channel", "WEB");

            Map<String, Object> response =
                    (Map<String, Object>) coralPayService.processPayment(payload);

            Map<String, Object> responseData =
                    (Map<String, Object>) response.get("responseData");

            if (!isSuccessfulVend(responseData)) {
                String providerMessage = responseData != null
                        ? firstText(
                                responseData.get("customerMessage"),
                                responseData.get("narration"),
                                responseData.get("responseMessage")
                        )
                        : null;
                throw new RuntimeException(providerMessage != null
                        ? providerMessage
                        : "Bill vending failed");
            }

            payment.setStatus("SUCCESS");
            payment.setTransactionId(responseData.get("transactionId") != null
                    ? responseData.get("transactionId").toString()
                    : null);
            payment.setPaymentReference(responseData.get("paymentReference") != null
                    ? responseData.get("paymentReference").toString()
                    : reference);
            payment.setPackageName(responseData.get("packageName") != null
                    ? responseData.get("packageName").toString()
                    : null);
            payment.setWalletBalance(responseData.get("walletBalance") != null
                    ? new BigDecimal(responseData.get("walletBalance").toString())
                    : null);
            payment.setNarration(responseData.get("narration") != null
                    ? responseData.get("narration").toString()
                    : null);
            payment.setConvenienceFee(responseData.get("convenienceFee") != null
                    ? new BigDecimal(responseData.get("convenienceFee").toString())
                    : BigDecimal.ZERO);
            payment.setCustomerMessage(responseData.get("customerMessage") != null
                    ? responseData.get("customerMessage").toString()
                    : null);

            if (responseData.get("tokenData") != null) {
                payment.setTokenData(
                        objectMapper.writeValueAsString(responseData.get("tokenData"))
                );
            }

            billPaymentRepository.save(payment);

            Map<String, Object> txMetadata = new java.util.HashMap<>();
            txMetadata.put("originalPayload", payload);
            txMetadata.put("providerResponse", response);
            txMetadata.put("responseData", responseData);
            txMetadata.put("serviceFee", payment.getConvenienceFee());
            txMetadata.put("billAmount", amount);
            txMetadata.put("customerId", payload.get("customerId"));
            txMetadata.put("packageSlug", payload.get("packageSlug"));
            txMetadata.put("paymentReference", reference);

            if (responseData.get("tokenData") != null) {
                txMetadata.put("tokenData", responseData.get("tokenData"));

                String customerId = payload.get("customerId") != null
                        ? payload.get("customerId").toString()
                        : null;

                if (customerId != null && !customerId.isBlank()) {
                    Optional<UserMeter> meterOpt = userMeterRepository
                            .findFirstByUserAndMeterNumberOrderByIdDesc(user, customerId);

                    if (meterOpt.isEmpty()) {
                        meterOpt = userMeterRepository
                                .findFirstByUserAndAccountNumberOrderByIdDesc(user, customerId);
                    }

                    meterOpt.ifPresent(meter -> {
                        txMetadata.put("meterName", meter.getMeterName());
                        txMetadata.put("meterAddress", meter.getMeterAddress());
                        txMetadata.put("billerCode", meter.getBillerCode());
                        txMetadata.put("itemName", meter.getItemName());
                        txMetadata.put("meterNumber", meter.getMeterNumber());
                        txMetadata.put("meterType", meter.getMeterType());
                        txMetadata.put("billerName", meter.getBillerName());
                        txMetadata.put("itemCode", meter.getItemCode());
                    });
                }
            }

            tx.setStatus(TransactionStatus.SUCCESS);
            tx.setDescription(
                    responseData.get("packageName") != null
                            ? responseData.get("packageName").toString()
                            : "Bill payment: " + payload.get("packageSlug")
            );
            tx.setProviderReference(responseData.get("transactionId") != null
                    ? responseData.get("transactionId").toString()
                    : null);
            tx.setServiceFee(payment.getConvenienceFee() != null
                    ? payment.getConvenienceFee()
                    : BigDecimal.ZERO);
            tx.setMetadata(objectMapper.writeValueAsString(txMetadata));
            tx.setCompletedAt(LocalDateTime.now());
            tx.setUpdatedAt(LocalDateTime.now());

            transactionRepository.saveAndFlush(tx);

            applyReferralAndCashbackRewards(user, payment, responseData);

            log.info("✅ Bill payment SUCCESS | ref={}", reference);

            Map<String, Object> normalizedResponse = new HashMap<>(response);
            normalizedResponse.put("status", "success");
            normalizedResponse.put("message", "Bill payment successful");
            normalizedResponse.put("reference", reference);
            normalizedResponse.put("transaction", tx);

            return normalizedResponse;

        } catch (Exception e) {
            log.error("❌ Bill payment failed for user {}. Error: {}", userEmail, e.getMessage(), e);

            try {
                Optional<BillPayment> optionalPayment =
                        billPaymentRepository.findByReference(reference);

                optionalPayment.ifPresent(payment -> {
                    payment.setStatus("FAILED");
                    billPaymentRepository.save(payment);
                });

                Optional<Transaction> optionalTx =
                        transactionRepository.findByReference(reference);

                optionalTx.ifPresent(existingTx -> {
                    existingTx.setStatus(TransactionStatus.FAILED);
                    existingTx.setUpdatedAt(LocalDateTime.now());

                    try {
                        Map<String, Object> failedMeta = new java.util.HashMap<>();
                        failedMeta.put("originalPayload", payload);
                        failedMeta.put("error", e.getMessage());

                        existingTx.setMetadata(objectMapper.writeValueAsString(failedMeta));
                    } catch (Exception ignored) {}

                    transactionRepository.save(existingTx);
                });

                BigDecimal amount = new BigDecimal(payload.get("amount").toString());

                User user = userRepository.findByEmail(userEmail).orElse(null);

                if (user != null) {
                    walletService.creditWallet(
                            user.getId(),
                            amount,
                            "Reversal",
                            "REVERSAL"
                    );
                }

            } catch (Exception rollbackError) {
                log.error("⚠️ Wallet reversal/status update failed: {}", rollbackError.getMessage(), rollbackError);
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

            // Program 1: Cashback goes only to the paying user
            if (commission.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal cashbackReward = percentageOf(commission, BigDecimal.valueOf(50));

                walletService.creditWallet(
                        user.getId(),
                        cashbackReward,
                        "Cashback reward",
                        "CASHBACK"
                );

                runAfterCommitAsync(() -> firebaseNotificationService.sendCashbackReward(
                        userDeviceTokenRepository.findLatestByUser(user),
                        cashbackReward.toPlainString()
                ));

                log.info(
                        "Cashback reward applied | user={} cashback={} commission={}",
                        user.getEmail(),
                        cashbackReward,
                        commission
                );
            }

            // Program 2: Referral reward goes only to the referral code owner
            processReferralCodeOwnerMilestoneReward(user);

        } catch (Exception e) {
            log.error(
                    "⚠️ Reward processing failed for payment {}: {}",
                    payment.getReference(),
                    e.getMessage(),
                    e
            );
        }
    }

    private boolean isSuccessfulVend(Map<String, Object> responseData) {
        if (responseData == null) {
            return false;
        }

        String narration = firstText(responseData.get("narration"));
        if (narration != null && narration.toUpperCase().contains("VEND ERROR")) {
            return false;
        }

        if (responseData.get("tokenData") != null) {
            return true;
        }

        if (narration != null && narration.toUpperCase().contains("VEND SUCCESS")) {
            return true;
        }

        String customerMessage = firstText(responseData.get("customerMessage"));
        return customerMessage != null &&
                customerMessage.toUpperCase().contains("PAYMENT") &&
                !customerMessage.toUpperCase().contains("FAILED");
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) continue;
            String text = value.toString().trim();
            if (!text.isBlank() && !"null".equalsIgnoreCase(text)) {
                return text;
            }
        }
        return null;
    }


    private void processReferralCodeOwnerMilestoneReward(User referredUserWhoTransacted) {
    User referralCodeOwner = referredUserWhoTransacted.getReferredBy();

    if (referralCodeOwner == null) {
        return;
    }

    List<User> referredUsers = userRepository.findByReferredBy(referralCodeOwner);

    long qualifiedReferralCount = referredUsers.stream()
            .filter(referredUser ->
                    billPaymentRepository.existsByUserIdAndStatus(
                            referredUser.getId(),
                            "SUCCESS"
                    )
            )
            .count();

    int eligibleMilestones = (int) (qualifiedReferralCount / 5);
    int alreadyPaidMilestones = referralCodeOwner.getReferralMilestonesPaid() == null
            ? 0
            : referralCodeOwner.getReferralMilestonesPaid();

    int unpaidMilestones = eligibleMilestones - alreadyPaidMilestones;

    if (unpaidMilestones <= 0) {
        return;
    }

    BigDecimal referralReward = BigDecimal.valueOf(1000L)
            .multiply(BigDecimal.valueOf(unpaidMilestones));

    walletService.creditWallet(
            referralCodeOwner.getId(),
            referralReward,
            "Referral reward: ₦1,000 for every 5 qualified referrals",
            "REFERRAL"
    );

    runAfterCommitAsync(() -> firebaseNotificationService.sendReferralReward(
            userDeviceTokenRepository.findLatestByUser(referralCodeOwner),
            referralReward.toPlainString()
    ));

    referralCodeOwner.setReferralMilestonesPaid(eligibleMilestones);
    referralCodeOwner.setReferralRewardBalance(
            referralCodeOwner.getReferralRewardBalance() == null
                    ? referralReward
                    : referralCodeOwner.getReferralRewardBalance().add(referralReward)
    );

    userRepository.save(referralCodeOwner);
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

    @Transactional
    public int migrateExistingBillPaymentsToTransactions() {
        List<BillPayment> billPayments = billPaymentRepository.findAll();

        int created = 0;

        for (BillPayment bp : billPayments) {
            if (bp.getReference() == null || bp.getReference().isBlank()) {
                continue;
            }

            if (transactionRepository.existsByReference(bp.getReference())) {
                continue;
            }

            User user = userRepository.findById(bp.getUserId()).orElse(null);
            if (user == null) {
                log.warn("Skipping bill payment migration. User not found | billPaymentId={} userId={}",
                        bp.getId(), bp.getUserId());
                continue;
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("migratedFromBillPayment", true);
            metadata.put("billPaymentId", bp.getId());
            metadata.put("customerId", bp.getCustomerId());
            metadata.put("packageSlug", bp.getPackageSlug());
            metadata.put("packageName", bp.getPackageName());
            metadata.put("paymentReference", bp.getPaymentReference());
            metadata.put("transactionId", bp.getTransactionId());
            metadata.put("providerReference", bp.getProviderReference());
            metadata.put("tokenData", bp.getTokenData());

            TransactionStatus status = "SUCCESS".equalsIgnoreCase(bp.getStatus())
                    ? TransactionStatus.SUCCESS
                    : "FAILED".equalsIgnoreCase(bp.getStatus())
                        ? TransactionStatus.FAILED
                        : TransactionStatus.PENDING;

            Transaction tx = Transaction.builder()
                    .reference(bp.getReference())
                    .description(
                            bp.getPackageName() != null && !bp.getPackageName().isBlank()
                                    ? bp.getPackageName()
                                    : "Bill payment: " + bp.getPackageSlug()
                    )
                    .amount(bp.getAmount())
                    .serviceFee(
                            bp.getConvenienceFee() != null
                                    ? bp.getConvenienceFee()
                                    : BigDecimal.ZERO
                    )
                    .type(TransactionType.DEBIT)
                    .paymentType(bp.getPackageSlug())
                    .paymentMethod(
                            bp.getChannel() != null && !bp.getChannel().isBlank()
                                    ? bp.getChannel()
                                    : "WALLET"
                    )
                    .status(status)
                    .provider(
                            bp.getProvider() != null && !bp.getProvider().isBlank()
                                    ? bp.getProvider()
                                    : "CORALPAY"
                    )
                    .providerReference(
                            bp.getProviderReference() != null
                                    ? bp.getProviderReference()
                                    : bp.getTransactionId()
                    )
                    .user(user)
                    .metadata(writeJson(metadata))
                    .createdAt(bp.getCreatedAt() != null ? bp.getCreatedAt() : LocalDateTime.now())
                    .timestamp(bp.getCreatedAt() != null ? bp.getCreatedAt() : LocalDateTime.now())
                    .completedAt(
                            "SUCCESS".equalsIgnoreCase(bp.getStatus())
                                    ? bp.getCreatedAt()
                                    : null
                    )
                    .build();

            transactionRepository.save(tx);
            created++;
        }

        log.info("✅ BillPayment migration completed. Created {} transaction records", created);

        return created;
    }

    private String writeJson(Map<String, Object> value) {
        try {
            return new ObjectMapper().writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }


}
