package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.model.Transaction;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class OutflowTransactionResponse {
    private String checkoutUrl;
    private String reference;
    private String reciever;
    private Transaction transaction;
}