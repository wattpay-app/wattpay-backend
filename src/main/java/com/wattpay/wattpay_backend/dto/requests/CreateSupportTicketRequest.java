package com.wattpay.wattpay_backend.dto.requests;

import lombok.Data;

@Data
public class CreateSupportTicketRequest {
    private String category;
    private String subject;
    private String description;
}