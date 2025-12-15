package com.wattpay.wattpay_backend.dto.responses;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MonoBanksResponse {

    private String status;
    private String message;
    private BanksData data;

    @Data
    public static class BanksData {
        private List<Bank> banks;
    }

    @Data
    public static class Bank {
        private String name;
        @JsonProperty("nip_code")
        private String nipCode;
    }
}
