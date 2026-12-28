
package com.example.bank.web.dto;

public record TransferResult(
        AccountDto from,
        AccountDto to,
        TransactionDto txOut,
        TransactionDto txIn) {
}
