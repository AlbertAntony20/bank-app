-- Phase 10 delta
USE bank;

CREATE TABLE IF NOT EXISTS idempotency_key (
    key_value VARCHAR(64) NOT NULL,
    endpoint VARCHAR(128) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_json TEXT NOT NULL,
    created_at DATETIME NOT NULL,
    expires_at DATETIME NOT NULL,
    PRIMARY KEY (key_value),
    INDEX idx_idem_expires (expires_at)
) ENGINE=InnoDB;

-- Run this ALTER statement only once.
ALTER TABLE account
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
