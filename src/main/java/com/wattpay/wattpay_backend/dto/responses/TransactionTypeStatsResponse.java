package com.wattpay.wattpay_backend.dto.responses;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class TransactionTypeStatsResponse {
    private List<String> labels;
    private List<Series> series;

    @Getter
    @AllArgsConstructor
    public static class Series {
        private String name;
        private List<Long> data;
    }
}
