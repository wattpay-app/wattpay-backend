package com.wattpay.wattpay_backend.dto.responses;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MonoAccountLookupResponse {

    private String status;
    private String message;
    private AccountData data;

    @Data
    public static class AccountData {
        private String name;
        @JsonProperty("account_number")
        private String accountNumber;
        private Bank bank;
    }

    @Data
    public static class Bank {
        private String name;
        private String code;
    }
}
