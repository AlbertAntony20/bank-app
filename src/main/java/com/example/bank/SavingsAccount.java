
package com.example.bank;

public class SavingsAccount extends Account {

    private static final double MIN_BALANCE = 1_000.0;
    private static final double INTEREST_RATE = 0.04;

    // Phase 1 constructor
    public SavingsAccount(Customer customer, double initialDeposit) {
        super(customer, initialDeposit);

        if (initialDeposit < MIN_BALANCE) {
            throw new IllegalArgumentException(
                    "Savings account requires minimum initial deposit of "
                            + MIN_BALANCE);
        }
    }

    // Phase 3 constructor (rehydration)
    protected SavingsAccount(
            String accountNumber,
            Customer customer,
            double balance) {

        super(accountNumber, customer, balance);
    }

    @Override
    public AccountType getType() {
        return AccountType.SAVINGS;
    }

    @Override
    public void withdraw(double amount)
            throws InsufficientFundsException {

        validateAmount(amount);

        if (balance - amount < MIN_BALANCE) {
            throw new InsufficientFundsException(
                    "Withdrawal denied: minimum balance of "
                            + MIN_BALANCE + " must be maintained");
        }

        balance -= amount;

        addTransaction(
                TransactionType.WITHDRAW,
                amount,
                "Withdrawal");
    }

    @Override
    public void withdrawForTransfer(double amount)
            throws InsufficientFundsException {

        validateAmount(amount);

        if (balance - amount < MIN_BALANCE) {
            throw new InsufficientFundsException(
                    "Transfer denied: minimum balance of "
                            + MIN_BALANCE + " must be maintained");
        }

        balance -= amount;
    }

    public void applyInterest() {
        double interest = balance * INTEREST_RATE;
        balance += interest;

        addTransaction(
                TransactionType.INTEREST,
                interest,
                "Annual interest @ 4%");
    }
}
