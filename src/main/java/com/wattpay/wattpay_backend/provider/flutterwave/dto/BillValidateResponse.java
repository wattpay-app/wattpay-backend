package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BillValidateResponse {
    private String status;      // success, error
    private String message;     // validation message
    private DataObj data;       // nested response

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DataObj {
        private String response_code;
        private String response_message;
        private String customer;
        private String name;
        private String biller_code;
        private String product_code;
        private String amount;
        private String address;
        private String email;
        private double fee;
        private double maximum;
        private double minimum;
    }

}
