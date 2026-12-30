package com.example.bank.service;

import com.example.bank.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankServiceTest {

    @Mock AccountRepository repo;
    @Mock ObjectProvider<JpaBankingService> jpaProvider;

    BankService service;
    Customer alice;

    @BeforeEach
    void setUp() {
        // Force non-JPA fallback path so BankService uses the mocked repository directly.
        lenient().when(jpaProvider.getIfAvailable()).thenReturn(null);
        service = new BankService(repo, jpaProvider);
        alice = new Customer("C1", "Alice", "alice@test.com");
    }

    private Account savings(String num, double bal) {
        return Account.rehydrate(AccountType.SAVINGS, num, alice, bal, 0, List.of());
    }

    private Account current(String num, double bal, double overdraft) {
        return Account.rehydrate(AccountType.CURRENT, num, alice, bal, overdraft, List.of());
    }

    @Test
    void deposit_positiveAmount_increasesBalance() throws Exception {
        Account a = savings("ACC1001", 5000);
        when(repo.findByNumber("ACC1001")).thenReturn(a);

        service.deposit("ACC1001", 500);

        assertEquals(5500.0, a.getBalance(), 0.001);
        verify(repo).save(a);
    }

    @Test
    void withdraw_belowMinBalance_throwsInsufficientFunds() throws Exception {
        Account a = savings("ACC1001", 5000);
        when(repo.findByNumber("ACC1001")).thenReturn(a);

        assertThrows(InsufficientFundsException.class,
                () -> service.withdraw("ACC1001", 4500));
        assertEquals(5000.0, a.getBalance(), 0.001);
        verify(repo, never()).save(any());
    }

    @Test
    void withdraw_withinMinBalance_succeeds() throws Exception {
        Account a = savings("ACC1001", 5000);
        when(repo.findByNumber("ACC1001")).thenReturn(a);

        service.withdraw("ACC1001", 4000);

        assertEquals(1000.0, a.getBalance(), 0.001);
        verify(repo).save(a);
    }

    @Test
    void transfer_betweenAccounts_movesMoneyAtomically() throws Exception {
        Account from = savings("ACC1001", 5000);
        Account to   = savings("ACC1002", 3000);
        when(repo.findByNumber("ACC1001")).thenReturn(from);
        when(repo.findByNumber("ACC1002")).thenReturn(to);

        service.transfer("ACC1001", "ACC1002", 1000);

        assertEquals(4000.0, from.getBalance(), 0.001);
        assertEquals(4000.0, to.getBalance(), 0.001);
        verify(repo).save(from);
        verify(repo).save(to);
    }

    @Test
    void transfer_insufficientFunds_leavesBothBalancesUnchanged() throws Exception {
        Account from = savings("ACC1001", 2000);
        Account to   = savings("ACC1002", 3000);
        when(repo.findByNumber("ACC1001")).thenReturn(from);
        when(repo.findByNumber("ACC1002")).thenReturn(to);

        assertThrows(InsufficientFundsException.class,
                () -> service.transfer("ACC1001", "ACC1002", 1500));
        assertEquals(2000.0, from.getBalance(), 0.001);
        assertEquals(3000.0, to.getBalance(), 0.001);
    }

    @Test
    void openSavings_belowMinimum_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> service.openSavingsAccount(alice, 500));
    }

    @Test
    void openSavings_atMinimum_succeeds() {
        Account a = service.openSavingsAccount(alice, 1000);
        assertNotNull(a);
        verify(repo).save(any(Account.class));
    }

    @Test
    void highValueAccounts_filtersAndSortsDesc() {
        Account a1 = savings("ACC1001", 6000);
        Account a2 = savings("ACC1002", 3000);
        Account a3 = savings("ACC1003", 9000);
        when(repo.findAll()).thenReturn(List.of(a1, a2, a3));

        var result = service.getHighValueAccounts(5000);

        assertEquals(2, result.size());
        assertEquals("ACC1003", result.get(0).getAccountNumber());
        assertEquals("ACC1001", result.get(1).getAccountNumber());
    }

    @Test
    void overdraftCurrentAccount_allowsNegativeBalance() throws Exception {
        Account a = current("ACC1002", 500, 1000);
        when(repo.findByNumber("ACC1002")).thenReturn(a);

        service.withdraw("ACC1002", 1500);

        assertEquals(-1000.0, a.getBalance(), 0.001);
    }

    @Test
    void overdraftCurrentAccount_overLimit_throws() throws Exception {
        Account a = current("ACC1002", 500, 1000);
        when(repo.findByNumber("ACC1002")).thenReturn(a);

        assertThrows(InsufficientFundsException.class,
                () -> service.withdraw("ACC1002", 1501));
    }
}
