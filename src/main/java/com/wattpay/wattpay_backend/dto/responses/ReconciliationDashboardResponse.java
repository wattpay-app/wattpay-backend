package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
public class ReconciliationDashboardResponse {
    private BigDecimal internalInflowTotal;
    private BigDecimal internalOutflowTotal;
    private long pendingTransactions;
    private long failedTransactions;
    private long pendingBillPayments;
    private long failedBillPayments;
    private long pendingSweeps;
    private long failedSweeps;
    private List<ProviderTotal> providerTotals;

    @Data
    @AllArgsConstructor
    public static class ProviderTotal {
        private String provider;
        private BigDecimal totalAmount;
        private long transactionCount;
    }
}
