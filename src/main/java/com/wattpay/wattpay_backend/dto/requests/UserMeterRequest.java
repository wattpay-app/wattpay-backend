package com.wattpay.wattpay_backend.dto.requests;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserMeterRequest {
    private String billerCode;
    private String billerName;
    private String itemCode;
    private String itemName;
    private String meterName;
    private String meterNumber;
    private String meterAddress;
    private String meterType;
    private String accountNumber;
    private String customerType;
    private String phoneNumber;
    private String emailAddress;
}
