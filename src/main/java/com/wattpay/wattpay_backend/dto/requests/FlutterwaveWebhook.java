package com.wattpay.wattpay_backend.dto.requests;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true) // prevents failing on extra fields
public class FlutterwaveWebhook {

    @JsonProperty("webhook_id")
    private String webhookId;

    private String id;
    private long timestamp;
    private String type;

    @JsonProperty("reference")
    private String reference;

    @JsonProperty("status")
    private String status;

    private WebhookData data;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WebhookData {
        private String id;
        private Double amount;
        private String currency;
        private String status;
        private String reference;
        private Customer customer;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Customer {
        private String id;

        private String email;

        @JsonProperty("phone")
        private Phone phone;

        @JsonIgnoreProperties(ignoreUnknown = true)
        @Data
        public static class Phone {
            @JsonProperty("country_code")
            private String countryCode;

            @JsonProperty("number")
            private String number;
        }
    }
}
