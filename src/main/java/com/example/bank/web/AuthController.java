package com.example.bank.web;

import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
import com.example.bank.jpa.repository.UserJpaRepository;
import com.example.bank.security.JwtService;
import com.example.bank.web.dto.auth.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserJpaRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserJpaRepository users,
                          PasswordEncoder encoder,
                          JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        if (users.findByEmail(req.email()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        UserEntity u = new UserEntity();
        u.setId(req.id());
        u.setName(req.name());
        u.setEmail(req.email());
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRole(UserRole.CUSTOMER);   // new self-registrations are CUSTOMER
        users.save(u);

        String token = jwt.issue(u.getEmail(), u.getRole().name());
        return ResponseEntity.status(HttpStatus.CREATED).body(
                new AuthResponse(token, new CustomerDto(
                        u.getId(), u.getName(), u.getEmail(), u.getRole().name())));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        UserEntity u = users.findByEmail(req.email()).orElse(null);
        if (u == null || u.getPasswordHash() == null
                || !encoder.matches(req.password(), u.getPasswordHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String token = jwt.issue(u.getEmail(), u.getRole().name());
        return ResponseEntity.ok(new AuthResponse(token, new CustomerDto(
                u.getId(), u.getName(), u.getEmail(), u.getRole().name())));
    }
}
