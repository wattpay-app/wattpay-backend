package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
public class TransactionSummaryDTO {

    private BigDecimal totalInflow;
    private BigDecimal totalOutflow;
    private long transactionCount;
}