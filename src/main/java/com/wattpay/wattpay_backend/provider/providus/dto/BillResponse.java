package com.wattpay.wattpay_backend.provider.providus.dto;

import lombok.Data;

@Data
public class BillResponse {
    private Long bill_id;
    private String category_id;
    private String description;
    private String list_order;
    private String name;
    private String source_id;
}
