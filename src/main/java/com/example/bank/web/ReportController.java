
package com.example.bank.web;

import java.util.List;
import java.util.Map;

import com.example.bank.Account;
import com.example.bank.BankService;
import com.example.bank.Transaction;

import com.example.bank.web.dto.AccountDto;
import com.example.bank.web.dto.TransactionDto;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final BankService bankService;

    public ReportController(BankService bankService) {
        this.bankService = bankService;
    }

    @GetMapping("/high-value")
    public List<AccountDto> getHighValueAccounts(
            @RequestParam(defaultValue = "0") double threshold) {

        return bankService.getHighValueAccounts(threshold).stream()
                .map(AccountDto::from)
                .toList();
    }

    @GetMapping("/totals-by-type")
    public Map<String, Double> getTotalsByType() {

        return bankService.getTotalBalanceByAccountType().entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        entry -> entry.getKey().name(),
                        Map.Entry::getValue));
    }

    @GetMapping("/deposits-by-type")
    public Map<String, Double> getDepositsByType() {

        return bankService.getTotalDepositsByAccountType().entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                        entry -> entry.getKey().name(),
                        Map.Entry::getValue));
    }

    @GetMapping("/top-transactions")
    public List<TransactionDto> getTopTransactions(
            @RequestParam(defaultValue = "5") int n) {

        List<Transaction> transactions =
                bankService.getTopTransactions(n);

        return java.util.stream.IntStream.range(0, transactions.size())
                .mapToObj(index -> TransactionDto.from(
                        transactions.get(index),
                        index + 1))
                .toList();
    }

    @GetMapping("/top-customers")
    public List<String> getTopCustomers(
            @RequestParam(defaultValue = "5") int n) {

        return bankService.getTopCustomersByBalance(n);
    }
}
