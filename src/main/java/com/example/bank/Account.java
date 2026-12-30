
package com.example.bank;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public abstract class Account {

    private static final AtomicInteger counter =
            new AtomicInteger(1000);

    private final String accountNumber;
    protected double balance;
    private final Customer customer;
    private final List<Transaction> transactions = new ArrayList<>();

    // Phase 1 constructor
    protected Account(Customer customer, double initialDeposit) {
        this.accountNumber = "ACC" + counter.incrementAndGet();
        this.customer = customer;
        this.balance = initialDeposit;

        addTransaction(
                TransactionType.DEPOSIT,
                initialDeposit,
                "Initial deposit");
    }

    // Phase 3 constructor
    protected Account(
            String accountNumber,
            Customer customer,
            double balance) {

        this.accountNumber = accountNumber;
        this.customer = customer;
        this.balance = balance;
    }

    // Rehydration
    public static Account rehydrate(
            AccountType type,
            String accountNumber,
            Customer customer,
            double balance,
            double overdraft,
            List<Transaction> transactions) {

        Account account;

        switch (type) {
            case SAVINGS ->
                account = new SavingsAccount(
                        accountNumber, customer, balance);

            case CURRENT ->
                account = new CurrentAccount(
                        accountNumber, customer, balance, overdraft);

            default ->
                throw new IllegalArgumentException(
                        "Unknown account type: " + type);
        }

        account.transactions.addAll(transactions);
        syncCounterFrom(accountNumber);

        return account;
    }

    public static void syncCounterFrom(String accountNumber) {

        if (accountNumber == null || !accountNumber.startsWith("ACC")) {
            return;
        }

        try {
            int number = Integer.parseInt(accountNumber.substring(3));
            counter.accumulateAndGet(number, Math::max);
        } catch (NumberFormatException ignored) {
        }
    }

    // Account operations
    public abstract AccountType getType();

    public void deposit(double amount) {
        validateAmount(amount);
        balance += amount;

        addTransaction(
                TransactionType.DEPOSIT,
                amount,
                "Deposit");
    }

    public abstract void withdraw(double amount)
            throws InsufficientFundsException;

    // Transfer balance operations without ordinary transaction records
    public abstract void withdrawForTransfer(double amount)
            throws InsufficientFundsException;

    public void receiveTransfer(double amount) {
        validateAmount(amount);
        balance += amount;
    }

    // Transfer transaction recording
    public void recordTransfer(
            TransactionType type,
            double amount,
            String description) {

        if (type != TransactionType.TRANSFER_IN
                && type != TransactionType.TRANSFER_OUT) {

            throw new IllegalArgumentException(
                    "Only transfer transactions can be recorded here");
        }

        validateAmount(amount);

        addTransaction(type, amount, description);
    }

    protected void addTransaction(
            TransactionType type,
            double amount,
            String description) {

        transactions.add(new Transaction(
                accountNumber,
                type,
                amount,
                balance,
                description));
    }

    protected void validateAmount(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException(
                    "Amount must be positive and finite");
        }
    }

    // Getters
    public String getAccountNumber() {
        return accountNumber;
    }

    public double getBalance() {
        return balance;
    }

    public Customer getCustomer() {
        return customer;
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    @Override
    public String toString() {
        return String.format(
                "%-10s | %-15s | Owner: %-20s | Balance: %10.2f",
                accountNumber,
                getClass().getSimpleName(),
                customer.getName(),
                balance);
    }
}
