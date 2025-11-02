package com.wattpay.wattpay_backend.provider.providus.dto;

import lombok.Data;
import java.util.List;

import com.wattpay.wattpay_backend.provider.providus.dto.common.FieldInput;

@Data
public class ValidateRequest {
    private String billId;
    private String customerAccountNo;
    private String channel_ref;
    private List<FieldInput> inputs;
}
