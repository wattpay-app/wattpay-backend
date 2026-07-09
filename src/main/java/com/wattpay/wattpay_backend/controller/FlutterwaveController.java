package com.wattpay.wattpay_backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.requests.FlutterwaveWebhook;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveService;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.*;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.CheckPaymentResponse.CheckPaymentData;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.service.TransactionService;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@RestController
@RequestMapping("/api/flutterwave")
public class FlutterwaveController {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final FlutterwaveService service;
    private static final Logger log = LoggerFactory.getLogger(FlutterwaveController.class);

    private final ObjectMapper objectMapper;

    @Value("${flutterwave.webhook-secret}")
    private String secretHash;

    @Value("${flutterwave.redirect-url}")
    private String callbackUrl;  // Injected from application.yml

    @Value("${flutterwave.bill-redirect-url}")
    private String billcallbackUrl;  // Injected from application.yml

    public FlutterwaveController(TransactionRepository transactionRepository, UserRepository userRepository, FlutterwaveService service) {
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.service = service;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Get all bill categories from Flutterwave
     */
    @GetMapping("/categories")
    public BillCategoryResponse getCategories() throws IOException {
        return service.getCategories();
    }

    /**
     * Get all billers for a category and country
     */
    @GetMapping("/billers")
    public BillerResponse getBillers(
            @RequestParam String category,
            @RequestParam(defaultValue = "NG") String country
    ) throws IOException {
        return service.getBillers(category, country);
    }

    @GetMapping("/billers/{billerCode}/items")
    public BillItemResponse getBillItems(@PathVariable String billerCode) throws IOException {
        return service.getBillItems(billerCode);
    }

    /**
     * Validate a customer before payment (e.g., meter number, phone number)
     */
    @PostMapping("/validate")
    public BillValidateResponse validateCustomer(@RequestBody BillValidateRequest req) throws IOException {
        return service.validateCustomer(req);
    }


    /**
     * Make a bill payment
     */
    // @PostMapping("/payment")
    // public Object makePayment(@RequestBody BillPaymentRequest req) throws IOException {
    //     // 🔹 Generate unique transaction reference
    //     String reference = "TX-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

    //     // 🔹 Construct callback URL using backend instance
    //     String callbackUrl = String.format("%s:%s/api/v1/flutterwave/callback", serverHost, serverPort);

    //     // 🔹 Persist transaction in DB
    //     Transaction tx = Transaction.builder()
    //             .reference(reference)
    //             .description("Bill Payment - " + req.getBillerCode() + " - " + req.getItemCode())
    //             .amount(BigDecimal.valueOf(req.getAmount()))
    //             .type(TransactionType.DEBIT)
    //             .paymentType(req.getService())
    //             .status(TransactionStatus.PENDING)
    //             .provider("FLUTTERWAVE")
    //             .timestamp(LocalDateTime.now())
    //             .createdAt(LocalDateTime.now())
    //             .build();

    //     transactionRepository.save(tx);

    //     // 🔹 Pass the generated reference + callback to Flutterwave
    //     req.setReference(reference);
    //     req.setCallbackUrl(callbackUrl);

    //     // 🔹 Make API call
    //     return service.payBill(req);
    // }

    @PostMapping("/payment")
    public Object makePayment(@RequestBody BillPaymentRequest req, Authentication authentication) throws IOException {

        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
        // 🔹 Generate unique transaction reference
        String reference = "WP-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        // 🔹 Persist transaction in DB
        Transaction tx = Transaction.builder()
                .reference(reference)
                .user(user)
                .description("Bill Payment - " + req.getBillerCode() + " - " + req.getItemCode())
                .amount(req.getAmount())
                .type(TransactionType.DEBIT)
                .paymentType(req.getService())
                .paymentMethod(req.getPaymentMethod())
                .status(TransactionStatus.PENDING)
                .provider("FLUTTERWAVE")
                .timestamp(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();

        transactionRepository.save(tx);

        // 🔹 Set reference & callback URL from config
        req.setReference(reference);
        req.setCallbackUrl(billcallbackUrl);

        // 🔹 Make API call
        return service.payBill(req);
    }
    

    @PostMapping("/callback")
    public String handleCallback(@RequestBody String payload) {
        try {
            JSONObject json = new JSONObject(payload);
            log.info("=== Flutterwave Callback Received ===");
            log.info(json.toString(2));

            // 🔹 Extract reference
            String reference = json.optJSONObject("data") != null
                    ? json.getJSONObject("data").optString("tx_ref", null)
                    : json.optString("tx_ref", null);

            if (reference == null || reference.isEmpty()) {
                log.warn("Callback does not contain tx_ref");
                return "Missing tx_ref";
            }

            // 🔹 Verify payment from Flutterwave
            BillStatusResponse verify = service.verifyBillStatus(reference);
            if (!"success".equalsIgnoreCase(verify.getStatus())) {
                log.warn("Verification failed for ref: {}", reference);
                return "Verification failed";
            }

            // 🔹 Update transaction in DB
            transactionRepository.findByReference(reference).ifPresentOrElse(tx -> {
                tx.setStatus(TransactionStatus.SUCCESS);
                tx.setUpdatedAt(LocalDateTime.now());
                tx.setProviderReference(verify.getData().getTx_ref());
                tx.setAmount(BigDecimal.valueOf(verify.getData().getAmount()));
                transactionRepository.save(tx);
                log.info("✅ Transaction [{}] marked as SUCCESS", reference);
            }, () -> {
                log.warn("Transaction with ref {} not found in DB", reference);
            });

            return "OK";
        } catch (Exception e) {
            log.error("Error processing Flutterwave callback: ", e);
            return "ERROR";
        }
    }

    

    /**
     * Check the status of a bill payment
     */
    @GetMapping("/status/{reference}")
    public CheckPaymentResponse checkPaymentStatus(@PathVariable String reference) throws IOException {
        return service.checkPaymentStatus(reference);
    }


    // -------- Webhook Receiver --------
    @PostMapping("/webhook")
    public ResponseEntity<?> receiveWebhook(
            @RequestHeader(value = "flutterwave-signature", required = false) String signature,
            @RequestBody byte[] rawBodyBytes
    ) {
        log.info("🌍 Received Flutterwave webhook");

        try {
            String rawBody = new String(rawBodyBytes);

            // --- Log raw data ---
            log.debug("🔹 Raw Webhook Signature: {}", signature);
            log.debug("🔹 Raw Webhook Body: {}", rawBody);

            // --- Validate signature ---
            if (signature == null) {
                log.warn("⚠️ Missing flutterwave-signature header");
                return ResponseEntity.status(401).body("Invalid signature");
            }

            boolean isValid = verifySignature(rawBody, signature);
            log.debug("🔍 Signature valid: {}", isValid);

            if (!isValid) {
                log.warn("❌ Invalid webhook signature!");
                return ResponseEntity.status(401).body("Invalid signature");
            }

            // --- Convert to DTO ---
            FlutterwaveWebhook webhook = objectMapper.readValue(rawBody, FlutterwaveWebhook.class);

            // Log parsed webhook summary
            log.info("📦 Parsed Webhook Event: type={}, txRef={}, amount={}",
                    webhook.getType(),
                    webhook.getData() != null ? webhook.getData().getAmount() : null,
                    webhook.getData() != null ? webhook.getData().getReference() : null
            );

            // --- Process event ---
            service.handleWebhookEvent(webhook);
            log.info("✅ Webhook processed successfully");

            return ResponseEntity.ok().build(); // Must return 200
        }
        catch (Exception e) {
            log.error("🔥 Error processing webhook: {}", e.getMessage(), e);

            // Flutterwave REQUIRES a 200 response even when errors occur
            return ResponseEntity.ok().build();
        }
    }

    // ---------- Signature Verification ----------
    private boolean verifySignature(String rawBody, String signature) {
        try {
            Mac hmacSha256 = Mac.getInstance("HmacSHA256");
            SecretKeySpec secret = new SecretKeySpec(secretHash.getBytes(), "HmacSHA256");
            hmacSha256.init(secret);

            byte[] hash = hmacSha256.doFinal(rawBody.getBytes());
            String encoded = Base64.getEncoder().encodeToString(hash);

            return encoded.equals(signature);
        } catch (Exception e) {
            return false;
        }
    }
}
