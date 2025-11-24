package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.TransactionRequest;
import com.wattpay.wattpay_backend.dto.responses.TransactionResponse;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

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

}
