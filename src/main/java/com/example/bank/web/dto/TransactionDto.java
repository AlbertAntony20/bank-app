
package com.example.bank.web.dto;

import java.time.LocalDateTime;

import com.example.bank.Transaction;

public record TransactionDto(
        int id,
        String accountNumber,
        String type,
        double amount,
        double balanceAfter,
        String description,
        LocalDateTime createdAt) {

    public static TransactionDto from(Transaction transaction, int id) {

        return new TransactionDto(
                id,
                transaction.getAccountNumber(),
                transaction.getType().name(),
                transaction.getAmount(),
                transaction.getBalanceAfter(),
                transaction.getDescription(),
                transaction.getTimestamp());
    }
}
