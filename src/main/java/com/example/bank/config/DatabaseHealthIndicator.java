
package com.example.bank.config;

import java.sql.Connection;
import java.sql.SQLException;

import com.example.bank.DatabaseConfig;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class DatabaseHealthIndicator implements HealthIndicator {

    @Value("${bank.repository:jdbc}")
    private String repositoryMode;

    @Override
    public Health health() {

        if ("memory".equalsIgnoreCase(repositoryMode)) {
            return Health.up()
                    .withDetail("repository", "in-memory")
                    .withDetail("database", "not required")
                    .build();
        }

        try (Connection connection = DatabaseConfig.getConnection()) {

            if (connection.isValid(2)) {
                return Health.up()
                        .withDetail("repository", "jdbc")
                        .withDetail("database", "connected")
                        .build();
            }

            return Health.down()
                    .withDetail("repository", "jdbc")
                    .withDetail("database", "connection is invalid")
                    .build();

        } catch (SQLException exception) {

            return Health.down()
                    .withDetail("repository", "jdbc")
                    .withDetail("database", "connection failed")
                    .withDetail("error", exception.getMessage())
                    .build();
        }
    }
}
