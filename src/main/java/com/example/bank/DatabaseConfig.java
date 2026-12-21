package com.example.bank;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConfig {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/bank?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";

    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    public static String url() {
        return env("BANK_DB_URL", DEFAULT_URL);
    }

    public static String user() {
        return env("BANK_DB_USER", DEFAULT_USER);
    }

    public static String pass() {
        return env("BANK_DB_PASSWORD", DEFAULT_PASSWORD);
    }

    private static String env(String key, String def) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? def : v;
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url(), user(), pass());
    }
}