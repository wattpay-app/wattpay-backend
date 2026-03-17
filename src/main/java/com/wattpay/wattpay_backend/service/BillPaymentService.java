package com.wattpay.wattpay_backend.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.model.BillPayment;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillPaymentService {

    private final CoralPayService coralPayService;
    private final WalletService walletService;
    private final BillPaymentRepository billPaymentRepository;
    private final UserRepository userRepository;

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
            walletService.debitWallet(userId, amount);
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
                    walletService.creditWallet(user.getId(), amount);
                    log.info("Wallet reversal completed for userId {}", user.getId());
                }

            } catch (Exception rollbackError) {
                log.error("⚠️ Wallet reversal failed: {}", rollbackError.getMessage(), rollbackError);
            }

            throw new RuntimeException("Payment failed: " + e.getMessage());
        }
    }


}