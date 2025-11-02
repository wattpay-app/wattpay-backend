package com.wattpay.wattpay_backend.provider.providus.dto;

import lombok.Data;
import java.util.List;

import com.wattpay.wattpay_backend.provider.providus.dto.common.FieldInput;

@Data
public class PaymentRequest {
    private List<FieldInput> inputs;
    private String billId;
    private String customerAccountNo;
    private String channel_ref;
}
