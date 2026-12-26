
package com.example.bank;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

@Service
public class BankService {

    private final AccountRepository repository;

    public BankService(AccountRepository repository) {
        this.repository = repository;
    }

    // ---------- Account opening ----------

    public Account openSavingsAccount(Customer customer, double initialDeposit) {
        Account a = new SavingsAccount(customer, initialDeposit);
        repository.save(a);
        return a;
    }

    public Account openCurrentAccount(
            Customer customer,
            double initialDeposit,
            double overdraftLimit) {

        Account a = new CurrentAccount(customer, initialDeposit, overdraftLimit);
        repository.save(a);
        return a;
    }

    // ---------- Operations ----------

    public Account getAccount(String accountNumber)
            throws AccountNotFoundException {
        return repository.findByNumber(accountNumber);
    }

    public void deposit(String accountNumber, double amount)
            throws AccountNotFoundException {

        Account a = repository.findByNumber(accountNumber);
        a.deposit(amount);
        repository.save(a);
    }

    public void withdraw(String accountNumber, double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        Account a = repository.findByNumber(accountNumber);
        a.withdraw(amount);
        repository.save(a);
    }

    public void transfer(String fromAcc, String toAcc, double amount)
            throws AccountNotFoundException, InsufficientFundsException {

        Account from = repository.findByNumber(fromAcc);
        Account to = repository.findByNumber(toAcc);

        from.withdraw(amount);
        to.deposit(amount);

        from.addTransaction(
                TransactionType.TRANSFER_OUT,
                amount,
                "Transfer to " + toAcc);

        to.addTransaction(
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

        Account a = repository.findByNumber(accountNumber);

        if (a instanceof SavingsAccount sa) {
            sa.applyInterest();
            repository.save(a);
        } else {
            throw new IllegalArgumentException(
                    "Interest applies only to savings accounts");
        }
    }

    // =====================================================================
    // Phase 2 — Reporting (Streams & Collectors)
    // =====================================================================

    public List<Account> getHighValueAccounts(double threshold) {
        return repository.findAll().stream()
                .filter(a -> a.getBalance() >= threshold)
                .sorted(Comparator.comparingDouble(Account::getBalance).reversed())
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
                                a -> a.getTransactions().stream()
                                        .filter(t -> t.getType()
                                                == TransactionType.DEPOSIT),
                                Collectors.summingDouble(Transaction::getAmount))));
    }

    public List<Transaction> getTopTransactions(int n) {
        return repository.findAll().stream()
                .flatMap(a -> a.getTransactions().stream())
                .sorted(Comparator.comparingDouble(Transaction::getAmount).reversed())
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
                .sorted(Comparator.comparingDouble(Account::getBalance).reversed())
                .toList();
    }

    public Map<String, Double> getCustomerTotalBalance() {
        return repository.findAll().stream()
                .collect(Collectors.groupingBy(
                        a -> a.getCustomer().getId() + " - "
                                + a.getCustomer().getName(),
                        Collectors.summingDouble(Account::getBalance)));
    }

    public List<String> getTopCustomersByBalance(int n) {
        return getCustomerTotalBalance().entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(n)
                .map(e -> String.format(
                        "%-30s : %10.2f",
                        e.getKey(),
                        e.getValue()))
                .toList();
    }
}
