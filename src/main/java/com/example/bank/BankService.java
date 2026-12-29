
package com.example.bank;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.bank.service.JpaBankingService;

@Service
public class BankService {

    private final AccountRepository repository;
    private final JpaBankingService jpaBankingService;

    // Standalone console application constructor
    public BankService(AccountRepository repository) {
        this(repository, null);
    }

    // Spring Boot constructor
    @Autowired
    public BankService(
            AccountRepository repository,
            ObjectProvider<JpaBankingService> jpaBankingServiceProvider) {

        this.repository = repository;
        this.jpaBankingService =
                jpaBankingServiceProvider.getIfAvailable();
    }

    // ---------- Account opening ----------

    public Account openSavingsAccount(Customer customer, double initialDeposit) {
        Account account = new SavingsAccount(customer, initialDeposit);
        repository.save(account);
        return account;
    }

    public Account openCurrentAccount(
            Customer customer,
            double initialDeposit,
            double overdraftLimit) {

        Account account = new CurrentAccount(
                customer, initialDeposit, overdraftLimit);

        repository.save(account);
        return account;
    }

    // ---------- Operations ----------

    public Account getAccount(String accountNumber)
            throws AccountNotFoundException {

        return repository.findByNumber(accountNumber);
    }

    public void deposit(String accountNumber, double amount)
            throws AccountNotFoundException {

        if (jpaBankingService != null) {
            jpaBankingService.deposit(accountNumber, amount);
            return;
        }

        Account account = repository.findByNumber(accountNumber);
        account.deposit(amount);
        repository.save(account);
    }

    public void withdraw(String accountNumber, double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        if (jpaBankingService != null) {
            jpaBankingService.withdraw(accountNumber, amount);
            return;
        }

        Account account = repository.findByNumber(accountNumber);
        account.withdraw(amount);
        repository.save(account);
    }

    public void transfer(String fromAcc, String toAcc, double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        if (jpaBankingService != null) {
            jpaBankingService.transfer(fromAcc, toAcc, amount, null);
            return;
        }

        Account from = repository.findByNumber(fromAcc);
        Account to = repository.findByNumber(toAcc);

        from.withdraw(amount);
        to.deposit(amount);

        from.recordTransfer(
                TransactionType.TRANSFER_OUT,
                amount,
                "Transfer to " + toAcc);

        to.recordTransfer(
                TransactionType.TRANSFER_IN,
                amount,
                "Transfer from " + fromAcc);

        repository.save(from);
        repository.save(to);
    }

    public double checkBalance(String accountNumber)
            throws AccountNotFoundException {

        return repository.findByNumber(accountNumber).getBalance();
    }

    public List<Transaction> getStatement(String accountNumber)
            throws AccountNotFoundException {

        return repository.findByNumber(accountNumber).getTransactions();
    }

    public List<Account> getAllAccounts() {
        return repository.findAll();
    }

    public List<Account> getAccountsByCustomer(String customerId) {
        return repository.findByCustomer(customerId);
    }

    public void applyInterest(String accountNumber)
            throws AccountNotFoundException {

        Account account = repository.findByNumber(accountNumber);

        if (account instanceof SavingsAccount savingsAccount) {
            savingsAccount.applyInterest();
            repository.save(account);
        } else {
            throw new IllegalArgumentException(
                    "Interest applies only to savings accounts");
        }
    }

    // ---------- Reporting ----------

    public List<Account> getHighValueAccounts(double threshold) {
        return repository.findAll().stream()
                .filter(account -> account.getBalance() >= threshold)
                .sorted(Comparator.comparingDouble(
                        Account::getBalance).reversed())
                .toList();
    }

    public Map<AccountType, Double> getTotalBalanceByAccountType() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(
                        Account::getType,
                        TreeMap::new,
                        Collectors.summingDouble(Account::getBalance)));
    }

    public Map<AccountType, Double> getTotalDepositsByAccountType() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(
                        Account::getType,
                        Collectors.flatMapping(
                                account -> account.getTransactions().stream()
                                        .filter(transaction ->
                                                transaction.getType()
                                                        == TransactionType.DEPOSIT),
                                Collectors.summingDouble(
                                        Transaction::getAmount))));
    }

    public List<Transaction> getTopTransactions(int n) {

        if (jpaBankingService != null) {
            return jpaBankingService.getTopTransactions(n);
        }

        return repository.findAll().stream()
                .flatMap(account -> account.getTransactions().stream())
                .sorted(Comparator.comparingDouble(
                        Transaction::getAmount).reversed())
                .limit(n)
                .toList();
    }

    public Optional<Account> getRichestAccount() {
        return repository.findAll().stream()
                .max(Comparator.comparingDouble(Account::getBalance));
    }

    public Map<AccountType, List<Account>> groupAccountsByType() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(Account::getType));
    }

    public List<Account> getAccountsSortedByBalance() {
        return repository.findAll().stream()
                .sorted(Comparator.comparingDouble(
                        Account::getBalance).reversed())
                .toList();
    }

    public Map<String, Double> getCustomerTotalBalance() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(
                        account -> account.getCustomer().getId()
                                + " - " + account.getCustomer().getName(),
                        Collectors.summingDouble(Account::getBalance)));
    }

    public List<String> getTopCustomersByBalance(int n) {
        return getCustomerTotalBalance().entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(n)
                .map(entry -> String.format(
                        "%-30s : %10.2f",
                        entry.getKey(),
                        entry.getValue()))
                .toList();
    }
}
