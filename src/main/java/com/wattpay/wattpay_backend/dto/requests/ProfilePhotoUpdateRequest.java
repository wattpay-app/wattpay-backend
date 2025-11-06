package com.wattpay.wattpay_backend.dto.requests;
import lombok.Data;

@Data
public class ProfilePhotoUpdateRequest {
    private String profileImageUrl; // URL after upload (e.g. from Firebase or S3)
}
