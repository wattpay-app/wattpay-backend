package com.wattpay.wattpay_backend.dto.responses;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class QuarterlyFlowStatsResponse {

    private List<String> labels; // months in quarter
    private List<Long> inflow;   // CREDIT
    private List<Long> outflow;  // DEBIT

    List<BigDecimal> inflowAmount;
    List<BigDecimal> outflowAmount;
}