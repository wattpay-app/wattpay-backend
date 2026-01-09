package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.util.List;

@Data
@AllArgsConstructor
public class TransactionTypeSeriesDTO {
    private String name;        // paymentType
    private List<Long> data;    // counts per day
}