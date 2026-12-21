package com.example.bank;
public class CurrentAccount extends Account {
    private final double overdraftLimit;

    // ---- Phase 1 constructor ----

    public CurrentAccount(Customer customer, double initialDeposit, double
            overdraftLimit) {
        super(customer, initialDeposit);
        if (overdraftLimit < 0)
            throw new IllegalArgumentException("Overdraft limit cannot be negative");
        this.overdraftLimit = overdraftLimit;
    }

    // ---- Phase 3 constructor (rehydration) ----

    protected CurrentAccount(String accountNumber, Customer customer,
            double balance, double overdraftLimit) {
        super(accountNumber, customer, balance);
        this.overdraftLimit = overdraftLimit;
    }

    @Override
    public AccountType getType() {
        return AccountType.CURRENT;
    }

    public double getOverdraftLimit() {
        return overdraftLimit;
    }   // <-- new, used by JDBC save

    @Override
    public void withdraw(double amount) throws InsufficientFundsException {
        validateAmount(amount);
        if (balance - amount < -overdraftLimit)
            throw new InsufficientFundsException(
                    "Overdraft limit of " + overdraftLimit + " exceeded");
        balance -= amount;
        addTransaction(TransactionType.WITHDRAW, amount, "Withdrawal (overdraft allowed)");
    }
}