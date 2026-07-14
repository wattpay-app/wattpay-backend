package com.wattpay.wattpay_backend.controller.Admin;

import com.wattpay.wattpay_backend.dto.responses.AdminReferralMonitorDto;
import com.wattpay.wattpay_backend.dto.requests.AdminKycUpgradeReviewRequest;
import com.wattpay.wattpay_backend.dto.responses.FailedTransactionMonitorDto;
import com.wattpay.wattpay_backend.dto.responses.KycReviewDto;
import com.wattpay.wattpay_backend.dto.responses.KycUpgradeRequestDto;
import com.wattpay.wattpay_backend.dto.responses.ReconciliationDashboardResponse;
import com.wattpay.wattpay_backend.service.Admin.AdminOperationsService;
import com.wattpay.wattpay_backend.service.KycUpgradeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/operations")
@RequiredArgsConstructor
public class AdminOperationsController {

    private final AdminOperationsService service;
    private final KycUpgradeRequestService kycUpgradeRequestService;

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

    @GetMapping("/referrals")
    public ResponseEntity<List<AdminReferralMonitorDto>> referrals() {
        return ResponseEntity.ok(service.referralMonitor());
    }

    @GetMapping("/tier-upgrade-requests")
    public ResponseEntity<List<KycUpgradeRequestDto>> tierUpgradeRequests(
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(kycUpgradeRequestService.list(status));
    }

    @PatchMapping("/tier-upgrade-requests/{requestId}/review")
    public ResponseEntity<KycUpgradeRequestDto> reviewTierUpgradeRequest(
            @PathVariable Long requestId,
            @RequestBody AdminKycUpgradeReviewRequest request,
            Authentication authentication
    ) {
        String actor = authentication != null ? authentication.getName() : "admin";
        return ResponseEntity.ok(kycUpgradeRequestService.review(requestId, request, actor));
    }
}
