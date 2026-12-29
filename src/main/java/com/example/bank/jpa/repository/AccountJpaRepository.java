
package com.example.bank.jpa.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.bank.jpa.entity.AccountEntity;

public interface AccountJpaRepository
        extends JpaRepository<AccountEntity, String>,
                JpaSpecificationExecutor<AccountEntity> {

    @Override
    @EntityGraph(attributePaths = {"customer"})
    Page<AccountEntity> findAll(
            Specification<AccountEntity> specification,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT a
            FROM AccountEntity a
            LEFT JOIN FETCH a.customer
            LEFT JOIN FETCH a.transactions
            WHERE a.accountNumber = :accountNumber
            """)
    Optional<AccountEntity> findWithDetailsByAccountNumber(
            @Param("accountNumber") String accountNumber);

    @Query("""
            SELECT DISTINCT a
            FROM AccountEntity a
            LEFT JOIN FETCH a.customer
            LEFT JOIN FETCH a.transactions
            """)
    List<AccountEntity> findAllWithDetails();

    @Query("""
            SELECT DISTINCT a
            FROM AccountEntity a
            LEFT JOIN FETCH a.customer
            LEFT JOIN FETCH a.transactions
            WHERE a.customer.id = :customerId
            """)
    List<AccountEntity> findByCustomerIdWithDetails(
            @Param("customerId") String customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM AccountEntity a
            WHERE a.accountNumber = :accountNumber
            """)
    Optional<AccountEntity> findWithLockByAccountNumber(
            @Param("accountNumber") String accountNumber);
}
