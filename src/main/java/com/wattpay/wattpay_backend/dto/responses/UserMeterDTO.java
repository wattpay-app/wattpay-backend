package com.wattpay.wattpay_backend.dto.responses;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserMeterDTO {
    private Long id;
    private String billerCode;
    private String billerName;
    private String itemCode;
    private String itemName;
    private String meterName;
    private String meterNumber;
    private String meterAddress;
    private String meterType;
}

