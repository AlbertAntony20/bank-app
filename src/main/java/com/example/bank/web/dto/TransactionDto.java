package com.example.bank.web.dto;

import java.time.LocalDateTime;

import com.example.bank.Transaction;
import com.example.bank.jpa.entity.TransactionEntity;

public record TransactionDto(
        long id,
        String accountNumber,
        String type,
        double amount,
        double balanceAfter,
        String description,
        LocalDateTime createdAt) {

    public static TransactionDto from(Transaction transaction, long id) {
        return new TransactionDto(
                id,
                transaction.getAccountNumber(),
                transaction.getType().name(),
                transaction.getAmount(),
                transaction.getBalanceAfter(),
                transaction.getDescription(),
                transaction.getTimestamp());
    }

    public static TransactionDto fromEntity(TransactionEntity entity) {
        return new TransactionDto(
                entity.getId(),
                entity.getAccount().getAccountNumber(),
                entity.getType().name(),
                entity.getAmount().doubleValue(),
                entity.getBalanceAfter().doubleValue(),
                entity.getDescription(),
                entity.getCreatedAt());
    }
}
