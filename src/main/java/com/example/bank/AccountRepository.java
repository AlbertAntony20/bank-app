package com.example.bank;
import java.util.List;

public interface AccountRepository {
    void save(Account account);
    Account findByNumber(String accountNumber) throws AccountNotFoundException;
    List<Account> findAll();
    List<Account> findByCustomer(String customerId);
    void delete(String accountNumber);
}
