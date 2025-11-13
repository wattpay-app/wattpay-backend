package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BillerResponse {
    private String status;
    private String message;
    private List<Biller> data;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Biller {

        private String id;
        private String name;
        private String biller_code;
        private String short_name;

        @JsonProperty("country_code")
        private String country;

        @JsonProperty("description")
        private String description;

        // private String categoryname;
        // private String amount;
        // private String fee;
        // private String type;
        // private String label_name;
    }
}
