package com.wattpay.wattpay_backend.controller.Admin;


import com.wattpay.wattpay_backend.dto.responses.AdminTransactionsResponse;
import com.wattpay.wattpay_backend.dto.responses.TransactionWidget;
import com.wattpay.wattpay_backend.service.Admin.AdminTransactionService;

import lombok.RequiredArgsConstructor;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/transactions")
@RequiredArgsConstructor
public class AdminTransactionController {

    private final AdminTransactionService adminTransactionService;

    @GetMapping("/list")
    public ResponseEntity<AdminTransactionsResponse> getAllTransactions() {
        return ResponseEntity.ok(
                adminTransactionService.getAllTransactions()
        );
    }

    @GetMapping("/stats")
        public ResponseEntity<List<TransactionWidget>> getTransactionStats() {
        return ResponseEntity.ok(adminTransactionService.getTransactionStatistics());
    }
}
