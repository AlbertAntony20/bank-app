package com.example.bank;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JdbcAccountRepository implements AccountRepository {

    private final Map<String, Account> cache = new HashMap<>();

    public JdbcAccountRepository() {
        syncAccountCounter();
    }

    @Override
    public void save(Account account) {
        try (Connection conn = DatabaseConfig.getConnection()) {

            conn.setAutoCommit(false);

            try {
                upsertCustomer(conn, account.getCustomer());
                upsertAccount(conn, account);
                replaceTransactions(conn, account);

                conn.commit();

                cache.put(account.getAccountNumber(), account);

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {
            throw new RuntimeException(
                "save() failed for " + account.getAccountNumber(), e
            );
        }
    }

    @Override
    public Account findByNumber(String accountNumber)
            throws AccountNotFoundException {

        Account cachedAccount = cache.get(accountNumber);

        if (cachedAccount != null) {
            return cachedAccount;
        }

        String sql = "SELECT a.*, c.name AS c_name, c.email AS c_email " +
                     "FROM account a " +
                     "JOIN customer c ON c.id = a.customer_id " +
                     "WHERE a.account_number = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, accountNumber);

            try (ResultSet rs = stmt.executeQuery()) {

                if (!rs.next()) {
                    throw new AccountNotFoundException(accountNumber);
                }

                Account account = mapRow(conn, rs);

                cache.put(accountNumber, account);

                return account;
            }

        } catch (SQLException e) {
            throw new RuntimeException("findByNumber() failed", e);
        }
    }

    @Override
    public List<Account> findAll() {

        List<Account> accounts = new ArrayList<>();

        String sql = "SELECT a.*, c.name AS c_name, c.email AS c_email " +
                     "FROM account a " +
                     "JOIN customer c ON c.id = a.customer_id";

        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {

                Account account = mapRow(conn, rs);

                cache.put(account.getAccountNumber(), account);
                accounts.add(account);
            }

            return accounts;

        } catch (SQLException e) {

            System.err.println("Database error in findAll():");
            e.printStackTrace();

            throw new RuntimeException("findAll() failed", e);
        }
    }

    @Override
    public List<Account> findByCustomer(String customerId) {

        List<Account> accounts = new ArrayList<>();

        String sql = "SELECT a.*, c.name AS c_name, c.email AS c_email " +
                     "FROM account a " +
                     "JOIN customer c ON c.id = a.customer_id " +
                     "WHERE a.customer_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, customerId);

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    Account account = mapRow(conn, rs);

                    cache.put(account.getAccountNumber(), account);
                    accounts.add(account);
                }
            }

            return accounts;

        } catch (SQLException e) {
            throw new RuntimeException("findByCustomer() failed", e);
        }
    }

    @Override
    public void delete(String accountNumber) {

        String sql = "DELETE FROM account WHERE account_number = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, accountNumber);
            stmt.executeUpdate();

            cache.remove(accountNumber);

        } catch (SQLException e) {
            throw new RuntimeException("delete() failed", e);
        }
    }

    private Account mapRow(Connection conn, ResultSet rs)
            throws SQLException {

        String accountNumber = rs.getString("account_number");
        String customerId = rs.getString("customer_id");

        Customer customer = new Customer(
            customerId,
            rs.getString("c_name"),
            rs.getString("c_email")
        );

        AccountType accountType =
            AccountType.valueOf(rs.getString("account_type"));

        double balance = rs.getDouble("balance");

        double overdraftLimit =
            rs.getObject("overdraft_limit") == null
                ? 0.0
                : rs.getDouble("overdraft_limit");

        List<Transaction> transactions =
            loadTransactions(conn, accountNumber);

        return Account.rehydrate(
            accountType,
            accountNumber,
            customer,
            balance,
            overdraftLimit,
            transactions
        );
    }

    private List<Transaction> loadTransactions(
            Connection conn, String accountNumber)
            throws SQLException {

        List<Transaction> transactions = new ArrayList<>();

        String sql = "SELECT tx_type, amount, balance_after, " +
                     "description, created_at " +
                     "FROM transaction " +
                     "WHERE account_number = ? " +
                     "ORDER BY id";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, accountNumber);

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    Timestamp timestamp =
                        rs.getTimestamp("created_at");

                    transactions.add(
                        new Transaction(
                            accountNumber,
                            TransactionType.valueOf(
                                rs.getString("tx_type")
                            ),
                            rs.getDouble("amount"),
                            rs.getDouble("balance_after"),
                            rs.getString("description"),
                            timestamp.toLocalDateTime()
                        )
                    );
                }
            }
        }

        return transactions;
    }

    private void upsertCustomer(Connection conn, Customer customer)
            throws SQLException {

        String sql = "INSERT INTO customer (id, name, email) " +
                     "VALUES (?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE " +
                     "name = VALUES(name), " +
                     "email = VALUES(email)";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, customer.getId());
            stmt.setString(2, customer.getName());
            stmt.setString(3, customer.getEmail());

            stmt.executeUpdate();
        }
    }

    private void upsertAccount(Connection conn, Account account)
            throws SQLException {

        double overdraftLimit = 0.0;

        if (account instanceof CurrentAccount currentAccount) {
            overdraftLimit = currentAccount.getOverdraftLimit();
        }

        Double limit =
            account.getType() == AccountType.CURRENT
                ? overdraftLimit
                : null;

        String sql = "INSERT INTO account " +
                     "(account_number, customer_id, account_type, " +
                     "balance, overdraft_limit) " +
                     "VALUES (?, ?, ?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE " +
                     "customer_id = VALUES(customer_id), " +
                     "account_type = VALUES(account_type), " +
                     "balance = VALUES(balance), " +
                     "overdraft_limit = VALUES(overdraft_limit)";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, account.getAccountNumber());
            stmt.setString(2, account.getCustomer().getId());
            stmt.setString(3, account.getType().name());
            stmt.setDouble(4, account.getBalance());

            if (limit == null) {
                stmt.setNull(5, Types.DECIMAL);
            } else {
                stmt.setDouble(5, limit);
            }

            stmt.executeUpdate();
        }
    }

    private void replaceTransactions(Connection conn, Account account)
            throws SQLException {

        String deleteSql =
            "DELETE FROM transaction WHERE account_number = ?";

        try (PreparedStatement stmt = conn.prepareStatement(deleteSql)) {

            stmt.setString(1, account.getAccountNumber());
            stmt.executeUpdate();
        }

        String insertSql = "INSERT INTO transaction " +
                           "(account_number, tx_type, amount, " +
                           "balance_after, description, created_at) " +
                           "VALUES (?, ?, ?, ?, ?, ?)";

        try (PreparedStatement stmt = conn.prepareStatement(insertSql)) {

            for (Transaction transaction : account.getTransactions()) {

                stmt.setString(1, account.getAccountNumber());
                stmt.setString(2, transaction.getType().name());
                stmt.setDouble(3, transaction.getAmount());
                stmt.setDouble(4, transaction.getBalanceAfter());
                stmt.setString(5, transaction.getDescription());

                stmt.setTimestamp(
                    6,
                    Timestamp.valueOf(transaction.getTimestamp())
                );

                stmt.addBatch();
            }

            stmt.executeBatch();
        }
    }

    private void syncAccountCounter() {

        String sql = "SELECT account_number FROM account";

        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                Account.syncCounterFrom(rs.getString(1));
            }

        } catch (SQLException e) {

            System.err.println(
                "Warning: could not sync account counter — "
                + e.getMessage()
            );
        }
    }
}
