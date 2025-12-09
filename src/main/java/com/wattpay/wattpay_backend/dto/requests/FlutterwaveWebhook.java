package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class FlutterwaveWebhook {

    private String id;
    private long timestamp;
    private String type;
    private WebhookData data;

    @Data
    public static class WebhookData {
        private String id;
        private String status;
        private String reference;
        private Double amount;
        private String currency;
        private Customer customer;
    }

    @Data
    public static class Customer {
        private String id;
        private String email;
        private String phone;
    }
}
