package com.example.bank.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.bank.jpa.entity.IdempotencyKeyEntity;
import com.example.bank.jpa.repository.IdempotencyKeyRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class IdempotencyService {

    private static final int KEY_LENGTH = 64;
    private static final int EXPIRY_HOURS = 24;

    private final IdempotencyKeyRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(
            IdempotencyKeyRepository repository,
            ObjectMapper objectMapper) {

        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public String createRequestHash(
            String endpoint,
            Object request) {

        try {
            String requestJson = objectMapper.writeValueAsString(request);
            String value = endpoint + ":" + requestJson;

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (JsonProcessingException
                | NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "Could not generate idempotency request hash",
                    exception);
        }
    }

    @Transactional(readOnly = true)
    public <T> Optional<T> findResponse(
            String key,
            String endpoint,
            String requestHash,
            Class<T> responseType) {

        validateKey(key);

        Optional<IdempotencyKeyEntity> existing =
                repository.findByKeyValue(key);

        if (existing.isEmpty()) {
            return Optional.empty();
        }

        IdempotencyKeyEntity entity = existing.get();

        if (entity.getExpiresAt().isBefore(LocalDateTime.now())) {
            return Optional.empty();
        }

        if (!entity.getEndpoint().equals(endpoint)
                || !entity.getRequestHash().equals(requestHash)) {

            throw new IllegalArgumentException(
                    "Idempotency key was already used with a different request");
        }

        try {
            return Optional.of(
                    objectMapper.readValue(
                            entity.getResponseJson(),
                            responseType));

        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Could not read stored idempotency response",
                    exception);
        }
    }

    @Transactional
    public void saveResponse(
            String key,
            String endpoint,
            String requestHash,
            Object response) {

        validateKey(key);

        try {
            String responseJson =
                    objectMapper.writeValueAsString(response);

            LocalDateTime now = LocalDateTime.now();

            IdempotencyKeyEntity entity =
                    new IdempotencyKeyEntity(
                            key,
                            endpoint,
                            requestHash,
                            responseJson,
                            now,
                            now.plusHours(EXPIRY_HOURS));

            repository.saveAndFlush(entity);

        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Could not store idempotency response",
                    exception);
        }
    }

    private void validateKey(String key) {

        if (key == null || key.isBlank()
                || key.length() > KEY_LENGTH) {

            throw new IllegalArgumentException(
                    "Idempotency-Key must contain 1 to 64 characters");
        }
    }
}