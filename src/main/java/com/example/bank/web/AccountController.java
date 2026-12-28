
package com.example.bank.web;

import java.util.List;
import java.util.Map;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.AccountType;
import com.example.bank.BankService;
import com.example.bank.Customer;
import com.example.bank.Transaction;

import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.OpenAccountRequest;
import com.example.bank.web.dto.TransactionDto;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final BankService bankService;

    public AccountController(BankService bankService) {
        this.bankService = bankService;
    }

    @GetMapping
    public List<AccountDto> getAllAccounts() {
        return bankService.getAllAccounts().stream()
                .map(AccountDto::from)
                .toList();
    }

    @GetMapping("/{number}")
    public AccountDto getAccount(@PathVariable String number)
            throws AccountNotFoundException {

        return AccountDto.from(bankService.getAccount(number));
    }

    @GetMapping("/{number}/transactions")
    public List<TransactionDto> getTransactions(
            @PathVariable String number)
            throws AccountNotFoundException {

        List<Transaction> transactions =
                bankService.getStatement(number);

        return transactions.stream()
                .map(transaction -> TransactionDto.from(
                        transaction,
                        transactions.indexOf(transaction) + 1))
                .toList();
    }

    @PostMapping
    public AccountDto openAccount(
            @Valid @RequestBody OpenAccountRequest request) {

        Customer customer = new Customer(
                request.customer().id(),
                request.customer().name(),
                request.customer().email());

        AccountType accountType;

        try {
            accountType = AccountType.valueOf(
                    request.accountType().trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid account type. Use SAVINGS or CURRENT.");
        }

        Account account;

        switch (accountType) {
            case SAVINGS -> account = bankService.openSavingsAccount(
                    customer,
                    request.initialDeposit());

            case CURRENT -> account = bankService.openCurrentAccount(
                    customer,
                    request.initialDeposit(),
                    request.overdraftLimit() == null
                            ? 0.0
                            : request.overdraftLimit());
            
            default -> throw new IllegalArgumentException(
                    "Unsupported account type");
        }

        return AccountDto.from(account);
    }

    @PostMapping("/{number}/interest")
    public Map<String, Object> applyInterest(
            @PathVariable String number)
            throws AccountNotFoundException {

        Account account = bankService.getAccount(number);
        double previousBalance = account.getBalance();

        bankService.applyInterest(number);

        Account updatedAccount = bankService.getAccount(number);

        List<Transaction> transactions =
                updatedAccount.getTransactions();

        Transaction interestTransaction =
                transactions.get(transactions.size() - 1);

        double interest = updatedAccount.getBalance() - previousBalance;

        return Map.of(
                "account", AccountDto.from(updatedAccount),
                "interest", interest,
                "transaction", TransactionDto.from(
                        interestTransaction,
                        transactions.size()));
    }
}
