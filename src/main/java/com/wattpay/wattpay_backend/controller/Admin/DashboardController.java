package com.wattpay.wattpay_backend.controller.Admin;

import com.wattpay.wattpay_backend.dto.responses.ActivityStatsResponse;
import com.wattpay.wattpay_backend.dto.responses.DashboardStatsResponse;
import com.wattpay.wattpay_backend.dto.responses.QuarterlyFlowStatsResponse;
import com.wattpay.wattpay_backend.dto.responses.TransactionTypeStatsResponse;
import com.wattpay.wattpay_backend.service.Admin.DashboardStatsService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardStatsService dashboardStatsService;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsResponse> getDashboardStats() {
        return ResponseEntity.ok(dashboardStatsService.getStats());
    }

    @GetMapping("/activity")
    public ResponseEntity<ActivityStatsResponse> activity(
            @RequestParam(defaultValue = "day") String range
    ) {
        return ResponseEntity.ok(dashboardStatsService.getActivityStats(range));
    }

    @GetMapping("/transaction-types")
    public TransactionTypeStatsResponse transactionTypes() {
        return dashboardStatsService.transactionTypesLast2Weeks();
    }

    @GetMapping("/quarterly-flow")
    public QuarterlyFlowStatsResponse quarterlyFlow() {
        return dashboardStatsService.quarterlyInflowOutflow();
    }

}
