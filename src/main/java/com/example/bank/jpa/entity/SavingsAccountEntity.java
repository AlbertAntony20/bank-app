package com.example.bank.jpa.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("SAVINGS")
public class SavingsAccountEntity extends AccountEntity {

    public SavingsAccountEntity() {
        super();
    }
}
