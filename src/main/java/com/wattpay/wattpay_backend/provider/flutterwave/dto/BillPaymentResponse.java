package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import lombok.Data;

@Data
public class BillPaymentResponse {
    private String status;
    private String message;
    private DataObj data;

    @Data
    public static class DataObj {
        private String reference;
        private String tx_ref;
        private String amount;
        private String currency;
        private String customer_id;
        private String status;
    }
}
