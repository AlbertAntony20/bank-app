
package com.example.bank.config;

import com.example.bank.AccountRepository;
import com.example.bank.InMemoryAccountRepository;
import com.example.bank.JdbcAccountRepository;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RepositoryConfig {

    @Bean
    @ConditionalOnProperty(
            name = "bank.repository",
            havingValue = "memory")
    public AccountRepository inMemoryAccountRepository() {
        return new InMemoryAccountRepository();
    }

    @Bean
    @ConditionalOnMissingBean(AccountRepository.class)
    public AccountRepository jdbcAccountRepository() {
        return new JdbcAccountRepository();
    }
}
