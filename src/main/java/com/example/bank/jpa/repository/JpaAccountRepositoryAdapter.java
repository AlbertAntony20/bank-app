package com.example.bank.jpa.repository;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.AccountRepository;
import com.example.bank.CurrentAccount;
import com.example.bank.Transaction;
import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.CurrentAccountEntity;
import com.example.bank.jpa.entity.TransactionEntity;
import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.mapper.BankMapper;

@Repository
@Transactional
@ConditionalOnProperty(
        name = "bank.repository",
        havingValue = "jpa",
        matchIfMissing = true)
public class JpaAccountRepositoryAdapter implements AccountRepository {

    private final AccountJpaRepository accountRepository;
    private final UserJpaRepository userRepository;
    private final TransactionJpaRepository transactionRepository;
    private final BankMapper mapper;

    public JpaAccountRepositoryAdapter(
            AccountJpaRepository accountRepository,
            UserJpaRepository userRepository,
            TransactionJpaRepository transactionRepository,
            BankMapper mapper) {

        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.mapper = mapper;
    }

    @Override
    public void save(Account account) {

        AccountEntity existing = accountRepository
                .findById(account.getAccountNumber())
                .orElse(null);

        UserEntity customer = userRepository
                .findById(account.getCustomer().getId())
                .orElseGet(() -> userRepository.save(
                        new UserEntity(
                                account.getCustomer().getId(),
                                account.getCustomer().getName(),
                                account.getCustomer().getEmail(),
                                null,
                                null)));

        AccountEntity entity = existing != null
                ? existing
                : mapper.toEntity(account, customer);

        entity.setCustomer(customer);
        entity.setBalance(BigDecimal.valueOf(account.getBalance()));

        if (entity instanceof CurrentAccountEntity currentEntity
                && account instanceof CurrentAccount currentAccount) {

            currentEntity.setOverdraftLimit(
                    BigDecimal.valueOf(
                            currentAccount.getOverdraftLimit()));
        }

        AccountEntity saved = accountRepository.save(entity);

        List<Transaction> domainTransactions = account.getTransactions();

        long existingTransactionCount =
                transactionRepository.countByAccount_AccountNumber(
                        account.getAccountNumber());

        if (existingTransactionCount > domainTransactions.size()) {
            throw new IllegalStateException(
                    "Persisted transaction history exceeds domain history for account "
                            + account.getAccountNumber());
        }

        for (int i = Math.toIntExact(existingTransactionCount);
                i < domainTransactions.size();
                i++) {

            TransactionEntity transactionEntity =
                    mapper.toEntity(domainTransactions.get(i), saved);

            transactionRepository.save(transactionEntity);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Account findByNumber(String accountNumber)
            throws AccountNotFoundException {

        AccountEntity entity = accountRepository
                .findWithDetailsByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + accountNumber));

        return mapper.toDomain(entity, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> findAll() {

        return accountRepository.findAllWithDetails()
                .stream()
                .map(entity -> mapper.toDomain(entity, true))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> findByCustomer(String customerId) {

        return accountRepository.findByCustomerIdWithDetails(customerId)
                .stream()
                .map(entity -> mapper.toDomain(entity, true))
                .toList();
    }

    @Override
    public void delete(String accountNumber) {
        accountRepository.deleteById(accountNumber);
    }
}