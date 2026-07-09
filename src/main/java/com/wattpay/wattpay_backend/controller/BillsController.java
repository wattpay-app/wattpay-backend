package com.wattpay.wattpay_backend.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wattpay.wattpay_backend.service.BillPaymentService;
import com.wattpay.wattpay_backend.service.CoralPayService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/bills")
@RequiredArgsConstructor
public class BillsController {

    private final CoralPayService coralPayService;
    private final BillPaymentService billPaymentService;

    @GetMapping("/groups")
    public ResponseEntity<?> billerGroups() {
        return ResponseEntity.ok(coralPayService.getBillerGroups());
    }

    @GetMapping("/billers/{groupId}")
    public ResponseEntity<?> billersByGroup(@PathVariable Long groupId) {
        return ResponseEntity.ok(coralPayService.getBillersByGroupId(groupId));
    }

    @GetMapping("/packages/{billerId}")
    public ResponseEntity<?> packages(@PathVariable Long billerId) {
        return ResponseEntity.ok(coralPayService.getBillerPackages(billerId));
    }

    @PostMapping("/customer-lookup")
    public ResponseEntity<?> customerLookup(@RequestBody Map<String, Object> payload) {
        return ResponseEntity.ok(coralPayService.customerLookup(payload));
    }

    @PostMapping("/vend")
    public ResponseEntity<?> vend(
        Authentication authentication,
        @RequestBody Map<String, Object> payload
    ) {

        String userEmail = authentication.getName();

        return ResponseEntity.ok(
                billPaymentService.vendBill(userEmail, payload)
        );
    }

    @GetMapping("/transaction/{id}")
    public ResponseEntity<?> lookup(@PathVariable String id) {
        return ResponseEntity.ok(coralPayService.transactionLookup(id));
    }

    @PostMapping("/admin/migrate-bill-payments")
    public ResponseEntity<Map<String, Object>> migrateBillPayments() {
        int created = billPaymentService.migrateExistingBillPaymentsToTransactions();

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "created", created
        ));
    }
}