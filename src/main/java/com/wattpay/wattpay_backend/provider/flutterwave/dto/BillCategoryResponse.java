package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import lombok.Data;
import java.util.List;

@Data
public class BillCategoryResponse {
    private String status;
    private String message;
    private List<Category> data;

    @Data
    public static class Category {
        private String id;
        private String country_code;
        private String code;
        private String name;
        private String description;
    }
}
