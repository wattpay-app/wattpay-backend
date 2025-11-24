package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class CheckPaymentResponse {
    private String status;
    private String message;
    private CheckPaymentData data;

    @Data
    public static class CheckPaymentData {
        private String transaction_date;
        private String country;
        private BigDecimal amount;
        private String product;
        private String tx_ref;
        private String code;
        private String flw_ref;
        private Long batch_id;
        private BigDecimal fee;
        private String product_name;
        private String frequency;
        private String customer_reference;
        private String extra;
        private String currency;
        private BigDecimal commission;
        private String customer_id;
        private String product_details;
        private String status;  // successful, failed, pending
    }
}
