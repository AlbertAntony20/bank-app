
package com.example.bank.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.InsufficientFundsException;
import com.example.bank.Transaction;
import com.example.bank.TransactionType;
import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.TransactionEntity;
import com.example.bank.jpa.mapper.BankMapper;
import com.example.bank.jpa.repository.AccountJpaRepository;
import com.example.bank.jpa.repository.TransactionJpaRepository;

@Service
@ConditionalOnProperty(
        name = "bank.repository",
        havingValue = "jpa",
        matchIfMissing = true)
public class JpaBankingService {

    private final AccountJpaRepository accountRepository;
    private final TransactionJpaRepository transactionRepository;
    private final BankMapper mapper;

    public JpaBankingService(
            AccountJpaRepository accountRepository,
            TransactionJpaRepository transactionRepository,
            BankMapper mapper) {

        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.mapper = mapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deposit(String accountNumber, double amount)
            throws AccountNotFoundException {

        AccountEntity entity = lockAccount(accountNumber);

        Account account = mapper.toDomain(entity, false);
        account.deposit(amount);

        entity.setBalance(BigDecimal.valueOf(account.getBalance()));

        saveNewTransactions(account, entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(String accountNumber, double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        AccountEntity entity = lockAccount(accountNumber);

        Account account = mapper.toDomain(entity, false);
        account.withdraw(amount);

        entity.setBalance(BigDecimal.valueOf(account.getBalance()));

        saveNewTransactions(account, entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void transfer(
            String fromAccountNumber,
            String toAccountNumber,
            double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new IllegalArgumentException(
                    "Source and destination accounts must be different");
        }

        String firstAccount =
                fromAccountNumber.compareTo(toAccountNumber) < 0
                        ? fromAccountNumber : toAccountNumber;

        String secondAccount =
                fromAccountNumber.compareTo(toAccountNumber) < 0
                        ? toAccountNumber : fromAccountNumber;

        AccountEntity firstEntity = lockAccount(firstAccount);
        AccountEntity secondEntity = lockAccount(secondAccount);

        AccountEntity fromEntity =
                fromAccountNumber.equals(firstAccount)
                        ? firstEntity : secondEntity;

        AccountEntity toEntity =
                toAccountNumber.equals(firstAccount)
                        ? firstEntity : secondEntity;

        Account from = mapper.toDomain(fromEntity, false);
        Account to = mapper.toDomain(toEntity, false);

        // Change balances without creating ordinary
        // WITHDRAW and DEPOSIT transaction records.
        from.withdrawForTransfer(amount);
        to.receiveTransfer(amount);

        // Record exactly two transfer transactions.
        from.recordTransfer(
                TransactionType.TRANSFER_OUT,
                amount,
                "Transfer to " + toAccountNumber);

        to.recordTransfer(
                TransactionType.TRANSFER_IN,
                amount,
                "Transfer from " + fromAccountNumber);

        fromEntity.setBalance(
                BigDecimal.valueOf(from.getBalance()));

        toEntity.setBalance(
                BigDecimal.valueOf(to.getBalance()));

        saveNewTransactions(from, fromEntity);
        saveNewTransactions(to, toEntity);
    }

    @Transactional(readOnly = true)
    public List<Transaction> getTopTransactions(int count) {

        if (count <= 0) {
            return List.of();
        }

        return transactionRepository
                .findTopTransactions(PageRequest.of(0, count))
                .stream()
                .map(mapper::toDomainTransaction)
                .toList();
    }

    private AccountEntity lockAccount(String accountNumber)
            throws AccountNotFoundException {

        return accountRepository
                .findWithLockByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + accountNumber));
    }

    private void saveNewTransactions(
            Account account,
            AccountEntity entity) {

        for (Transaction transaction : account.getTransactions()) {

            TransactionEntity transactionEntity =
                    mapper.toEntity(transaction, entity);

            transactionRepository.save(transactionEntity);
        }
    }
}
