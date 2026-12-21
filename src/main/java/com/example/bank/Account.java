package com.example.bank;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class Account {
    private static int counter = 1000;
    private final String accountNumber;
    protected double balance;
    private final Customer customer;
    private final List<Transaction> transactions = new ArrayList<>();

    // ---- Phase 1 constructor (live account creation) ----

    protected Account(Customer customer, double initialDeposit) {
        this.accountNumber = "ACC" + (++counter);
        this.customer = customer;
        this.balance = initialDeposit;
        addTransaction(TransactionType.DEPOSIT, initialDeposit, "Initial deposit");
    }

    // ---- Phase 3 constructor (rehydration — no counter bump, no initial txn) ----

    protected Account(String accountNumber, Customer customer, double balance) {
        this.accountNumber = accountNumber;
        this.customer = customer;
        this.balance = balance;
    }

    // =====================================================================
    //  Phase 3 — rehydrate hook
    // =====================================================================

    /**
     * Rebuilds an Account from persisted rows.
     *
     * @param type          which subclass to materialise
     * @param accountNumber existing account number (from DB)
     * @param customer      owning customer
     * @param balance       current balance
     * @param overdraft     overdraft limit (ignored for SAVINGS)
     * @param transactions  persisted transaction history, oldest first
     */
    public static Account rehydrate(AccountType type, String accountNumber,
            Customer customer, double balance, double overdraft,
            List<Transaction> transactions) {

        Account a;

        switch (type) {
            case SAVINGS -> a = new SavingsAccount(accountNumber, customer, balance);
            case CURRENT -> a = new CurrentAccount(accountNumber, customer,
                    balance, overdraft);
            default -> throw new IllegalArgumentException("Unknown account type: " + type);
        }

        a.transactions.addAll(transactions);
        syncCounterFrom(accountNumber);
        return a;
    }

    /** Advance the auto-increment counter to at least the loaded number. */
    public static void syncCounterFrom(String accountNumber) {
        if (accountNumber == null || !accountNumber.startsWith("ACC")) return;

        try {
            int n = Integer.parseInt(accountNumber.substring(3));
            if (n > counter) counter = n;
        } catch (NumberFormatException ignored) {
        }
    }

    // =====================================================================
    //  Phase 1 / Phase 2 methods (unchanged)
    // =====================================================================

    public abstract AccountType getType();

    public void deposit(double amount) {
        validateAmount(amount);
        balance += amount;
        addTransaction(TransactionType.DEPOSIT, amount, "Deposit");
    }

    public abstract void withdraw(double amount) throws InsufficientFundsException;

    protected void addTransaction(TransactionType type, double amount, String
            desc) {
        transactions.add(new Transaction(accountNumber, type, amount,
                balance, desc));
    }

    protected void validateAmount(double amount) {
        if (amount <= 0) throw new IllegalArgumentException("Amount must be positive");
    }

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
        return String.format("%-10s | %-15s | Owner: %-20s | Balance: %10.2f",
                accountNumber, getClass().getSimpleName(),
                customer.getName(), balance);
    }
}