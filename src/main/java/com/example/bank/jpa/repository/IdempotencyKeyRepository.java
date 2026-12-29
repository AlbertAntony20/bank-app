package com.example.bank.jpa.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.bank.jpa.entity.IdempotencyKeyEntity;

public interface IdempotencyKeyRepository
        extends JpaRepository<IdempotencyKeyEntity, String> {

    Optional<IdempotencyKeyEntity> findByKeyValue(String keyValue);
}