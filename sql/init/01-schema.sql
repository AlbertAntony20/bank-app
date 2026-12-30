-- Base schema for Docker init (Phase 3 tables before schema_v4 / schema_v10 migrations)
USE bank;

CREATE TABLE IF NOT EXISTS customer (
    id VARCHAR(32) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS account (
    account_number VARCHAR(16) NOT NULL,
    customer_id VARCHAR(32) NOT NULL,
    account_type VARCHAR(20) NOT NULL,
    balance DECIMAL(15, 2) NOT NULL,
    overdraft_limit DECIMAL(15, 2) NULL,
    PRIMARY KEY (account_number),
    INDEX idx_account_type_balance (account_type, balance),
    CONSTRAINT fk_account_customer
        FOREIGN KEY (customer_id) REFERENCES customer (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS `transaction` (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_number VARCHAR(16) NOT NULL,
    tx_type VARCHAR(20) NOT NULL,
    amount DECIMAL(15, 2) NOT NULL,
    balance_after DECIMAL(15, 2) NOT NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_tx_account_created (account_number, created_at),
    CONSTRAINT fk_tx_account
        FOREIGN KEY (account_number) REFERENCES account (account_number)
        ON DELETE CASCADE
) ENGINE=InnoDB;
