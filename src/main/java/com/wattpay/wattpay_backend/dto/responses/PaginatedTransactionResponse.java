package com.wattpay.wattpay_backend.dto.responses;

import com.wattpay.wattpay_backend.model.Transaction;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class PaginatedTransactionResponse {

    private List<Transaction> content;

    private int page;
    private int size;
    private int totalPages;

    private long totalElements;

    private boolean last;

    private TransactionSummaryDTO summary;
}