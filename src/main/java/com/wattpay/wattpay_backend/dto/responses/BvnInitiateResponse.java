package com.wattpay.wattpay_backend.dto.responses;

import java.util.List;
import lombok.Data;

@Data
public class BvnInitiateResponse {
    private String status;
    private String message;
    private Data data;

    @lombok.Data
    public static class Data {
        private String session_id;
        private String bvn;
        private List<Method> methods;
    }

    @lombok.Data
    public static class Method {
        private String method;
        private String hint;
    }
}
