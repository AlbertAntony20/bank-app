package com.example.bank;
import java.util.*;

public class InMemoryAccountRepository implements AccountRepository {
    private final Map<String, Account> store = new LinkedHashMap<>();

    @Override public void save(Account account) {
        store.put(account.getAccountNumber(), account);
    }

    @Override public Account findByNumber(String accountNumber) throws AccountNotFoundException {
        Account a = store.get(accountNumber);
        if (a == null) throw new AccountNotFoundException(accountNumber);
        return a;
    }

    @Override public List<Account> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override public List<Account> findByCustomer(String customerId) {
        List<Account> result = new ArrayList<>();
        for (Account a : store.values())
            if (a.getCustomer().getId().equals(customerId))
                result.add(a);
        return result;
    }

    @Override public void delete(String accountNumber) {
        store.remove(accountNumber);
    }
}
