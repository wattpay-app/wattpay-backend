package com.wattpay.wattpay_backend.dto.responses;

import lombok.Data;

import java.util.List;

@Data
public class NinInitiateResponse {
    private String status;
    private String message;
    private DataBody data;

    @Data
    public static class DataBody {
        private String session_id;
        private String sessionId;
        private List<NinVerificationMethod> methods;
    }

    @Data
    public static class NinVerificationMethod {
        private String method;
        private String hint;
    }
}