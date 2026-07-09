package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.Data;

@Data
public class BillPaymentResponse {
    private String status;
    private String message;
    private DataObj data;
    // 🔹 New field to capture the raw Flutterwave JSON response
    private String rawResponse;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public class DataObj {
        private String reference;
        private Double amount;
        private String tx_ref;
        private String code;              // ✅ NEW
        private Double fee;               // ✅ NEW
        private String batch_reference;   // ✅ NEW
        private String phone_number;      // ✅ NEW
        private String recharge_token;    // ✅ NEW
        private String network;           // ✅ NEW
        private String currency;
        private String status;
        private String customer_id;
    }
}
