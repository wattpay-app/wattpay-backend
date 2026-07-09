package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BillItemResponse {
    private String status;
    private String message;
    private List<Item> data;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Item {
        private Integer id;
        private String biller_code;
        private String name;
        private Double default_commission;
        private String date_added;
        private String country;
        private Boolean is_airtime;
        private String biller_name;
        private String item_code;
        private String short_name;
        private Double fee;
        private Boolean commission_on_fee;
        private String reg_expression;
        private String label_name;
        private Double amount;
        private Boolean is_resolvable;
        private String group_name;
        private String category_name;
    }
}
