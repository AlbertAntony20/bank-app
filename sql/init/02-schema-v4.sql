USE bank;

-- Phase 4 database migration (updated with TELLER role for Phase 11 RBAC)
-- Adds authentication and presentation-layer metadata.
-- Existing records are preserved.

-- 1. Extend customer table
ALTER TABLE customer
    ADD COLUMN password_hash VARCHAR(255) NULL
        COMMENT 'BCrypt; NULL for console-only rows (back-compat)',
    ADD COLUMN role ENUM('CUSTOMER', 'TELLER', 'ADMIN')
        NOT NULL DEFAULT 'CUSTOMER',
    ADD COLUMN created_at DATETIME
        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD CONSTRAINT uq_customer_email UNIQUE (email);

-- 2. Extend account table
ALTER TABLE account
    ADD COLUMN created_at DATETIME
        NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- 3. Add transaction type index
CREATE INDEX idx_tx_type
    ON `transaction` (tx_type);
