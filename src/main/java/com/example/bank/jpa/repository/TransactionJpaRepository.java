package com.example.bank.jpa.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.bank.jpa.entity.TransactionEntity;

public interface TransactionJpaRepository
        extends JpaRepository<TransactionEntity, Long> {

    long countByAccount_AccountNumber(String accountNumber);

    @Query("""
            SELECT t
            FROM TransactionEntity t
            JOIN FETCH t.account
            ORDER BY t.amount DESC, t.id ASC
            """)
    List<TransactionEntity> findTopTransactions(Pageable pageable);

    @Query(
            value = """
                    SELECT t
                    FROM TransactionEntity t
                    JOIN FETCH t.account
                    WHERE t.account.accountNumber = :accountNumber
                    ORDER BY t.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(t)
                    FROM TransactionEntity t
                    WHERE t.account.accountNumber = :accountNumber
                    """)
    Page<TransactionEntity> findByAccountNumberPaged(
            @Param("accountNumber") String accountNumber,
            Pageable pageable);

    @Query(
            value = """
                    SELECT t
                    FROM TransactionEntity t
                    JOIN FETCH t.account
                    ORDER BY t.amount DESC, t.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(t)
                    FROM TransactionEntity t
                    """)
    Page<TransactionEntity> findTopByAmountPaged(Pageable pageable);
}