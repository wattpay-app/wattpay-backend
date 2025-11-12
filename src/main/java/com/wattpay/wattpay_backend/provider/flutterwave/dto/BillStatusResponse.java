package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import lombok.Data;

@Data
public class BillStatusResponse {
    private String status;
    private String message;
    private DataObj data;

    @Data
    public static class DataObj {
        private String tx_ref;
        private double amount;
        private double fee;
        private String currency;
        private String flw_ref;
        private String token;
    }
}
