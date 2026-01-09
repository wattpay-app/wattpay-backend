package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DashboardStatsResponse {

    // Sessions
    private long totalSessions;
    private long liveSessions;

    // Users
    private long totalUsers;

    // Transactions
    private long totalTransactions;
    private long pendingTransactions;
}
