package com.wattpay.wattpay_backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.config.FlutterwaveConfig;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.requests.TransactionRequest;
import com.wattpay.wattpay_backend.dto.responses.TransactionResponse;
import com.wattpay.wattpay_backend.model.*;
import com.wattpay.wattpay_backend.provider.providus.dto.PaymentResponse;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final FlutterwaveConfig config;
    private final TransactionRepository transactionRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();
    private final UserRepository userRepository;


    // public TransactionResponse initiatePayment(String userEmail, TransactionRequest request) {
    //     log.info("🚀 Initiating Flutterwave payment for user: {}", userEmail);
    //     log.debug("Request details: {}", request);

    //     var user = userRepository.findByEmail(userEmail)
    //             .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

    //     String reference = UUID.randomUUID().toString();

    //     // Save pending transaction
    //     Transaction transaction = Transaction.builder()
    //             .reference(reference)
    //             .description(request.getDescription())
    //             .amount(request.getAmount())
    //             .user(user)
    //             .status(TransactionStatus.PENDING)
    //             .type(TransactionType.DEBIT)
    //             .provider("FLUTTERWAVE")
    //             .build();

    //     transactionRepository.save(transaction);
    //     log.info("🧾 Saved pending transaction with reference: {}", reference);

    //     // Prepare WebClient
    //     WebClient webClient = WebClient.builder()
    //             .baseUrl(flutterwaveBaseUrl)
    //             .defaultHeader("Authorization", "Bearer " + flutterwaveSecretKey)
    //             .build();

    //     // Build payload
    //     Map<String, Object> payload = new HashMap<>();
    //     payload.put("tx_ref", reference);
    //     payload.put("amount", request.getAmount().setScale(2, BigDecimal.ROUND_HALF_UP).toString());
    //     payload.put("currency", "NGN");
    //     payload.put("redirect_url", request.getRedirectUrl());
    //     payload.put("payment_options", "card, banktransfer, ussd");
    //     payload.put("customer", Map.of(
    //             "email", user.getEmail(),
    //             "name", user.getFullName()
    //     ));
    //     payload.put("customizations", Map.of(
    //             "title", "WattPay Payment",
    //             "description", request.getDescription()
    //     ));

    //     log.info("📦 Sending Flutterwave payload: {}", payload);

    //     try {
    //         var response = webClient.post()
    //                 .uri("/payments")
    //                 .bodyValue(payload)
    //                 .retrieve()
    //                 .bodyToMono(Map.class)
    //                 .block();

    //         log.info("✅ Flutterwave response: {}", response);

    //         if (response == null || response.get("data") == null) {
    //             log.error("❌ Invalid response from Flutterwave: {}", response);
    //             throw new RuntimeException("Invalid response from Flutterwave");
    //         }

    //         Map<?, ?> data = (Map<?, ?>) response.get("data");
    //         String checkoutUrl = (String) data.get("link");

    //         log.info("💳 Payment initialized successfully. Checkout URL: {}", checkoutUrl);
    //         return new TransactionResponse(checkoutUrl, reference);

    //     } catch (WebClientResponseException e) {
    //         log.error("❌ Flutterwave API Error [{}]: {}", e.getRawStatusCode(), e.getResponseBodyAsString());
    //         throw new RuntimeException("Flutterwave API error: " + e.getResponseBodyAsString(), e);
    //     } catch (Exception e) {
    //         log.error("⚠️ Unexpected error during payment initiation", e);
    //         throw new RuntimeException("Failed to initiate payment", e);
    //     }
    // }


    public TransactionResponse initiatePayment(String userEmail, TransactionRequest request) {
        try {
            String reference = UUID.randomUUID().toString();
            var user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));
            TransactionType transactionType;

            if (request.getPaymentType() != null && request.getPaymentType().equalsIgnoreCase("TOPUP")) {
                transactionType = TransactionType.CREDIT;
            } else {
                transactionType = TransactionType.DEBIT;
            }


            Transaction tx = new Transaction();
            tx.setAmount(request.getAmount());
            tx.setDescription(request.getDescription());
            tx.setReference(reference);
            tx.setProvider("FLUTTERWAVE");
            tx.setStatus(TransactionStatus.PENDING);
            tx.setUser(user);
            tx.setPaymentType(request.getPaymentType().toUpperCase());
            tx.setType(transactionType);
            tx.setCreatedAt(LocalDateTime.now());
            transactionRepository.save(tx);

            // Build payment payload
            Map<String, Object> payload = new HashMap<>();
            payload.put("tx_ref", tx.getReference());
            payload.put("amount", tx.getAmount());
            payload.put("currency", "NGN");
            payload.put("redirect_url", config.getRedirectUrl());
            payload.put("customer", Map.of(
                    "email", user.getEmail(),
                    "name", user.getFullName()
            ));
            payload.put("payment_options", "card,banktransfer,ussd");
            payload.put("customizations", Map.of(
                    "title", "WattPay Transaction",
                    "description", tx.getDescription()
            ));

            // Call Flutterwave API
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(config.getSecretKey());
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                    config.getBaseUrl() + "/payments",
                    entity,
                    String.class
            );

            JsonNode json = mapper.readTree(response.getBody());
            if ("success".equals(json.path("status").asText())) {
                String link = json.path("data").path("link").asText();
                return new TransactionResponse(link, reference);
            } else {
                throw new RuntimeException("Flutterwave API error: " + json);
            }

        } catch (Exception e) {
            log.error("Payment initiation failed", e);
            throw new RuntimeException("Error initiating payment: " + e.getMessage());
        }
    }
    
    // public void handleWebhook(Map<String, Object> event) {
    //     log.info("📥 Received webhook event: {}", event);

    //     String txRef = (String) event.get("tx_ref");
    //     String status = (String) event.get("status");

    //     var transaction = transactionRepository.findAll().stream()
    //             .filter(t -> t.getReference().equals(txRef))
    //             .findFirst()
    //             .orElseThrow(() -> new RuntimeException("Transaction not found"));

    //     if ("successful".equalsIgnoreCase(status)) {
    //         transaction.setStatus(TransactionStatus.SUCCESS);
    //         transaction.setType(TransactionType.CREDIT);

    //         // Update user balance
    //         User user = transaction.getUser();
    //         user.setWalletBalance(user.getWalletBalance().add(transaction.getAmount()));
    //         userRepository.save(user);

    //         log.info("💰 Transaction successful — updated wallet for user: {}", user.getEmail());
    //     } else {
    //         transaction.setStatus(TransactionStatus.FAILED);
    //         log.warn("❌ Transaction failed for tx_ref: {}", txRef);
    //     }

    //     transactionRepository.save(transaction);
    // }

    public ResponseEntity<String> handleCallback(String status, String transactionId, String txRef) {
        log.info("Callback received - status: {}, txRef: {}", status, txRef);

        Transaction tx = transactionRepository.findByReference(txRef)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + txRef));

        if ("successful".equalsIgnoreCase(status)) {
            tx.setStatus(TransactionStatus.SUCCESS);
            tx.setUpdatedAt(LocalDateTime.now());
            transactionRepository.save(tx);

            if (tx.getPaymentType().equalsIgnoreCase("TOPUP")) {
                User user = tx.getUser();
                user.setWalletBalance(user.getWalletBalance().add(tx.getAmount()));
                userRepository.save(user);
                log.info("✅ Wallet credited successfully for user {}", user.getEmail());
            }

            return ResponseEntity.ok("Payment Successful");
        } else {
            tx.setStatus(TransactionStatus.FAILED);
            tx.setUpdatedAt(LocalDateTime.now());
            transactionRepository.save(tx);
            return ResponseEntity.ok("Payment Failed");
        }
    }

    // 💳 Get user's transaction history != CANCELLED
    public List<Transaction> getUserTransactions(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));

        // Fetch only non-cancelled transactions
        return transactionRepository.findByUserAndStatusNotOrderByCreatedAtDesc(user, TransactionStatus.CANCELLED);
    }


    public void markAsCancelled(String txRef) {
        Transaction transaction = transactionRepository.findByReference(txRef)
                .orElseThrow(() -> new RuntimeException("Transaction not found with txRef: " + txRef));

        transaction.setStatus(TransactionStatus.CANCELLED);
        transactionRepository.save(transaction);
    }


}
