package com.example.bank.jpa.spec;

import java.math.BigDecimal;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.jpa.entity.CurrentAccountEntity;
import com.example.bank.jpa.entity.SavingsAccountEntity;

import jakarta.persistence.criteria.Predicate;

public final class AccountSpecs {

    private AccountSpecs() {
    }

    public static Specification<AccountEntity> filter(
            String type,
            String customerId,
            BigDecimal minBalance,
            String search) {

        return (root, query, criteriaBuilder) -> {
            Predicate predicate = criteriaBuilder.conjunction();

            if (type != null && !type.isBlank()) {
                String normalizedType = type.trim().toUpperCase(Locale.ROOT);

                if ("SAVINGS".equals(normalizedType)) {
                    predicate = criteriaBuilder.and(
                            predicate,
                            criteriaBuilder.equal(
                                    root.type(),
                                    SavingsAccountEntity.class));
                } else if ("CURRENT".equals(normalizedType)) {
                    predicate = criteriaBuilder.and(
                            predicate,
                            criteriaBuilder.equal(
                                    root.type(),
                                    CurrentAccountEntity.class));
                } else {
                    throw new IllegalArgumentException(
                            "Account type must be SAVINGS or CURRENT");
                }
            }

            if (customerId != null && !customerId.isBlank()) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(
                                root.get("customer").get("id"),
                                customerId.trim()));
            }

            if (minBalance != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.greaterThanOrEqualTo(
                                root.get("balance"),
                                minBalance));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";

                Predicate accountNumberMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("accountNumber")),
                        pattern);

                Predicate customerNameMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("customer").get("name")),
                        pattern);

                Predicate customerEmailMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("customer").get("email")),
                        pattern);

                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.or(
                                accountNumberMatch,
                                customerNameMatch,
                                customerEmailMatch));
            }

            return predicate;
        };
    }
}
