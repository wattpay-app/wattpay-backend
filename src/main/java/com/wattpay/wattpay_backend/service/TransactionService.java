package com.wattpay.wattpay_backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.config.FlutterwaveConfig;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.requests.PayoutRequest;
import com.wattpay.wattpay_backend.dto.requests.TransactionRequest;
import com.wattpay.wattpay_backend.dto.responses.OutflowTransactionResponse;
import com.wattpay.wattpay_backend.dto.responses.PaginatedTransactionResponse;
import com.wattpay.wattpay_backend.dto.responses.RecentPayoutRecipientResponse;
import com.wattpay.wattpay_backend.dto.responses.TransactionResponse;
import com.wattpay.wattpay_backend.dto.responses.TransactionSummaryDTO;
import com.wattpay.wattpay_backend.exception.CustomException;
import com.wattpay.wattpay_backend.model.*;
import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveService;
import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveUtils;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillPaymentRequest;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillPaymentResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillStatusResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.CheckPaymentResponse;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.transaction.annotation.Transactional;
import com.fasterxml.jackson.core.type.TypeReference;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;


@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final FlutterwaveConfig config;
    private final TransactionRepository transactionRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final BillPaymentRepository billPaymentRepository;

    private final FirebaseNotificationService firebaseNotificationService;
    private final UserDeviceTokenRepository userDeviceTokenRepository;

    private final WalletService walletService;
    private final KycLimitValidationService kycLimitValidationService;
    

    @Autowired
    FlutterwaveService flutterwaveService;


    @Transactional
    public TransactionResponse initiatePayment(String userEmail, TransactionRequest request) {
        String reference = "WP-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        try {
            // 🔹 Load user
            var user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

            TransactionType transactionType =
                    "TOPUP".equalsIgnoreCase(request.getPaymentType()) ? TransactionType.CREDIT : TransactionType.DEBIT;

            // 🔹 Initialize base transaction
            String metadataJson = mapper.writeValueAsString(request.getMetadata());
            Transaction tx = Transaction.builder()
                    .amount(request.getAmount())
                    .serviceFee(request.getServiceFee())
                    .description(request.getDescription())
                    .reference(reference)
                    .paymentType(request.getPaymentType().toUpperCase())
                    .paymentMethod(request.getPaymentMethod().toUpperCase())
                    .type(transactionType)
                    .provider("FLUTTERWAVE BILL PAYMENT")
                    .status(TransactionStatus.PENDING)
                    .user(user)
                    .metadata(metadataJson)
                    .createdAt(LocalDateTime.now())
                    .build();
            transactionRepository.save(tx);

            Map<String, Object> meta = request.getMetadata();

            // 🔹 WALLET payment handling
            if ("WALLET".equalsIgnoreCase(request.getPaymentMethod())) {

                BigDecimal currentBalance = user.getWalletBalance() != null ? user.getWalletBalance() : BigDecimal.ZERO;

                // Total deduction = amount + service fee
                BigDecimal totalDeduction = request.getAmount()
                        .add(request.getServiceFee() != null ? request.getServiceFee() : BigDecimal.ZERO);

                if (currentBalance.compareTo(totalDeduction) < 0) {
                    throw new CustomException("Insufficient wallet balance", HttpStatus.BAD_REQUEST);
                }

                kycLimitValidationService.validateDailyOutflow(user, totalDeduction);

                BigDecimal newBalance = currentBalance.subtract(totalDeduction);
                // user.setWalletBalance(newBalance);

                // // Save updated wallet balance
                // userRepository.saveAndFlush(user);

                walletService.debitWallet(
                        user.getId(),
                        totalDeduction,
                        "Bill Payment"
                );


                // Optional debug/log
                log.info("💰 Wallet debited | userId={} | amount={} | serviceFee={} | newBalance={}",
                        user.getId(), request.getAmount(), request.getServiceFee(), newBalance);

                // 🔹 Build bill payment request
                BillPaymentRequest billReq = new BillPaymentRequest();
                billReq.setBillerCode((String) meta.get("billerCode"));
                billReq.setItemCode((String) meta.get("itemCode"));
                billReq.setCustomerId((String) meta.get("customerId"));
                billReq.setAmount(request.getAmount());
                billReq.setCallbackUrl(config.getRedirectUrl());

                BillPaymentResponse billResponse = flutterwaveService.payBill(billReq);

                if (billResponse == null) {
                    throw new CustomException("Bill payment failed: No response from provider", HttpStatus.BAD_REQUEST);
                }

                // 🔹 Accept both SUCCESS and PENDING
                String fwStatus = billResponse.getStatus().toLowerCase();

                if (!fwStatus.equals("success") && !fwStatus.equals("pending")) {
                    throw new CustomException("Bill payment failed: " + billResponse.getMessage(), HttpStatus.BAD_REQUEST);
                }

                // 🔹 Merge bill response into metadata
                Map<String, Object> updatedMeta = new HashMap<>(meta);
                updatedMeta.put("billResponseRaw", billResponse.getRawResponse());
                updatedMeta.put("billReference", billResponse.getData().getReference());
                updatedMeta.put("billCode", billResponse.getData().getCode());
                updatedMeta.put("billAmount", billResponse.getData().getAmount());
                updatedMeta.put("billStatus", billResponse.getStatus());
                updatedMeta.put("billMessage", billResponse.getMessage());
                updatedMeta.put("txRef", billResponse.getData().getTx_ref());

                String metaJson = mapper.writeValueAsString(updatedMeta);

                tx.setMetadata(metaJson);

                // 🔥 Set transaction status appropriately
                if (fwStatus.equals("success")) {
                    tx.setStatus(TransactionStatus.SUCCESS);

                    // 🔔 SEND PUSH NOTIFICATION
                    List<UserDeviceToken> devices =
                            userDeviceTokenRepository.findLatestByUser(user);

                    String billName =
                            (String) meta.getOrDefault("billerName", request.getDescription());

                    firebaseNotificationService.sendBillPaymentSuccess(
                            devices,
                            billName,
                            request.getAmount().toPlainString()
                    );
                } else {
                    tx.setStatus(TransactionStatus.PENDING); // Flutterwave will callback later
                }

                tx.setProviderReference(billResponse.getData().getTx_ref());
                tx.setUpdatedAt(LocalDateTime.now());
                transactionRepository.saveAndFlush(tx);

                log.info("⚡ WALLET payment processed | user={} | ref={} | fwStatus={}", userEmail, reference, fwStatus);

                return new TransactionResponse(tx.getStatus().name(), billResponse.getData().getTx_ref(), fwStatus);
            }

            

            // 🔹 Other payment methods (CARD, BANKTRANSFER, etc.)
            Map<String, Object> payload = new HashMap<>();
            payload.put("tx_ref", tx.getReference());
            payload.put("amount", tx.getAmount());
            payload.put("currency", "NGN");
            payload.put("redirect_url", config.getRedirectUrl());
            payload.put("customer", Map.of("email", user.getEmail(), "name", user.getFullName()));
            payload.put("payment_options", "card,banktransfer,ussd");
            payload.put("customizations", Map.of("title", String.format("WattPay %s Payment", request.getPaymentType()),
                                                "description", tx.getDescription()));
            payload.put("meta", request.getMetadata());

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(config.getSecretKey());
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(config.getBaseUrl() + "/payments",
                    entity, String.class);

            JsonNode json = mapper.readTree(response.getBody());
            if (!"success".equalsIgnoreCase(json.path("status").asText())) {
                throw new CustomException("Flutterwave API error: " + json, HttpStatus.BAD_REQUEST);
            }

            String link = json.path("data").path("link").asText();
            log.info("✅ Flutterwave {} payment initiated | link={}", request.getPaymentType(), link);
            return new TransactionResponse(link, reference, json.path("status").asText());

        } catch (CustomException e) {
            log.error("Payment failed due to business rule", e.getMessage());
            throw e; // propagate so GlobalExceptionHandler handles it
        } catch (Exception e) {
            log.error("Payment initiation failed", e.getMessage());
            throw new CustomException("Error initiating payment: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }


    public ResponseEntity<String> handleCallback(String status, String transactionId, String txRef) {
        log.info("⚡️ Payment callback received");
        log.info("➡️ Status: {}", status);
        log.info("➡️ Transaction ID: {}", transactionId);
        log.info("➡️ TxRef: {}", txRef);

        try {
            // Fetch transaction by reference
            Optional<Transaction> optionalTx = transactionRepository.findByReference(txRef);
            if (optionalTx.isEmpty()) {
                log.error("❌ Transaction not found for txRef: {}", txRef);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Transaction not found");
            }

            Transaction tx = optionalTx.get();
            log.info("🔎 Found transaction: ID={}, Amount={}, Type={}, Status={}",
                    tx.getId(), tx.getAmount(), tx.getPaymentType(), tx.getStatus());

            // Process success case
            if ("successful".equalsIgnoreCase(status) || "completed".equalsIgnoreCase(status)) {
                tx.setStatus(TransactionStatus.SUCCESS);
                tx.setProviderReference(transactionId);
                tx.setUpdatedAt(LocalDateTime.now());
                transactionRepository.save(tx);
                log.info("✅ Transaction marked as SUCCESS in DB");

                // Handle wallet top-up
                if (tx.getPaymentType().equalsIgnoreCase("TOPUP")) {
                    User user = tx.getUser();
                    if (user != null) {
                        BigDecimal oldBalance = user.getWalletBalance();
                        BigDecimal newBalance = oldBalance.add(tx.getAmount());
                        user.setWalletBalance(newBalance);
                        userRepository.save(user);
                        log.info("💰 Wallet credited for user {} | Old Balance: {} | New Balance: {}",
                                user.getEmail(), oldBalance, newBalance);
                    } else {
                        log.warn("⚠️ No user found for transaction ID {}", tx.getId());
                    }
                }

                return ResponseEntity.ok("Payment Successful");
            } 
            // Process failure case
            else {
                tx.setStatus(TransactionStatus.FAILED);
                tx.setUpdatedAt(LocalDateTime.now());
                transactionRepository.save(tx);
                log.warn("🚫 Payment failed - transaction marked as FAILED for txRef: {}", txRef);
                return ResponseEntity.ok("Payment Failed");
            }

        } catch (Exception e) {
            log.error("🔥 Error while handling callback for txRef {}: {}", txRef, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error processing callback");
        }
    }


    public ResponseEntity<String> handleBillCallback(String status, String transactionId, String txRef) {
        log.info("⚡️ Payment callback received | txRef={}", txRef);

        try {
            Optional<Transaction> optionalTx = transactionRepository.findByReference(txRef);
            if (optionalTx.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Transaction not found");
            }

            Transaction tx = optionalTx.get();

            if ("successful".equalsIgnoreCase(status)) {
                // ✅ Verify payment again with Flutterwave
                BillStatusResponse verificationResponse = flutterwaveService.verifyBillStatus(txRef);
                if ("success".equalsIgnoreCase(verificationResponse.getStatus())) {

                    // tx.setMetadata(mapper.writeValueAsString(meta));
                    tx.setStatus(TransactionStatus.SUCCESS);
                    tx.setUpdatedAt(LocalDateTime.now());
                    transactionRepository.save(tx);
                    return ResponseEntity.ok("Electricity Payment and Token Vended Successfully");
                        
                }else {
                    tx.setStatus(TransactionStatus.FAILED);
                    transactionRepository.save(tx);
                    return ResponseEntity.ok("Payment verified but vending failed");
                }
            }

            tx.setStatus(TransactionStatus.FAILED);
            transactionRepository.save(tx);
            return ResponseEntity.ok("Payment Failed");

        } catch (Exception e) {
            log.error("Error in handleBillCallback for {}: {}", txRef, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Callback error");
        }
    }


    public List<Transaction> getUserTransactions(String email) {
        // 1. Get user
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));

        // 2. Fetch non-cancelled wallet transactions
        List<Transaction> walletTxs = transactionRepository
                .findByUserAndStatusNotOrderByCreatedAtDesc(user, TransactionStatus.CANCELLED);

        // 3. Fetch successful bill payments
        List<BillPayment> billPayments = billPaymentRepository
                .findByUserIdAndStatusOrderByCreatedAtDesc(user.getId(), "SUCCESS");

        // 4. Map BillPayment → Transaction
        List<Transaction> billTxs = billPayments.stream().map(bp -> Transaction.builder()
                .id(bp.getId()) // optional
                .reference(bp.getReference())
                .description(bp.getPackageName())
                .amount(bp.getAmount())
                .serviceFee(bp.getConvenienceFee() != null ? bp.getConvenienceFee() : BigDecimal.ZERO)
                .type(TransactionType.DEBIT)
                .paymentType(bp.getPackageSlug())
                .paymentMethod(bp.getChannel())
                .status(TransactionStatus.SUCCESS)
                .provider(bp.getProvider())
                .providerReference(bp.getProviderReference())
                .timestamp(bp.getCreatedAt())
                .user(user)
                .metadata(bp.getTokenData())
                .createdAt(bp.getCreatedAt())
                .completedAt(bp.getCreatedAt())
                .build()
        ).toList();

        // 5. Combine and sort by createdAt descending
        List<Transaction> allTxs = Stream.concat(walletTxs.stream(), billTxs.stream())
                .sorted(Comparator.comparing(Transaction::getCreatedAt).reversed())
                .toList();

        return allTxs;
    }



    public PaginatedTransactionResponse getUserTransactionsPaginated(
        String email,
        int page,
        int size
    ) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found: " + email));

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Transaction> txPage = transactionRepository
                .findByUserAndStatusNot(
                        user,
                        TransactionStatus.CANCELLED,
                        pageable
                );

        BigDecimal inflow = transactionRepository.getTotalInflow(user);
        BigDecimal outflow = transactionRepository.getTotalOutflow(user);

        TransactionSummaryDTO summary = TransactionSummaryDTO.builder()
                .totalInflow(inflow != null ? inflow : BigDecimal.ZERO)
                .totalOutflow(outflow != null ? outflow : BigDecimal.ZERO)
                .transactionCount(txPage.getTotalElements())
                .build();

        return PaginatedTransactionResponse.builder()
                .content(txPage.getContent())
                .page(txPage.getNumber())
                .size(txPage.getSize())
                .totalPages(txPage.getTotalPages())
                .totalElements(txPage.getTotalElements())
                .last(txPage.isLast())
                .summary(summary)
                .build();
    }

    public List<Transaction> getUserStatementTransactions(
        String email,
        LocalDate startDate,
        LocalDate endDate
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));

        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.atTime(23, 59, 59);

        return transactionRepository
                .findByUserAndStatusNotAndCreatedAtBetweenOrderByCreatedAtDesc(
                        user,
                        TransactionStatus.CANCELLED,
                        start,
                        end
                );
    }

    public List<RecentPayoutRecipientResponse> getRecentPayoutRecipients(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));

        List<Transaction> payouts = transactionRepository.findRecentPayouts(
                user,
                List.of(TransactionStatus.SUCCESS, TransactionStatus.PENDING),
                PageRequest.of(0, 50)
        );

        Map<String, RecentPayoutRecipientResponse> uniqueRecipients = new LinkedHashMap<>();

        for (Transaction payout : payouts) {
            Map<String, Object> metadata = parseMetadata(payout.getMetadata());

            Map<String, Object> bank = metadata.get("bank") instanceof Map<?, ?> rawBank
                    ? new HashMap<>((Map<String, Object>) rawBank)
                    : new HashMap<>();

            String accountNumber = firstText(
                    bank.get("account_number"),
                    metadata.get("destinationAccount"),
                    metadata.get("accountNumber")
            );
            String bankCode = firstText(
                    bank.get("code"),
                    metadata.get("bankCode")
            );

            if (accountNumber == null || bankCode == null) {
                continue;
            }

            String key = bankCode + ":" + accountNumber;
            String accountName = firstText(
                    metadata.get("accountName"),
                    metadata.get("recipientName"),
                    metadata.get("receiverName"),
                    recipientNameFromDescription(payout.getDescription())
            );
            String bankName = firstText(
                    bank.get("name"),
                    metadata.get("bankName"),
                    nestedText(metadata, "fwPayoutResponse", "recipient", "bank", "name")
            );

            uniqueRecipients.putIfAbsent(
                    key,
                    new RecentPayoutRecipientResponse(
                            accountNumber,
                            accountName,
                            bankCode,
                            bankName,
                            payout.getCreatedAt()
                    )
            );

            if (uniqueRecipients.size() >= 10) {
                break;
            }
        }

        return List.copyOf(uniqueRecipients.values());
    }

    private String recipientNameFromDescription(String description) {
        String text = firstText(description);
        if (text == null) {
            return null;
        }

        text = text.replaceFirst("(?i)^transfer\\s+to\\s+", "").trim();

        if (text.contains(" - ")) {
            String name = text.split(" - ", 2)[0].trim();
            return name.matches(".*[A-Za-z].*") ? name : null;
        }

        return text.matches(".*[A-Za-z].*") && !text.matches("^\\d+$") ? text : null;
    }

    @SuppressWarnings("unchecked")
    private String nestedText(Map<String, Object> source, String... path) {
        Object current = source;
        for (String segment : path) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = ((Map<String, Object>) map).get(segment);
        }
        return firstText(current);
    }

    private Map<String, Object> parseMetadata(String metadata) {
        if (metadata == null || metadata.isBlank()) {
            return new HashMap<>();
        }

        try {
            return mapper.readValue(metadata, new TypeReference<>() {});
        } catch (Exception ignored) {
            return new HashMap<>();
        }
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


    public void markAsCancelled(String txRef) {
        Transaction transaction = transactionRepository.findByReference(txRef)
                .orElseThrow(() -> new RuntimeException("Transaction not found with txRef: " + txRef));

        transaction.setStatus(TransactionStatus.CANCELLED);
        transactionRepository.save(transaction);
    }


    // public Map<String, Object> checkPaymentStatus(String txRef) {
    //     Map<String, Object> response = new HashMap<>();
    //     try {

    //         // 🔎 Fetch Transaction
    //         Transaction tx = transactionRepository.findByProviderReference(txRef)
    //                 .orElseThrow(() -> new RuntimeException("Transaction not found: " + txRef));

    //         // 🔎 Call Flutterwave to verify status
    //         CheckPaymentResponse fw = flutterwaveService.checkPaymentStatus(txRef);

    //         String providerStatus = fw.getData().getStatus();  // "successful", "failed", "pending"
    //         String token = fw.getData().getExtra();

    //         // Convert FW data → JSON string
    //         ObjectMapper mapper = new ObjectMapper();
    //         String fwMetadataJson = mapper.writeValueAsString(fw.getData());
    //         response.put("metadata", fwMetadataJson);

    //         // new metadata to add
    //         Map<String, Object> newMeta = Map.of(
    //                 "fw_status", providerStatus,
    //                 "fw_amount", fw.getData().getAmount(),
    //                 "extra", token,
    //                 "fw_raw", fw.getData()   // optional: store full FW data object
    //         );

    //         // -----------------------
    //         // MERGE METADATA
    //         // -----------------------
    //         Map<String, Object> existingMeta = new HashMap<>();

    //         try {
    //             if (tx.getMetadata() != null) {
    //                 existingMeta = mapper.readValue(tx.getMetadata(), new TypeReference<>() {});
    //             }
    //         } catch (Exception e) {
    //             // safely ignore and start fresh
    //             existingMeta = new HashMap<>();
    //         }

    //         // merge (existing values stay unless overridden)
    //         existingMeta.putAll(newMeta);

    //         // write back as JSON
    //         String updatedJson = mapper.writeValueAsString(existingMeta);
    //         tx.setMetadata(updatedJson);


    //         // ⬇️ Always update metadata, even when status is pending
    //         // tx.setMetadata(fwMetadataJson);
    //         tx.setUpdatedAt(LocalDateTime.now());
    //         response.put("txRef", txRef);
    //         response.put("providerStatus", providerStatus);
    //         response.put("token", token);

    //         // ------------------------------
    //         // 🔥 Successful
    //         // ------------------------------
    //         if (providerStatus.equals("successful") || providerStatus.equals("completed")) {

    //             if (!tx.getStatus().equals(TransactionStatus.SUCCESS)) {
    //                 tx.setStatus(TransactionStatus.SUCCESS);
    //                 tx.setProviderReference(txRef);
    //                 tx.setCompletedAt(LocalDateTime.now());

    //                 // 🔸 TOPUP: add wallet credit
    //                 if (tx.getPaymentType().equalsIgnoreCase("TOPUP")) {
    //                     User user = tx.getUser();
    //                     BigDecimal newBalance = user.getWalletBalance().add(tx.getAmount());
    //                     user.setWalletBalance(newBalance);
    //                     userRepository.save(user);
    //                 }

    //                 transactionRepository.save(tx);
    //             }

    //             response.put("status", "SUCCESS");
    //             return response;
    //         }

    //         // ------------------------------
    //         // 🔥 Failed
    //         // ------------------------------
    //         if (providerStatus.equals("failed")) {

    //             tx.setStatus(TransactionStatus.FAILED);
    //             tx.setUpdatedAt(LocalDateTime.now());
    //             transactionRepository.save(tx);

    //             response.put("status", "FAILED");
    //             return response;
    //         }

    //         // ------------------------------
    //         // 🔥 Pending
    //         // ------------------------------
    //         response.put("status", "PENDING");
    //         return response;

    //     } catch (Exception e) {
    //         response.put("status", "ERROR");
    //         response.put("message", e.getMessage());
    //         return response;
    //     }
    // }



    public Map<String, Object> checkPaymentStatus(String txRef) {
        Map<String, Object> response = new HashMap<>();
        System.out.println("---- CHECK PAYMENT STATUS START ----");
        System.out.println("[INPUT] txRef = " + txRef);

        try {
            // ===============================
            // 🔎 Fetch Transaction
            // ===============================
            System.out.println("[DB] Fetching transaction with providerReference: " + txRef);

            Transaction tx = transactionRepository.findByProviderReference(txRef)
                    .orElseThrow(() -> new RuntimeException("Transaction not found: " + txRef));

            // System.out.println("[DB] Transaction found: ID=" + tx.getId() +
            //         " Status=" + tx.getStatus() +
            //         " PaymentType=" + tx.getPaymentType());


            // ===============================
            // 🔎 Call Flutterwave
            // ===============================
            System.out.println("[FW] Calling Flutterwave checkPaymentStatus...");

            CheckPaymentResponse fw = flutterwaveService.checkPaymentStatus(txRef);

            System.out.println("[FW] Response received:");
            System.out.println("     Status=" + fw.getData().getStatus());
            System.out.println("     Extra(Token)=" + fw.getData().getExtra());
            System.out.println("     Amount=" + fw.getData().getAmount());


            String providerStatus = fw.getData().getStatus();
            String token = fw.getData().getExtra();


            // ===============================
            // 🔎 METADATA MERGE
            // ===============================
            System.out.println("[META] Merging metadata...");

            ObjectMapper mapper = new ObjectMapper();
            Map<String, Object> existingMeta = new HashMap<>();

            try {
                if (tx.getMetadata() != null) {
                    existingMeta = mapper.readValue(tx.getMetadata(), new TypeReference<>() {});
                    // System.out.println("[META] Existing metadata loaded: " + existingMeta);
                } else {
                    System.out.println("[META] No existing metadata.");
                }
            } catch (Exception ex) {
                System.out.println("[META] Failed to parse existing metadata. Starting fresh.");
                ex.printStackTrace();
            }

            Map<String, Object> newMeta = Map.of(
                    "fw_status", providerStatus,
                    "fw_amount", fw.getData().getAmount(),
                    "extra", token,
                    "fw_raw", fw.getData()
            );

            System.out.println("[META] New metadata to merge: " + newMeta);

            existingMeta.putAll(newMeta);
            String updatedJson = mapper.writeValueAsString(existingMeta);

            tx.setMetadata(updatedJson);
            tx.setUpdatedAt(LocalDateTime.now());

            // System.out.println("[META] Final merged metadata: " + updatedJson);


            response.put("txRef", txRef);
            response.put("providerStatus", providerStatus);
            response.put("token", token);


            // ===============================
            // SUCCESSFUL PAYMENT
            // ===============================
            if (providerStatus.equals("successful") || providerStatus.equals("completed")) {
                System.out.println("[STATUS] Payment is successful.");

                if (!tx.getStatus().equals(TransactionStatus.SUCCESS)) {
                    System.out.println("[DB] Updating transaction to SUCCESS status...");

                    tx.setStatus(TransactionStatus.SUCCESS);
                    tx.setProviderReference(txRef);
                    tx.setCompletedAt(LocalDateTime.now());


                    // WALLET TOPUP HANDLER
                    if (tx.getPaymentType().equalsIgnoreCase("TOPUP")) {
                        User user = tx.getUser();

                        System.out.println("[WALLET] Current Balance = " + user.getWalletBalance());
                        BigDecimal newBalance = user.getWalletBalance().add(tx.getAmount());
                        System.out.println("[WALLET] New Balance = " + newBalance);

                        user.setWalletBalance(newBalance);
                        userRepository.save(user);

                        System.out.println("[WALLET] Wallet updated successfully.");
                    }

                    transactionRepository.save(tx);
                    System.out.println("[DB] Transaction saved (SUCCESS).");
                }

                response.put("status", "SUCCESS");
                System.out.println("---- CHECK PAYMENT STATUS END: SUCCESS ----");
                return response;
            }


            // ===============================
            // FAILED PAYMENT
            // ===============================
            if (providerStatus.equals("failed")) {

                System.out.println("[STATUS] Payment FAILED. Updating DB...");

                tx.setStatus(TransactionStatus.FAILED);
                tx.setUpdatedAt(LocalDateTime.now());
                transactionRepository.save(tx);

                System.out.println("[DB] Transaction saved (FAILED).");

                response.put("status", "FAILED");
                return response;
            }


            // ===============================
            // PENDING PAYMENT
            // ===============================
            System.out.println("[STATUS] Payment still PENDING.");
            response.put("status", "PENDING");

            return response;


        } catch (Exception e) {
            System.out.println("---- ERROR in checkPaymentStatus ----");
            e.printStackTrace(); // PRINT FULL STACK TRACE

            response.put("status", "ERROR");
            response.put("message", e.getMessage());
            return response;
        }
    }

    
    // @Transactional
    // public String createFwCustomer(User user) {
    //     try {
    //         // Call FlutterwaveService to create customer
    //         String fwCustomerId = flutterwaveService.createCustomer(
    //             user.getFullName(),
    //             user.getEmail(),
    //             user.getPhone()
    //         );

    //         // Save FW Customer ID to DB
    //         user.setFwCustomerId(fwCustomerId);
    //         userRepository.saveAndFlush(user);

    //         log.info("✅ FW Customer Created | user={} | fwCustomerId={}", user.getEmail(), fwCustomerId);
    //         return fwCustomerId;

    //     } catch (Exception e) {
    //         log.error("❌ Failed to create FW customer", e);
    //         throw new RuntimeException("Failed to create FW customer: " + e.getMessage());
    //     }
    // }

    @Transactional
    public String createFwCustomer(User user) {
        try {
            // ✅ Already has FW Customer ID
            if (user.getFwCustomerId() != null && !user.getFwCustomerId().isBlank()) {
                log.info("FW Customer already exists | user={} | fwCustomerId={}", user.getEmail(), user.getFwCustomerId());
                return user.getFwCustomerId();
            }

            // 1️⃣ Try to create FW customer
            String fwCustomerId;
            try {
                fwCustomerId = flutterwaveService.createCustomer(
                    user.getFullName(),
                    user.getEmail(),
                    user.getPhone()
                );

                // Save FW Customer ID
                user.setFwCustomerId(fwCustomerId);
                userRepository.saveAndFlush(user);

                log.info("✅ FW Customer Created | user={} | fwCustomerId={}", user.getEmail(), fwCustomerId);
                return fwCustomerId;

            } catch (WebClientResponseException.Conflict e) {
                // 409 Conflict — customer already exists
                log.warn("⚠️ FW Customer conflict | user={} | message={}", user.getEmail(), e.getMessage());

                // 2️⃣ List FW customers and find by email
                List<Map<String, Object>> customers = flutterwaveService.listCustomers(1, 50); // adjust page/size as needed
                Optional<Map<String, Object>> existingCustomer = customers.stream()
                        .filter(c -> user.getEmail().equalsIgnoreCase((String) c.get("email")))
                        .findFirst();

                if (existingCustomer.isPresent()) {
                    fwCustomerId = (String) existingCustomer.get().get("id");
                    user.setFwCustomerId(fwCustomerId);
                    userRepository.saveAndFlush(user);

                    log.info("✅ FW Customer found from list | user={} | fwCustomerId={}", user.getEmail(), fwCustomerId);
                    return fwCustomerId;
                } else {
                    throw new RuntimeException("FW Customer conflict and could not find existing customer via list endpoint");
                }
            }

        } catch (Exception e) {
            log.error("❌ Failed to create FW customer", e);
            throw new RuntimeException("Failed to create FW customer: " + e.getMessage());
        }
    }



    public List<Map<String, Object>> fetchUssdBanks() {
        return flutterwaveService.fetchUssdBanks();
    }

    public Map<String, Object> createFwUssdPaymentMethod(String accountBank) {
        return flutterwaveService.createUssdPaymentMethod(accountBank);
    }

    public Map<String, Object> createFwCardPaymentMethod(String customerId, Map<String, Object> payload) {
        return flutterwaveService.createCardPaymentMethod(customerId, payload);
    }


    public Map<String, Object> createFwCharge(Map<String, Object> payload) {
        String reference = "WP-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        String traceId = FlutterwaveUtils.randomAlphanumeric(32);
        String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

        payload.put("currency", "NGN");
        payload.put("reference", reference);
        payload.put("redirect_url", config.getRedirectUrl());
        payload.put("X-Trace-Id", traceId);
        payload.put("X-Idempotency-Key", idempotencyKey);

        return flutterwaveService.createCharge(payload);
    }

    public void saveTransactionFromCharge(User user, Map<String, Object> charge) {
        try {
            Transaction tx = new Transaction();
            tx.setUser(user);
            tx.setReference((String) charge.get("reference"));
            tx.setAmount(new BigDecimal(charge.get("amount").toString()));
            tx.setPaymentType("TOPUP"); // or derive from payment_method_details.type
            // tx.setPaymentMethod(charge.get("payment_method_details") != null 
            //                     ? charge.get("payment_method_id").toString() 
            //                     : "N/A");
            if (charge.get("payment_method_details") != null && charge.get("payment_method_details") instanceof Map) {
                Map<String, Object> pmDetails = (Map<String, Object>) charge.get("payment_method_details");
                tx.setPaymentMethod(pmDetails.getOrDefault("type", "N/A").toString());
            } else {
                tx.setPaymentMethod("N/A");
            }

            tx.setStatus(TransactionStatus.PENDING); // initial status
            tx.setProvider("Flutterwave");
            // tx.setPaymentMethod("USSD");
            tx.setDescription("Wallet Top-up");
            tx.setProviderReference(charge.get("id") != null ? charge.get("id").toString() : null);

            // Prepare metadata JSON for any extra info
            Map<String, Object> metadataMap = new HashMap<>();
            metadataMap.put("next_action", charge.get("next_action"));
            metadataMap.put("meta", charge.get("meta"));
            metadataMap.put("X-Trace-Id", charge.get("X-Trace-Id"));
            metadataMap.put("X-Idempotency-Key", charge.get("X-Idempotency-Key"));
            metadataMap.put("raw_response", charge); // optional, store full response

            tx.setMetadata(new ObjectMapper().writeValueAsString(metadataMap));

            tx.setCreatedAt(LocalDateTime.now());
            transactionRepository.save(tx);
        } catch (Exception e) {
            // Log the error
            log.error("Failed to save transaction: {}", e.getMessage());
        }
    }


    public Map<String, Object> verifyFwPayment(String chargeId, User user) {

        // Find existing transaction by providerReference
        Transaction tx = transactionRepository
                .findByProviderReferenceAndUser(chargeId, user)
                .orElse(null);

        // Extract metadata keys (if available)
        String traceId = null;
        String idempotencyKey = null;

        if (tx != null && tx.getMetadata() != null) {
            try {
                JsonNode node = new ObjectMapper().readTree(tx.getMetadata());
                traceId = node.path("X-Trace-Id").asText(null);
                idempotencyKey = node.path("X-Idempotency-Key").asText(null);
            } catch (Exception ignored) {}
        }

        // Call Flutterwave API
        Map<String, Object> flutterwaveResponse =
                flutterwaveService.verifyCharge(chargeId, traceId, idempotencyKey);

        // Update transaction (if exists)
        if (tx != null) {
            updateTransactionStatus(tx, flutterwaveResponse);
        }

        return flutterwaveResponse;
    }

    private void updateTransactionStatus(Transaction tx, Map<String, Object> fw) {
        try {
            Map<String, Object> data = (Map<String, Object>) fw.get("data");
            if (data == null) return;

            String status = (String) data.get("status");
            String normalizedStatus = status == null ? "" : status.toLowerCase();

            boolean isSuccessStatus = normalizedStatus.equals("successful")
                    || normalizedStatus.equals("success")
                    || normalizedStatus.equals("completed")
                    || normalizedStatus.equals("complete")
                    || normalizedStatus.equals("succeeded");

            boolean alreadySuccess = tx.getStatus() == TransactionStatus.SUCCESS;

            log.info("🔎 FW Status: {}, Already Success: {}", status, alreadySuccess);

            // -----------------------------------------
            // 1️⃣ UPDATE TRANSACTION STATUS
            // -----------------------------------------
            if (isSuccessStatus) {
                tx.setStatus(TransactionStatus.SUCCESS);
                tx.setCompletedAt(LocalDateTime.now());
            } else if (normalizedStatus.equals("failed")) {
                tx.setStatus(TransactionStatus.FAILED);
            } else {
                tx.setStatus(TransactionStatus.PENDING);
            }

            // -----------------------------------------
            // 2️⃣ ADD TO USER WALLET BALANCE (TOPUP ONLY)
            // -----------------------------------------
            if (tx.getPaymentType().equalsIgnoreCase("TOPUP")
                    && isSuccessStatus
                    && !alreadySuccess) {

                log.info("💰 Crediting wallet: +{}", tx.getAmount());

                User user = tx.getUser();
                BigDecimal currentBalance = user.getWalletBalance() != null
                        ? user.getWalletBalance()
                        : BigDecimal.ZERO;

                BigDecimal newBalance = currentBalance.add(tx.getAmount());
                user.setWalletBalance(newBalance);

                userRepository.save(user);   // persist wallet update

                log.info("💳 Wallet Updated. Old: {}, New: {}", currentBalance, newBalance);
            }

            // -----------------------------------------
            // 3️⃣ UPDATE METADATA
            // -----------------------------------------
            Map<String, Object> metadataMap = new ObjectMapper().readValue(
                    tx.getMetadata(),
                    Map.class
            );

            metadataMap.put("verification_response", data);

            tx.setMetadata(new ObjectMapper().writeValueAsString(metadataMap));
            tx.setUpdatedAt(LocalDateTime.now());

            transactionRepository.save(tx);

        } catch (Exception e) {
            log.error("❌ Failed updating transaction: {}", e.getMessage());
        }
    }

    public Map<String, Object> updateFwCharge(String chargeId, Map<String, Object> payload, User user) {

        try {

            // Find existing transaction by providerReference
            Transaction tx = transactionRepository
                    .findByProviderReferenceAndUser(chargeId, user)
                    .orElse(null);

            // Extract metadata keys (if available)
            String traceId = null;
            String idempotencyKey = null;

            if (tx != null && tx.getMetadata() != null) {
                try {
                    JsonNode node = new ObjectMapper().readTree(tx.getMetadata());
                    traceId = node.path("X-Trace-Id").asText(null);
                    idempotencyKey = node.path("X-Idempotency-Key").asText(null);
                } catch (Exception ignored) {}
            }

            // Call Flutterwave API
            Map<String, Object> flutterwaveResponse =
                    flutterwaveService.updateCharge(chargeId, traceId, idempotencyKey, payload);

            return flutterwaveResponse;

        } catch (Exception e) {
            throw new RuntimeException("Failed to update charge: " + e.getMessage());
        }
    }


    @Transactional
    public Wallet createVirtualAccountForUser(User user) {
        try {
            // 0️⃣ Ensure user has BVN
            // if (user.getBvn() == null || user.getBvn().isBlank()) {
            //     throw new IllegalArgumentException("User must have a BVN to create a virtual account");
            // }
            if ((user.getBvn() == null || user.getBvn().isBlank()) &&
                (user.getNin() == null || user.getNin().isBlank())) {
                throw new IllegalArgumentException("User must have either BVN or NIN to create a virtual account");
            }

            // 1️⃣ Ensure FW Customer exists
            String fwCustomerId = user.getFwCustomerId();
            if (fwCustomerId == null || fwCustomerId.isBlank()) {
                fwCustomerId = flutterwaveService.createCustomer(
                        user.getFullName(),
                        user.getEmail(),
                        user.getPhone()
                );
                user.setFwCustomerId(fwCustomerId);
                userRepository.saveAndFlush(user);
            }

            // 2️⃣ Create Virtual Account
            String reference = "WP-" + UUID.randomUUID()
                    .toString()
                    .substring(0, 12)
                    .toUpperCase();

            JSONObject vaData = flutterwaveService.createVirtualAccount(
                fwCustomerId,
                reference,
                user.getFullName(),
                "NGN",
                0,
                "static",
                user.getBvn(),
                user.getNin()
            );

            // 3️⃣ Build Wallet
            Wallet wallet = new Wallet();
            wallet.setUserId(user.getId());
            wallet.setFwCustomerId(fwCustomerId);
            wallet.setVirtualAccountId(vaData.getString("id"));
            wallet.setAccountNumber(vaData.getString("account_number"));
            wallet.setAccountBankName(vaData.getString("account_bank_name"));
            wallet.setAccountType(vaData.getString("account_type"));
            wallet.setReference(vaData.getString("reference"));
            wallet.setAmount(vaData.getDouble("amount"));
            wallet.setStatus(vaData.getString("status"));
            wallet.setNote(vaData.getString("note"));
            wallet.setAccountExpiration(
                    OffsetDateTime.parse(
                            vaData.getString("account_expiration_datetime")
                    ).toLocalDateTime()
            );
            wallet.setCreatedAt(
                    OffsetDateTime.parse(
                            vaData.getString("created_datetime")
                    ).toLocalDateTime()
            );

            // ✅ 4️⃣ SAVE WALLET
            wallet = walletRepository.saveAndFlush(wallet);

            // 5️⃣ Mark user as having a virtual account
            user.setHasVirtualAccount(true);
            userRepository.saveAndFlush(user);

            log.info(
                    "✅ Virtual Account Created | user={} | walletId={} | accountNumber={}",
                    user.getEmail(),
                    wallet.getId(),
                    wallet.getAccountNumber()
            );

            return wallet;

        } catch (Exception e) {
            log.error("❌ Failed to create virtual account | user={}", user.getEmail(), e);
            throw new RuntimeException(
                    "Failed to create virtual account: " + e.getMessage(),
                    e
            );
        }
    }



    @Transactional
    public OutflowTransactionResponse initiatePayout(String userEmail, PayoutRequest request) {

        String reference = "WP-PAYOUT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        log.debug("➡️ initiatePayout() called | user={} | request={}", userEmail, request);

        try {
            // ----------------------------------------------------------
            // 1. LOAD USER
            // ----------------------------------------------------------
            var user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

            log.debug("👤 Loaded User | id={} | walletBalance={}",
                    user.getId(), user.getWalletBalance());

            Map<String, Object> metadata = request.getMetadata() != null ? request.getMetadata() : new HashMap<>();

            TransactionType transactionType = TransactionType.DEBIT;

            // ----------------------------------------------------------
            // 2. BUILD PENDING TRANSACTION
            // ----------------------------------------------------------
            Transaction tx = Transaction.builder()
                    .amount(request.getAmount())
                    .serviceFee(request.getServiceFee())
                    .description(request.getDescription())
                    .reference(reference)
                    .paymentType("PAYOUT")
                    .paymentMethod(request.getPayoutMethod().toUpperCase())
                    .type(transactionType)
                    .provider("FLUTTERWAVE PAYOUT")
                    .status(TransactionStatus.PENDING)
                    .metadata(mapper.writeValueAsString(metadata))
                    .user(user)
                    .createdAt(LocalDateTime.now())
                    .build();

            log.debug("📝 Creating PENDING transaction | reference={} | payload={}", reference, tx);

            transactionRepository.saveAndFlush(tx);

            log.debug("💾 Transaction saved (PENDING) | txId={}", tx.getId());


            // ----------------------------------------------------------
            // 3. HANDLE WALLET DEDUCTION (AMOUNT + SERVICE FEE)
            // ----------------------------------------------------------
            if ("WALLET".equalsIgnoreCase(request.getPayoutMethod())) {

                // BigDecimal currentBalance =
                //         user.getWalletBalance() != null ? user.getWalletBalance() : BigDecimal.ZERO;

                BigDecimal payoutAmount =
                        request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO;

                BigDecimal serviceFee =
                        request.getServiceFee() != null ? request.getServiceFee() : BigDecimal.ZERO;

                BigDecimal totalDebit = payoutAmount.add(serviceFee);


                walletService.debitWallet(
                        user.getId(),
                        totalDebit,
                        "Wallet payout to " + request.getAccountNumber()
                );

            }


            // ----------------------------------------------------------
            // 4. BUILD FLUTTERWAVE PAYOUT PAYLOAD
            // ----------------------------------------------------------
            Map<String, Object> payoutPayload = new HashMap<>();
            payoutPayload.put("action", "instant");
            payoutPayload.put("type", "bank");
            payoutPayload.put("narration", "Bank Transfer");
            payoutPayload.put("reference", reference);

            Map<String, Object> paymentInstruction = new HashMap<>();
            paymentInstruction.put("source_currency", request.getSourceCurrency());
            paymentInstruction.put("destination_currency", request.getDestinationCurrency());

            paymentInstruction.put("amount", Map.of(
                    "value", request.getAmount(),
                    "applies_to", "destination_currency"
            ));

            Map<String, Object> recipient = new HashMap<>();
            recipient.put("bank", Map.of(
                    "code", String.valueOf(request.getBankCode()), // MUST be string
                    "account_number", request.getAccountNumber()
            ));

            paymentInstruction.put("recipient", recipient);
            payoutPayload.put("payment_instruction", paymentInstruction);

            log.debug("📦 Built Flutterwave Payout Payload = {}", payoutPayload);



            // ----------------------------------------------------------
            // 5. CALL FLUTTERWAVE
            // ----------------------------------------------------------
            String traceId = FlutterwaveUtils.randomAlphanumeric(32);
            String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

            log.debug("🌐 Calling flutterwaveService.initiatePayout | traceId={} | idempotencyKey={}",
                    traceId, idempotencyKey);

            Map<String, Object> fwResponse =
                    flutterwaveService.initiatePayout(payoutPayload, traceId, idempotencyKey);

            log.info("✅ Payout initiated successfully | fwId={} | ref={}",
                    fwResponse.get("id"), reference);

            log.debug("📥 Flutterwave Raw Response = {}", fwResponse);


            // ----------------------------------------------------------
            // 6. UPDATE TRANSACTION METADATA
            // ----------------------------------------------------------
            metadata.put("fwPayoutResponse", fwResponse);
            metadata.put("fwPayoutId", fwResponse.get("id"));
            metadata.put("destinationAccount", request.getAccountNumber());
            metadata.put("bankCode", request.getBankCode());
            metadata.put("accountNumber", request.getAccountNumber());

            String requestAccountName = firstText(
                    metadata.get("accountName"),
                    metadata.get("recipientName"),
                    metadata.get("receiverName")
            );

            // ----------------------------------------------------------
            // 7. EXTRACT RECIPIENT NAME FROM FW RESPONSE
            // ----------------------------------------------------------
            String receiverName = "";
            try {
                Map<String, Object> recipientDetails = (Map<String, Object>) fwResponse.get("recipient");
                if (recipientDetails != null && recipientDetails.get("name") instanceof Map) {
                    Map<String, Object> nameMap = (Map<String, Object>) recipientDetails.get("name");
                    String first = nameMap.getOrDefault("first", "").toString();
                    String last = nameMap.getOrDefault("last", "").toString();
                    receiverName = (first + " " + last).trim();
                }
            } catch (Exception ex) {
                log.warn("⚠️ Could not extract recipient name from FW response");
            }

            if (!receiverName.isBlank()) {
                metadata.putIfAbsent("accountName", receiverName);
                metadata.put("recipientName", receiverName);
            } else if (requestAccountName != null) {
                metadata.put("recipientName", requestAccountName);
            }

            tx.setMetadata(mapper.writeValueAsString(metadata));
            tx.setProviderReference((String) fwResponse.get("id"));
            tx.setStatus(TransactionStatus.PENDING);
            tx.setUpdatedAt(LocalDateTime.now());
            String displayName = !receiverName.isBlank() ? receiverName : requestAccountName;
            tx.setDescription(displayName != null
                    ? displayName + " - " + request.getAccountNumber()
                    : "Transfer to " + request.getAccountNumber());

            transactionRepository.saveAndFlush(tx);

            log.debug("💾 Transaction updated with FW Response | txId={} | fwId={}",
                    tx.getId(), fwResponse.get("id"));

            // return new TransactionResponse("PAYOUT_PENDING", reference, receiverName);

            return new OutflowTransactionResponse(
                    "PAYOUT_PENDING",
                    reference,
                    displayName != null ? displayName : "",
                    tx   // ← full transaction object
            );

        } catch (CustomException e) {
            log.error("Payout business rule failure: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("❌ Error initiating payout", e);
            throw new CustomException("Error initiating payout: " + e.getMessage(),
                    HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }



    public List<Map<String, Object>> getBanks(String country) {
        try {
            log.info("🔍 Retrieving banks for country={}", country);

            Map<String, Object> response = flutterwaveService.getBanks(country);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> banks = (List<Map<String, Object>>) response.get("banks");

            return banks;

        } catch (Exception e) {
            log.error("❌ Failed to retrieve banks: {}", e.getMessage());
            throw new CustomException("Failed to retrieve banks", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

}
