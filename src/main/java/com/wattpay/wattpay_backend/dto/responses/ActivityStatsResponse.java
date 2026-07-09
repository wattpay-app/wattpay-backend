package com.wattpay.wattpay_backend.dto.responses;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ActivityStatsResponse {
    private List<String> labels;
    private List<Long> users;
    private List<Long> transactions;
}
