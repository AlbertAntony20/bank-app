package com.example.bank;
import java.util.List;
import java.util.Scanner;

public class BankUI {
    private final BankService service;
    private final Scanner scanner = new Scanner(System.in);

    public BankUI(BankService service) {
        this.service = service;
    }

    public void run() {
        System.out.println("=== Welcome to OOP Bank ===");
        boolean running = true;

        while (running) {
            printMenu();
            int choice = readInt("Choose option: ");

            try {
                switch (choice) {
                    case 1  -> openSavings();
                    case 2  -> openCurrent();
                    case 3  -> deposit();
                    case 4  -> withdraw();
                    case 5  -> transfer();
                    case 6  -> showBalance();
                    case 7  -> showStatement();
                    case 8  -> listAccounts();
                    case 9  -> applyInterest();
                    case 10 -> highValueAccounts();
                    case 11 -> totalByType();
                    case 12 -> topTransactions();
                    case 13 -> richestAccount();
                    case 14 -> groupByType();
                    case 15 -> topCustomers();
                    case 0  -> running = false;
                    default -> System.out.println("Invalid option.");
                }
            } catch (InsufficientFundsException e) {
                System.out.println("  " + e.getMessage());
            } catch (AccountNotFoundException e) {
                System.out.println("  " + e.getMessage());
            } catch (IllegalArgumentException e) {
                System.out.println("  " + e.getMessage());
            } catch (Exception e) {
                System.out.println("  Unexpected error: " + e.getMessage());
            }
        }

        System.out.println("Thank you. Goodbye!");
    }

    private void printMenu() {
        System.out.println("""

                1) Open Savings Account
                2) Open Current Account
                3) Deposit
                4) Withdraw
                5) Transfer
                6) Check Balance
                7) Print Statement
                8) List All Accounts
                9) Apply Interest (Savings)
                10) High-Value Accounts (>= threshold)
                11) Totals by Account Type
                12) Top N Transactions
                13) Richest Account
                14) Group Accounts by Type
                15) Top N Customers by Balance
                0) Exit
                """);
    }

    private void openSavings() {
        Customer c = readCustomer();
        double amount = readDouble("Initial deposit: ");
        Account a = service.openSavingsAccount(c, amount);
        System.out.println("✔ Savings account created: " + a);
    }

    private void openCurrent() {
        Customer c = readCustomer();
        double amount = readDouble("Initial deposit: ");
        double overdraft = readDouble("Overdraft limit: ");
        Account a = service.openCurrentAccount(c, amount, overdraft);
        System.out.println("✔ Current account created: " + a);
    }

    private void deposit() throws AccountNotFoundException {
        String acc = read("Account number: ");
        double amt = readDouble("Amount: ");
        service.deposit(acc, amt);
        System.out.println("✔ Deposited " + amt + " into " + acc);
    }

    private void withdraw() throws AccountNotFoundException,
            InsufficientFundsException {
        String acc = read("Account number: ");
        double amt = readDouble("Amount: ");
        service.withdraw(acc, amt);
        System.out.println("✔ Withdrew " + amt + " from " + acc);
    }

    private void transfer() throws AccountNotFoundException,
            InsufficientFundsException {
        String from = read("From account: ");
        String to = read("To account: ");
        double amt = readDouble("Amount: ");
        service.transfer(from, to, amt);
        System.out.println("✔ Transferred " + amt + " from " + from + " to "
                + to);
    }

    private void showBalance() throws AccountNotFoundException {
        String acc = read("Account number: ");
        System.out.printf("Balance: %.2f%n", service.checkBalance(acc));
    }

    private void showStatement() throws AccountNotFoundException {
        String acc = read("Account number: ");
        List<Transaction> txns = service.getStatement(acc);
        System.out.println("--- Statement for " + acc + " ---");
        txns.forEach(System.out::println);
    }

    private void listAccounts() {
        List<Account> all = service.getAllAccounts();
        if (all.isEmpty()) {
            System.out.println("No accounts yet.");
            return;
        }
        all.forEach(System.out::println);
    }

    private void applyInterest() throws AccountNotFoundException {
        String acc = read("Savings account number: ");
        service.applyInterest(acc);
        System.out.println("✔ Interest applied.");
    }

    // ---------- Phase 2 reporting handlers ----------

    private void highValueAccounts() {
        double threshold = readDouble("Minimum balance threshold: ");
        List<Account> list = service.getHighValueAccounts(threshold);

        if (list.isEmpty()) {
            System.out.println("No accounts above threshold.");
            return;
        }

        list.forEach(System.out::println);
    }

    private void totalByType() {
        System.out.println("--- Total Balance by Account Type ---");
        service.getTotalBalanceByAccountType()
                .forEach((k, v) -> System.out.printf("%-10s : %12.2f%n", k,
                        v));

        System.out.println("--- Total DEPOSIT Transactions by Account Type ---");
        service.getTotalDepositsByAccountType()
                .forEach((k, v) -> System.out.printf("%-10s : %12.2f%n", k,
                        v));
    }

    private void topTransactions() {
        int n = readInt("How many top transactions? ");
        System.out.println("--- Top " + n + " Transactions ---");
        service.getTopTransactions(n).forEach(t ->
                System.out.printf("Acc %-8s | %s%n", t.getAccountNumber(),
                        t));
    }

    private void richestAccount() {
        service.getRichestAccount().ifPresentOrElse(
                a -> System.out.println("Richest: " + a),
                () -> System.out.println("No accounts yet."));
    }

    private void groupByType() {
        service.groupAccountsByType().forEach((type, accounts) -> {
            System.out.println("== " + type + " (" + accounts.size() + ") ==");
            accounts.forEach(System.out::println);
        });
    }

    private void topCustomers() {
        int n = readInt("Top N customers? ");
        service.getTopCustomersByBalance(n).forEach(System.out::println);
    }

    // ---------- input helpers ----------

    private Customer readCustomer() {
        String id = read("Customer ID: ");
        String name = read("Customer name: ");
        String email = read("Customer email: ");
        return new Customer(id, name, email);
    }

    private String read(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private double readDouble(String prompt) {
        while (true) {
            try {
                return Double.parseDouble(read(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Enter a valid number.");
            }
        }
    }

    private int readInt(String prompt) {
        while (true) {
            try {
                return Integer.parseInt(read(prompt));
            } catch (NumberFormatException e) {
                System.out.println("Enter a valid integer.");
            }
        }
    }
}