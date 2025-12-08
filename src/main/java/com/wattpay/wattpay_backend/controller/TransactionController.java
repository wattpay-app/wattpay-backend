package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.TransactionRequest;
import com.wattpay.wattpay_backend.dto.responses.TransactionResponse;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.service.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;
    private final UserRepository userRepository;

    @PostMapping("/initiate")
    public ResponseEntity<TransactionResponse> initiatePayment(
            Authentication authentication,
            @RequestBody TransactionRequest request) {
                String userEmail = authentication.getName();
        return ResponseEntity.ok(transactionService.initiatePayment(userEmail, request));
    }

    // @PostMapping("/flutterwave/webhook")
    // public ResponseEntity<String> flutterwaveWebhook(@RequestBody Map<String, Object> payload) {
    //     transactionService.handleWebhook(payload);
    //     return ResponseEntity.ok("Webhook processed successfully");
    // }

    @GetMapping("/callback")
    public ResponseEntity<String> handleCallback(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String transaction_id,
            @RequestParam(required = false) String tx_ref) {

        return transactionService.handleCallback(status, transaction_id, tx_ref);
    }

    @GetMapping("/bill-callback")
    public ResponseEntity<String> handleBillCallback(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String transaction_id,
            @RequestParam(required = false) String tx_ref) {

        return transactionService.handleBillCallback(status, transaction_id, tx_ref);
    }


    @GetMapping("/user")
    public ResponseEntity<List<Transaction>> getUserTransactions(Authentication authentication) {
        String email = authentication.getName();
        return ResponseEntity.ok(transactionService.getUserTransactions(email));
    }

    @PostMapping("/cancel")
    public ResponseEntity<?> cancelTransaction(@RequestBody Map<String, String> payload) {
        String txRef = payload.get("tx_ref");
        transactionService.markAsCancelled(txRef);
        return ResponseEntity.ok(Map.of("status", "cancelled"));
    }

    @GetMapping("/check-status/{txRef}")
    public ResponseEntity<?> checkPaymentStatus(@PathVariable String txRef) {
        return ResponseEntity.ok(transactionService.checkPaymentStatus(txRef));
    }

    @PostMapping("/fw-create-customer")
    public ResponseEntity<Map<String, String>> createFwCustomer(Authentication authentication) {
        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

        String fwCustomerId = transactionService.createFwCustomer(user);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "fwCustomerId", fwCustomerId
        ));
    }


    @GetMapping("/fw-ussd-banks")
    public ResponseEntity<?> getFwUssdBanks() {
        List<Map<String, Object>> banks = transactionService.fetchUssdBanks();
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "data", banks
        ));
    }

    @PostMapping("/fw-create-ussd-payment-method")
    public ResponseEntity<?> createFwUssdPaymentMethod(
            @RequestBody Map<String, String> payload) {

        String accountBank = payload.get("account_bank");
        if (accountBank == null || accountBank.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "status", "error",
                "message", "account_bank is required"
            ));
        }

        Map<String, Object> paymentMethod = transactionService.createFwUssdPaymentMethod(accountBank);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "message", "Payment method created",
            "data", paymentMethod
        ));
    }

    @PostMapping("/fw-create-card-payment-method")
    public ResponseEntity<?> createFwCardPaymentMethod(
            @RequestBody Map<String, Object> payload,
            Authentication authentication
    ) {
        String userEmail = authentication.getName();
        log.debug("📥 createFwCardPaymentMethod called by user: {}", userEmail);
        log.debug("📥 Payload received: {}", payload);

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

        if (!payload.containsKey("card_number") ||
            !payload.containsKey("cvv") ||
            !payload.containsKey("expiry_month") ||
            !payload.containsKey("expiry_year")) {

            log.warn("⚠️ Missing card details in request");
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Missing card details"
            ));
        }

        if (user.getFwCustomerId() == null) {
            log.warn("⚠️ User does not have Flutterwave Customer ID: {}", userEmail);
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "User does not have a Flutterwave Customer ID"
            ));
        }

        Map<String, Object> cardPaymentMethod =
                transactionService.createFwCardPaymentMethod(user.getFwCustomerId(), payload);

        log.debug("✅ Card Payment Method created: {}", cardPaymentMethod);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Card payment method created",
                "data", cardPaymentMethod
        ));
    }


    @PostMapping("/fw-create-charge")
    public ResponseEntity<?> createFwCharge(Authentication authentication, @RequestBody Map<String, Object> payload) {
        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

        // Required fields validation
        String paymentMethodId = (String) payload.get("payment_method_id");
        Number amount = (Number) payload.get("amount");

        if (user.getFwCustomerId() == null || paymentMethodId == null || amount == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "error",
                    "message", "Missing required fields"
            ));
        }

        payload.put("customer_id", user.getFwCustomerId());

        // Create charge via service
        Map<String, Object> charge = transactionService.createFwCharge(payload);

        // Save to DB
        transactionService.saveTransactionFromCharge(user, charge);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Charge created",
                "data", charge
        ));
    }

    @GetMapping("/fw-verify/{chargeId}")
    public ResponseEntity<?> verifyPayment(
            Authentication authentication,
            @PathVariable String chargeId
    ) {

        String userEmail = authentication.getName();

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

        Map<String, Object> verification = transactionService.verifyFwPayment(chargeId, user);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Payment verification completed",
                "data", verification
        ));
    }

    @PutMapping("/fw-update-charge/{chargeId}")
    public ResponseEntity<?> updateCharge(
            Authentication authentication,
            @PathVariable String chargeId,
            @RequestBody Map<String, Object> payload
    ) {

        String userEmail = authentication.getName();

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

        Map<String, Object> updateResponse = transactionService.updateFwCharge(chargeId, payload, user);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Charge updated successfully",
                "data", updateResponse
        ));
    }


    @PostMapping("/fw-virtual-account")
    public ResponseEntity<Map<String, Object>> createUserFwVirtualAccount(Authentication authentication) {

        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userEmail));

        Wallet customerWallet = transactionService.createVirtualAccountForUser(user);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "data", Map.of(
                        "account_number", customerWallet.getAccountNumber(),
                        "account_bank_name", customerWallet.getAccountBankName()
                )
        ));
    }



}
