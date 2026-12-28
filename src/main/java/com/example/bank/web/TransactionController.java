
package com.example.bank.web;

import java.util.List;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.BankService;
import com.example.bank.InsufficientFundsException;
import com.example.bank.Transaction;

import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.DepositRequest;
import com.example.bank.web.dto.TransactionDto;
import com.example.bank.web.dto.TransactionResult;
import com.example.bank.web.dto.TransferRequest;
import com.example.bank.web.dto.TransferResult;
import com.example.bank.web.dto.WithdrawRequest;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final BankService bankService;

    public TransactionController(BankService bankService) {
        this.bankService = bankService;
    }

    @PostMapping("/deposit")
    public TransactionResult deposit(
            @Valid @RequestBody DepositRequest request)
            throws AccountNotFoundException {

        bankService.deposit(
                request.accountNumber(),
                request.amount());

        Account account = bankService.getAccount(
                request.accountNumber());

        List<Transaction> transactions = account.getTransactions();

        Transaction transaction =
                transactions.get(transactions.size() - 1);

        return new TransactionResult(
                AccountDto.from(account),
                TransactionDto.from(transaction, transactions.size()));
    }

    @PostMapping("/withdraw")
    public TransactionResult withdraw(
            @Valid @RequestBody WithdrawRequest request)
            throws AccountNotFoundException, InsufficientFundsException {

        bankService.withdraw(
                request.accountNumber(),
                request.amount());

        Account account = bankService.getAccount(
                request.accountNumber());

        List<Transaction> transactions = account.getTransactions();

        Transaction transaction =
                transactions.get(transactions.size() - 1);

        return new TransactionResult(
                AccountDto.from(account),
                TransactionDto.from(transaction, transactions.size()));
    }

    @PostMapping("/transfer")
    public TransferResult transfer(
            @Valid @RequestBody TransferRequest request)
            throws AccountNotFoundException, InsufficientFundsException {

        bankService.transfer(
                request.fromAccount(),
                request.toAccount(),
                request.amount());

        Account from = bankService.getAccount(request.fromAccount());
        Account to = bankService.getAccount(request.toAccount());

        List<Transaction> outgoingTransactions = from.getTransactions();
        List<Transaction> incomingTransactions = to.getTransactions();

        Transaction txOut = outgoingTransactions.get(
                outgoingTransactions.size() - 1);

        Transaction txIn = incomingTransactions.get(
                incomingTransactions.size() - 1);

        return new TransferResult(
                AccountDto.from(from),
                AccountDto.from(to),
                TransactionDto.from(txOut, outgoingTransactions.size()),
                TransactionDto.from(txIn, incomingTransactions.size()));
    }
}
