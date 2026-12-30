package com.example.bank.web;

import java.util.List;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.BankService;
import com.example.bank.InsufficientFundsException;
import com.example.bank.Transaction;
import com.example.bank.service.JpaBankingService;

import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.DepositRequest;
import com.example.bank.web.dto.TransactionDto;
import com.example.bank.web.dto.TransactionResult;
import com.example.bank.web.dto.TransferRequest;
import com.example.bank.web.dto.TransferResult;
import com.example.bank.web.dto.WithdrawRequest;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final BankService bankService;
    private final JpaBankingService jpaBankingService;

    public TransactionController(
            BankService bankService,
            JpaBankingService jpaBankingService) {

        this.bankService = bankService;
        this.jpaBankingService = jpaBankingService;
    }

    @PostMapping("/deposit")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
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
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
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
    @PreAuthorize("isAuthenticated()")
    public TransferResult transfer(
            @Valid @RequestBody TransferRequest request,
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false) String idempotencyKey)
            throws AccountNotFoundException, InsufficientFundsException {

        return jpaBankingService.transfer(
                request.fromAccount(),
                request.toAccount(),
                request.amount(),
                idempotencyKey);
    }
}