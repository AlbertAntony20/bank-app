
package com.example.bank.web;

import java.util.List;
import java.util.Map;

import com.example.bank.Account;
import com.example.bank.BankService;
import com.example.bank.Transaction;
import com.example.bank.service.JpaBankingService;
import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.PageResponse;
import com.example.bank.web.dto.TransactionDto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private static final int MAX_PAGE_SIZE = 100;

    private final BankService bankService;
    private final JpaBankingService jpaBankingService;

    public ReportController(
            BankService bankService,
            JpaBankingService jpaBankingService) {

        this.bankService = bankService;
        this.jpaBankingService = jpaBankingService;
    }

    private Pageable createValidatedPageable(
            int page,
            int size,
            Sort sort) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page index cannot be negative.");
        }

        if (size < 1) {
            throw new IllegalArgumentException(
                    "Page size must be at least 1.");
        }

        if (size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Page size cannot exceed " + MAX_PAGE_SIZE + ".");
        }

        return PageRequest.of(page, size, sort);
    }

    @GetMapping("/high-value")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public PageResponse<AccountDto> getHighValueAccounts(
            @RequestParam(defaultValue = "0") double threshold,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {

        Pageable pageable = createValidatedPageable(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "balance"));

        return PageResponse.from(
                jpaBankingService.getHighValuePaged(
                        threshold,
                        pageable),
                AccountDto::fromEntity);
    }

    @GetMapping("/totals-by-type")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public Map<String, Double> getTotalsByType() {

        return bankService.getTotalBalanceByAccountType().entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        entry -> entry.getKey().name(),
                        Map.Entry::getValue));
    }

    @GetMapping("/deposits-by-type")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public Map<String, Double> getDepositsByType() {

        return bankService.getTotalDepositsByAccountType().entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        entry -> entry.getKey().name(),
                        Map.Entry::getValue));
    }

    @GetMapping("/top-transactions")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public Object getTopTransactions(
            @RequestParam(required = false) Integer n,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {

        // Backward compatibility: ?n=3 returns a flat array.
        if (n != null) {
            List<Transaction> transactions =
                    bankService.getTopTransactions(n);

            return java.util.stream.IntStream.range(
                            0, transactions.size())
                    .mapToObj(index -> TransactionDto.from(
                            transactions.get(index),
                            index + 1))
                    .toList();
        }

        Pageable pageable = createValidatedPageable(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "amount"));

        return PageResponse.from(
                jpaBankingService.getTopTransactionsPage(pageable),
                TransactionDto::fromEntity);
    }

    @GetMapping("/top-customers")
    @PreAuthorize("hasAnyRole('ADMIN','TELLER')")
    public List<String> getTopCustomers(
            @RequestParam(defaultValue = "5") int n) {

        return bankService.getTopCustomersByBalance(n);
    }
}
