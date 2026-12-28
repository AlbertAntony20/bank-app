package com.example.bank.jpa.mapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.example.bank.Account;
import com.example.bank.AccountType;
import com.example.bank.CurrentAccount;
import com.example.bank.Customer;
import com.example.bank.SavingsAccount;
import com.example.bank.Transaction;
import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.CurrentAccountEntity;
import com.example.bank.jpa.entity.SavingsAccountEntity;
import com.example.bank.jpa.entity.TransactionEntity;
import com.example.bank.jpa.entity.UserEntity;

@Component
public class BankMapper {

    public Customer toDomainCustomer(UserEntity entity) {
        if (entity == null) {
            return null;
        }

        return new Customer(
                entity.getId(),
                entity.getName(),
                entity.getEmail());
    }

    public Account toDomain(
            AccountEntity entity,
            boolean includeTransactions) {

        if (entity == null) {
            return null;
        }

        Customer customer = toDomainCustomer(entity.getCustomer());

        List<Transaction> transactions = new ArrayList<>();

        if (includeTransactions && entity.getTransactions() != null) {
            for (TransactionEntity transaction : entity.getTransactions()) {
                transactions.add(toDomainTransaction(transaction));
            }
        }

        double overdraftLimit = 0.0;

        if (entity instanceof CurrentAccountEntity currentEntity
                && currentEntity.getOverdraftLimit() != null) {

            overdraftLimit =
                    currentEntity.getOverdraftLimit().doubleValue();
        }

        AccountType accountType =
                entity instanceof CurrentAccountEntity
                        ? AccountType.CURRENT
                        : AccountType.SAVINGS;

        return Account.rehydrate(
                accountType,
                entity.getAccountNumber(),
                customer,
                entity.getBalance().doubleValue(),
                overdraftLimit,
                transactions);
    }

    public Transaction toDomainTransaction(TransactionEntity entity) {
        return new Transaction(
                entity.getAccount().getAccountNumber(),
                entity.getType(),
                entity.getAmount().doubleValue(),
                entity.getBalanceAfter().doubleValue(),
                entity.getDescription(),
                entity.getCreatedAt());
    }

    public AccountEntity toEntity(
            Account account,
            UserEntity customerEntity) {

        AccountEntity entity;

        if (account instanceof CurrentAccount currentAccount) {
            CurrentAccountEntity currentEntity =
                    new CurrentAccountEntity();

            currentEntity.setOverdraftLimit(
                    BigDecimal.valueOf(
                            currentAccount.getOverdraftLimit()));

            entity = currentEntity;

        } else if (account instanceof SavingsAccount) {
            entity = new SavingsAccountEntity();

        } else {
            throw new IllegalArgumentException(
                    "Unsupported account type: "
                            + account.getClass().getName());
        }

        entity.setAccountNumber(account.getAccountNumber());
        entity.setCustomer(customerEntity);
        entity.setBalance(BigDecimal.valueOf(account.getBalance()));

        return entity;
    }

    public TransactionEntity toEntity(
            Transaction transaction,
            AccountEntity accountEntity) {

        TransactionEntity entity = new TransactionEntity();

        entity.setAccount(accountEntity);
        entity.setType(transaction.getType());

        entity.setAmount(
                BigDecimal.valueOf(transaction.getAmount()));

        entity.setBalanceAfter(
                BigDecimal.valueOf(transaction.getBalanceAfter()));

        entity.setDescription(transaction.getDescription());
        entity.setCreatedAt(transaction.getTimestamp());

        return entity;
    }
}