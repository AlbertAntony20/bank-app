package com.example.bank.config;

import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
import com.example.bank.jpa.repository.UserJpaRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Phase 11: seeds three lab users at first boot in dev/test/default profiles.
 * Never runs in prod (production accounts are created by ops/registration).
 */
@Configuration
@Profile({"dev", "test", "default"})
public class DevSeedRunner {

    @Bean
    CommandLineRunner seedUsers(UserJpaRepository users, PasswordEncoder encoder) {
        return args -> {
            seed(users, encoder, "U001", "Admin User",    "admin@bank.local",  "admin123",  UserRole.ADMIN);
            seed(users, encoder, "U002", "Teller One",    "teller@bank.local", "teller123", UserRole.TELLER);
            seed(users, encoder, "C001", "Alice Johnson", "alice@mail.com",    "alice123",  UserRole.CUSTOMER);
        };
    }

    private void seed(UserJpaRepository users, PasswordEncoder encoder,
                      String id, String name, String email, String pw, UserRole role) {
        if (users.findByEmail(email).isPresent()) return;
        UserEntity u = new UserEntity();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(pw));
        u.setRole(role);
        users.save(u);
    }
}
