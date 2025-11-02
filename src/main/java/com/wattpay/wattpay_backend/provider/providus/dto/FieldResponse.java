package com.wattpay.wattpay_backend.provider.providus.dto;

import lombok.Data;
import java.util.List;

@Data
public class FieldResponse {
    private Long bill_id;
    private int fee;
    private Long field_id;
    private List<Field> fields;
    private String type;
    private String validate;

    @Data
    public static class Field {
        private String call_tag;
        private String field_type;
        private String key;
        private String name;
        private FieldList list;
    }

    @Data
    public static class FieldList {
        private String list_type;
        private List<FieldItem> items;
    }

    @Data
    public static class FieldItem {
        private String id;
        private String name;
    }
}
