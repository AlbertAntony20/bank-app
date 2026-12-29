
package com.example.bank.web.dto;

import com.example.bank.Account;
import com.example.bank.CurrentAccount;
import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.CurrentAccountEntity;

public record AccountDto(
        String accountNumber,
        String customerId,
        String accountType,
        double balance,
        double overdraftLimit,
        String customerName,
        String customerEmail,
        Long version) {

    public static AccountDto from(Account account) {

        double overdraftLimit = 0.0;

        if (account instanceof CurrentAccount currentAccount) {
            overdraftLimit = currentAccount.getOverdraftLimit();
        }

        return new AccountDto(
                account.getAccountNumber(),
                account.getCustomer().getId(),
                account.getType().name(),
                account.getBalance(),
                overdraftLimit,
                account.getCustomer().getName(),
                account.getCustomer().getEmail(),
                null);
    }

    public static AccountDto from(AccountEntity account) {
        return fromEntity(account);
    }

    public static AccountDto fromEntity(AccountEntity account) {

        double overdraftLimit = 0.0;
        String accountType = "SAVINGS";

        if (account instanceof CurrentAccountEntity currentAccount) {
            if (currentAccount.getOverdraftLimit() != null) {
                overdraftLimit =
                        currentAccount.getOverdraftLimit().doubleValue();
            }
            accountType = "CURRENT";
        }

        return new AccountDto(
                account.getAccountNumber(),
                account.getCustomer().getId(),
                accountType,
                account.getBalance().doubleValue(),
                overdraftLimit,
                account.getCustomer().getName(),
                account.getCustomer().getEmail(),
                account.getVersion());
    }
}
