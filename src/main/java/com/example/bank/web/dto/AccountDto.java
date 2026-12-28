
package com.example.bank.web.dto;

import com.example.bank.Account;

public record AccountDto(
        String accountNumber,
        String customerId,
        String accountType,
        double balance,
        double overdraftLimit,
        String customerName,
        String customerEmail) {

    public static AccountDto from(Account account) {

        double overdraftLimit = 0.0;

        if (account instanceof com.example.bank.CurrentAccount currentAccount) {
            overdraftLimit = currentAccount.getOverdraftLimit();
        }

        return new AccountDto(
                account.getAccountNumber(),
                account.getCustomer().getId(),
                account.getType().name(),
                account.getBalance(),
                overdraftLimit,
                account.getCustomer().getName(),
                account.getCustomer().getEmail());
    }
}
