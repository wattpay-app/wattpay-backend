package com.wattpay.wattpay_backend.dto.responses;
import lombok.Data;

@Data
public class BvnDetailsResponse {
    private String status;
    private String message;
    private Data data;

    @lombok.Data
    public static class Data {
        private String first_name;
        private String last_name;
        private String middle_name;
        private String phone_number;
        private String email;
        private String gender;
        private String state_of_origin;
        private String bvn;
        private String dob;
        private String photoId;
    }
}
