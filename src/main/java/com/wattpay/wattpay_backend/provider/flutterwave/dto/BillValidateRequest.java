package com.wattpay.wattpay_backend.provider.flutterwave.dto;

import lombok.Data;

@Data
public class BillValidateRequest {
    private String code;       // Bill item or biller code
    private String customer;   // Customer identifier (e.g. meter number, phone number)
}
