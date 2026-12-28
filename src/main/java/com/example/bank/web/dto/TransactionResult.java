
package com.example.bank.web.dto;

public record TransactionResult(
        AccountDto account,
        TransactionDto transaction) {
}
