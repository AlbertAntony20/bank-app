package com.example.bank;
public class Main {
    public static void main(String[] args) {
        // Phase 3: swap the repository binding.
        // (BankUI, BankService, and all domain classes are untouched.)

        AccountRepository repository = new JdbcAccountRepository();
        BankService service = new BankService(repository);

        new BankUI(service).run();
    }
}