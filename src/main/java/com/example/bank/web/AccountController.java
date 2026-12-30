
package com.example.bank.web;

import java.util.List;
import java.util.stream.IntStream;

import com.example.bank.Account;
import com.example.bank.AccountNotFoundException;
import com.example.bank.BankService;
import com.example.bank.Customer;
import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.TransactionEntity;
import com.example.bank.jpa.mapper.BankMapper;
import com.example.bank.service.JpaBankingService;
import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.OpenAccountRequest;
import com.example.bank.web.dto.PageResponse;
import com.example.bank.web.dto.PatchAccountRequest;
import com.example.bank.web.dto.TransactionDto;

import jakarta.validation.Valid;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final BankService service;
    private final JpaBankingService jpa;
    private final BankMapper mapper;

    public AccountController(
            BankService service,
            ObjectProvider<JpaBankingService> jpaProvider,
            BankMapper mapper) {

        this.service = service;
        this.jpa = jpaProvider.getIfAvailable();
        this.mapper = mapper;
    }

    // LIST - PAGED AND FILTERED

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<AccountDto> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) Double minBalance,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "accountNumber,asc") String sort) {

        validatePagination(page, size);

        if (jpa == null) {
            List<AccountDto> all = service.getAllAccounts()
                    .stream()
                    .map(AccountDto::from)
                    .toList();

            return new PageResponse<>(
                    all, 0, all.size(), all.size(),
                    all.isEmpty() ? 0 : 1, true, true);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                parseSort(sort));

        Page<AccountEntity> result = jpa.findAccountsPaged(
                type,
                customerId,
                minBalance,
                search,
                pageable);

        return PageResponse.from(result, AccountDto::fromEntity);
    }

    // GET ONE ACCOUNT

    @GetMapping("/{number}")
    @PreAuthorize("isAuthenticated()")
    public AccountDto get(@PathVariable String number)
            throws AccountNotFoundException {

        if (jpa != null) {
            return AccountDto.fromEntity(
                    jpa.getAccountEntity(number));
        }

        return AccountDto.from(service.getAccount(number));
    }

    // PAGED ACCOUNT STATEMENT

    @GetMapping("/{number}/transactions")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<TransactionDto> transactions(
            @PathVariable String number,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size)
            throws AccountNotFoundException {

        validatePagination(page, size);

        if (jpa == null) {
            List<com.example.bank.Transaction> transactions =
                    service.getStatement(number);

            List<TransactionDto> all = IntStream.range(0, transactions.size())
                    .mapToObj(index -> TransactionDto.from(
                            transactions.get(index),
                            index + 1L))
                    .toList();

            return new PageResponse<>(
                    all, 0, all.size(), all.size(),
                    all.isEmpty() ? 0 : 1, true, true);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.ASC, "id"));

        Page<TransactionEntity> result =
                jpa.getStatementPage(number, pageable);

        return PageResponse.from(result, TransactionDto::fromEntity);
    }

    // CREATE ACCOUNT

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public ResponseEntity<AccountDto> open(
            @Valid @RequestBody OpenAccountRequest request)
            throws AccountNotFoundException {

        Customer customer = new Customer(
                request.customer().id(),
                request.customer().name(),
                request.customer().email());

        if (jpa == null) {
            throw new IllegalStateException(
                    "Account creation requires bank.repository=jpa");
        }

        Account account = jpa.openAccount(
                customer,
                request.accountType(),
                request.initialDeposit(),
                request.overdraftLimit());

        AccountEntity savedAccount =
                jpa.getAccountEntity(account.getAccountNumber());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(AccountDto.fromEntity(savedAccount));
    }

    // PATCH ACCOUNT

    @PatchMapping("/{number}")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public AccountDto patch(
            @PathVariable String number,
            @RequestBody PatchAccountRequest request)
            throws AccountNotFoundException {

        if (jpa == null) {
            throw new IllegalStateException(
                    "PATCH requires bank.repository=jpa");
        }

        jpa.patchAccount(number, request.overdraftLimit());

        return AccountDto.fromEntity(
                jpa.getAccountEntity(number));
    }

    // DELETE ACCOUNT

    @DeleteMapping("/{number}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable String number)
            throws AccountNotFoundException {

        if (jpa == null) {
            throw new IllegalStateException(
                    "DELETE requires bank.repository=jpa");
        }

        jpa.deleteAccount(number);

        return ResponseEntity.noContent().build();
    }

    // APPLY INTEREST

    @PostMapping("/{number}/interest")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public AccountDto applyInterest(@PathVariable String number)
            throws AccountNotFoundException {

        service.applyInterest(number);

        return AccountDto.from(service.getAccount(number));
    }

    // PAGINATION VALIDATION

    private static void validatePagination(int page, int size) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100");
        }
    }

    // SORT PARSER

    private static Sort parseSort(String value) {

        if (value == null || value.isBlank()) {
            return Sort.by(Sort.Direction.ASC, "accountNumber");
        }

        String[] parts = value.split(",");

        if (parts.length == 2) {
            return Sort.by(
                    Sort.Direction.fromString(parts[1].trim()),
                    parts[0].trim());
        }

        return Sort.by(Sort.Direction.ASC, parts[0].trim());
    }
}
