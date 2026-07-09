package com.wattpay.wattpay_backend.service.Admin;


import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.responses.AdminTransactionDto;
import com.wattpay.wattpay_backend.dto.responses.AdminTransactionsResponse;
import com.wattpay.wattpay_backend.dto.responses.TransactionWidget;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminTransactionService {

    private final TransactionRepository transactionRepo;

    public AdminTransactionsResponse getAllTransactions() {

        List<AdminTransactionDto> transactions = transactionRepo.findAll()
                .stream()
                .map(this::mapToDto)
                .toList();

        return new AdminTransactionsResponse(transactions);
    }

    private AdminTransactionDto mapToDto(Transaction tx) {
        return new AdminTransactionDto(
                tx.getId(),
                tx.getReference(),
                tx.getDescription(),
                tx.getAmount(),
                tx.getType(),
                tx.getPaymentType(),
                tx.getPaymentMethod(),
                tx.getStatus(),
                tx.getProvider(),
                tx.getProviderReference(),
                tx.getTimestamp(),
                tx.getCreatedAt(),
                tx.getCompletedAt(),
                tx.getUser() != null ? tx.getUser().getId() : null,
                tx.getUser() != null ? tx.getUser().getEmail() : null
        );
    }

    public List<TransactionWidget> getTransactionStatistics() {
        List<Transaction> transactions = transactionRepo.findAll();

        // Total inflow (CREDIT)
        BigDecimal inflowAmount = transactions.stream()
                .filter(t -> t.getType() == TransactionType.CREDIT)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Total outflow (DEBIT)
        BigDecimal outflowAmount = transactions.stream()
                .filter(t -> t.getType() == TransactionType.DEBIT)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long inflowCount = transactions.stream()
                .filter(t -> t.getType() == TransactionType.CREDIT)
                .count();

        long outflowCount = transactions.stream()
                .filter(t -> t.getType() == TransactionType.DEBIT)
                .count();

        // Calculate percentages
        BigDecimal total = inflowAmount.add(outflowAmount);
        double inflowPercentage = total.compareTo(BigDecimal.ZERO) > 0
                ? inflowAmount.divide(total, 4, RoundingMode.HALF_UP).doubleValue() * 100
                : 0;
        double outflowPercentage = total.compareTo(BigDecimal.ZERO) > 0
                ? outflowAmount.divide(total, 4, RoundingMode.HALF_UP).doubleValue() * 100
                : 0;

        // Return as list
        return List.of(
                new TransactionWidget("Inflow", inflowAmount, inflowPercentage, false, inflowCount),
                new TransactionWidget("Outflow", outflowAmount, outflowPercentage, true, outflowCount)
        );
    }


}
