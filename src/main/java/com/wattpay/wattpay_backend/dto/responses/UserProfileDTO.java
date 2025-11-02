package com.wattpay.wattpay_backend.dto.responses;

import lombok.*;
import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserProfileDTO {
    private String fullName;
    private String email;
    private String phone;
    private String profileImageUrl;
    private BigDecimal walletBalance;
    private List<TransactionDTO> transactions;
}
