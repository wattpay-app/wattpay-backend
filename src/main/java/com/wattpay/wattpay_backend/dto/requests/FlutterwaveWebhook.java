package com.wattpay.wattpay_backend.dto.requests;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FlutterwaveWebhook {

    @JsonProperty("webhook_id")
    private String webhookId;

    private String id;
    private long timestamp;
    private String type;

    // Only present for some events, safe to keep
    @JsonProperty("reference")
    private String reference;

    @JsonProperty("status")
    private String status;

    private WebhookData data;

    // ============================================================
    //                  DATA OBJECT (Merged)
    // ============================================================
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WebhookData {

        private String id;
        private Double amount;
        private String currency;
        private String status;
        private String type;
        private String reference;

        private Customer customer;

        // ----------- Added for Payouts ----------
        @JsonProperty("bank")
        private Bank bank;

        @JsonProperty("fee")
        private Fee fee;

        @JsonProperty("debit_information")
        private DebitInformation debitInformation;

        @JsonProperty("payment_information")
        private PaymentInformation paymentInformation;

        @JsonProperty("meta")
        private Object meta;  // flexible, may be object or empty
    }

    // ============================================================
    //                       CUSTOMER
    // ============================================================
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Customer {
        private String id;
        private String email;

        @JsonProperty("phone")
        private Phone phone;

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Phone {
            @JsonProperty("country_code")
            private String countryCode;

            @JsonProperty("number")
            private String number;
        }
    }

    // ============================================================
    //                       PAYOUT FIELDS
    // ============================================================

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Bank {
        @JsonProperty("account_number")
        private String accountNumber;

        private String code;
        private String branch;
        private String name;

        @JsonProperty("routing_number")
        private String routingNumber;

        @JsonProperty("swift_code")
        private String swiftCode;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Fee {
        private String currency;
        private Double value;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DebitInformation {
        private String currency;

        @JsonProperty("actual_debit_amount")
        private Double actualDebitAmount;

        @JsonProperty("rate_used")
        private Double rateUsed;

        private Double vat;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PaymentInformation {
        private String proof; // payout proof
    }
}
