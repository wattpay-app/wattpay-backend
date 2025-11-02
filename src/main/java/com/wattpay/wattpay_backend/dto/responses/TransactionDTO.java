package com.wattpay.wattpay_backend.dto.responses;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TransactionDTO {
    private String reference;
    private String description;
    private BigDecimal amount;
    private String type;
    private LocalDateTime timestamp;
}
