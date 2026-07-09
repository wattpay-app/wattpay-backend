package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class RecentPayoutRecipientResponse {
    private String accountNumber;
    private String accountName;
    private String bankCode;
    private String bankName;
    private LocalDateTime lastSentAt;
}
