
package com.example.bank.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.CurrentAccount;
import com.example.bank.Customer;
import com.example.bank.InsufficientFundsException;
import com.example.bank.SavingsAccount;
import com.example.bank.Transaction;
import com.example.bank.TransactionType;
import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.CurrentAccountEntity;
import com.example.bank.jpa.entity.TransactionEntity;
import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.mapper.BankMapper;
import com.example.bank.jpa.repository.AccountJpaRepository;
import com.example.bank.jpa.repository.TransactionJpaRepository;
import com.example.bank.jpa.repository.UserJpaRepository;
import com.example.bank.jpa.spec.AccountSpecs;
import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.TransactionDto;
import com.example.bank.web.dto.TransferResult;

@Service
@ConditionalOnProperty(
        name = "bank.repository",
        havingValue = "jpa",
        matchIfMissing = true)
public class JpaBankingService {

    private static final String TRANSFER_ENDPOINT =
            "POST /api/transactions/transfer";

    private final AccountJpaRepository accountRepository;
    private final TransactionJpaRepository transactionRepository;
    private final UserJpaRepository userRepository;
    private final BankMapper mapper;
    private final IdempotencyService idempotencyService;

    public JpaBankingService(
            AccountJpaRepository accountRepository,
            TransactionJpaRepository transactionRepository,
            UserJpaRepository userRepository,
            BankMapper mapper,
            IdempotencyService idempotencyService) {

        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
        this.idempotencyService = idempotencyService;
    }

    // CREATE ACCOUNT

    @Transactional(rollbackFor = Exception.class)
    public Account openAccount(
            Customer customer,
            String accountType,
            double initialDeposit,
            Double overdraftLimit) {

        UserEntity customerEntity = userRepository
                .findById(customer.getId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer does not exist: " + customer.getId()));

        accountRepository.findAll().forEach(
                entity -> Account.syncCounterFrom(
                        entity.getAccountNumber()));

        Account account;

        switch (accountType.trim().toUpperCase()) {
            case "SAVINGS" ->
                account = new SavingsAccount(customer, initialDeposit);

            case "CURRENT" ->
                account = new CurrentAccount(
                        customer,
                        initialDeposit,
                        overdraftLimit == null ? 0.0 : overdraftLimit);

            default ->
                throw new IllegalArgumentException(
                        "Account type must be SAVINGS or CURRENT");
        }

        AccountEntity entity = mapper.toEntity(
                account,
                customerEntity);

        AccountEntity saved = accountRepository.save(entity);

        saveNewTransactions(account, saved);

        return account;
    }

    // DEPOSIT

    @Transactional(rollbackFor = Exception.class)
    public void deposit(String accountNumber, double amount)
            throws AccountNotFoundException {

        AccountEntity entity = lockAccount(accountNumber);

        Account account = mapper.toDomain(entity, false);
        account.deposit(amount);

        entity.setBalance(
                BigDecimal.valueOf(account.getBalance()));

        saveNewTransactions(account, entity);
    }

    // WITHDRAW

    @Transactional(rollbackFor = Exception.class)
    public void withdraw(String accountNumber, double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        AccountEntity entity = lockAccount(accountNumber);

        Account account = mapper.toDomain(entity, false);
        account.withdraw(amount);

        entity.setBalance(
                BigDecimal.valueOf(account.getBalance()));

        saveNewTransactions(account, entity);
    }

    // TRANSFER WITH IDEMPOTENCY

    @Transactional(rollbackFor = Exception.class)
    public TransferResult transfer(
            String fromAccountNumber,
            String toAccountNumber,
            double amount,
            String idempotencyKey)
            throws AccountNotFoundException, InsufficientFundsException {

        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new IllegalArgumentException(
                    "Source and destination accounts must be different");
        }

        String requestHash = idempotencyService.createRequestHash(
                TRANSFER_ENDPOINT,
                List.of(fromAccountNumber, toAccountNumber, amount));

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {

            Optional<TransferResult> cached =
                    idempotencyService.findResponse(
                            idempotencyKey,
                            TRANSFER_ENDPOINT,
                            requestHash,
                            TransferResult.class);

            if (cached.isPresent()) {
                return cached.get();
            }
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

        from.withdrawForTransfer(amount);
        to.receiveTransfer(amount);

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

        Transaction outTransaction =
                from.getTransactions().get(
                        from.getTransactions().size() - 1);

        Transaction inTransaction =
                to.getTransactions().get(
                        to.getTransactions().size() - 1);

        TransferResult result = new TransferResult(
                AccountDto.from(from),
                AccountDto.from(to),
                TransactionDto.from(outTransaction, 0L),
                TransactionDto.from(inTransaction, 0L));

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            idempotencyService.saveResponse(
                    idempotencyKey,
                    TRANSFER_ENDPOINT,
                    requestHash,
                    result);
        }

        return result;
    }

    // GET ACCOUNT ENTITY

    @Transactional(readOnly = true)
    public AccountEntity getAccountEntity(String accountNumber)
            throws AccountNotFoundException {

        return accountRepository
                .findWithDetailsByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        accountNumber));
    }

    // PATCH ACCOUNT

    @Transactional(rollbackFor = Exception.class)
    public Account patchAccount(
            String accountNumber,
            Double newOverdraftLimit)
            throws AccountNotFoundException {

        AccountEntity entity = accountRepository
                .findWithDetailsByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        accountNumber));

        if (newOverdraftLimit != null) {

            if (!Double.isFinite(newOverdraftLimit)
                    || newOverdraftLimit < 0) {
                throw new IllegalArgumentException(
                        "Overdraft limit must be non-negative and finite");
            }

            if (!(entity instanceof CurrentAccountEntity currentEntity)) {
                throw new IllegalArgumentException(
                        "overdraftLimit can only be patched on CURRENT accounts");
            }

            currentEntity.setOverdraftLimit(
                    BigDecimal.valueOf(newOverdraftLimit));

            accountRepository.saveAndFlush(entity);
        }

        return mapper.toDomain(entity, false);
    }

    // DELETE ACCOUNT

    @Transactional(rollbackFor = Exception.class)
    public void deleteAccount(String accountNumber)
            throws AccountNotFoundException {

        AccountEntity entity = accountRepository
                .findWithDetailsByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        accountNumber));

        if (Math.abs(entity.getBalance().doubleValue()) > 0.001) {
            throw new IllegalArgumentException(
                    "Cannot delete account " + accountNumber
                            + " â€” non-zero balance ("
                            + entity.getBalance()
                            + "). Withdraw all funds first.");
        }

        accountRepository.delete(entity);
    }

    // PAGED ACCOUNT LIST

    @Transactional(readOnly = true)
    public Page<AccountEntity> findAccountsPaged(
            String type,
            String customerId,
            Double minBalance,
            String search,
            Pageable pageable) {

        return accountRepository.findAll(
                AccountSpecs.filter(
                        type,
                        customerId,
                        minBalance == null
                                ? null
                                : BigDecimal.valueOf(minBalance),
                        search),
                pageable);
    }

    // PAGED STATEMENT

    @Transactional(readOnly = true)
    public Page<TransactionEntity> getStatementPage(
            String accountNumber,
            Pageable pageable)
            throws AccountNotFoundException {

        accountRepository.findById(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        accountNumber));

        return transactionRepository.findByAccountNumberPaged(
                accountNumber,
                pageable);
    }

    // PAGED TOP TRANSACTIONS

    @Transactional(readOnly = true)
    public Page<TransactionEntity> getTopTransactionsPage(
            Pageable pageable) {

        return transactionRepository.findTopByAmountPaged(pageable);
    }

    // PAGED HIGH-VALUE ACCOUNTS

    @Transactional(readOnly = true)
    public Page<AccountEntity> getHighValuePaged(
            double threshold,
            Pageable pageable) {

        return accountRepository.findAll(
                AccountSpecs.filter(
                        null,
                        null,
                        BigDecimal.valueOf(threshold),
                        null),
                pageable);
    }

    // EXISTING PHASE 9 METHOD

    @Transactional(readOnly = true)
    public List<Transaction> getTopTransactions(int count) {

        if (count <= 0) {
            return List.of();
        }

        return transactionRepository
                .findTopTransactions(
                        org.springframework.data.domain.PageRequest.of(
                                0, count))
                .stream()
                .map(mapper::toDomainTransaction)
                .toList();
    }

    // INTERNAL HELPERS

    private AccountEntity lockAccount(String accountNumber)
            throws AccountNotFoundException {

        return accountRepository
                .findWithLockByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        accountNumber));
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
