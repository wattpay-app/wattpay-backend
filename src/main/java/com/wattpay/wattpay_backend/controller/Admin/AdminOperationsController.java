package com.wattpay.wattpay_backend.controller.Admin;

import com.wattpay.wattpay_backend.dto.responses.FailedTransactionMonitorDto;
import com.wattpay.wattpay_backend.dto.responses.KycReviewDto;
import com.wattpay.wattpay_backend.dto.responses.ReconciliationDashboardResponse;
import com.wattpay.wattpay_backend.service.Admin.AdminOperationsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/operations")
@RequiredArgsConstructor
public class AdminOperationsController {

    private final AdminOperationsService service;

    @GetMapping("/failed-transactions")
    public ResponseEntity<List<FailedTransactionMonitorDto>> failedTransactions(
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String user
    ) {
        return ResponseEntity.ok(service.failedTransactions(from, to, provider, status, minAmount, maxAmount, user));
    }

    @GetMapping("/reconciliation")
    public ResponseEntity<ReconciliationDashboardResponse> reconciliation() {
        return ResponseEntity.ok(service.reconciliation());
    }

    @GetMapping("/kyc-reviews")
    public ResponseEntity<List<KycReviewDto>> kycReviews() {
        return ResponseEntity.ok(service.kycReviews());
    }
}
