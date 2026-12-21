# Final Entity Relationship Model

## 1. Overview

The Banking Application uses a relational database consisting of three primary entities: CUSTOMER, ACCOUNT and TRANSACTION.

The database maintains customer information, account details and transaction records while ensuring referential integrity through primary and foreign keys.

## 2. Entity Relationship Diagram

```mermaid
erDiagram
    CUSTOMER ||--o{ ACCOUNT : owns
    ACCOUNT ||--o{ TRANSACTION : records

    CUSTOMER {
        VARCHAR id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR password_hash
        ENUM role
        DATETIME created_at
    }

    ACCOUNT {
        VARCHAR account_number PK
        VARCHAR customer_id FK
        ENUM account_type
        DECIMAL balance
        DECIMAL overdraft_limit
        DATETIME created_at
    }

    TRANSACTION {
        BIGINT id PK
        VARCHAR account_number FK
        ENUM tx_type
        DECIMAL amount
        DECIMAL balance_after
        VARCHAR description
        DATETIME created_at
    }
```

## 3. Entity Descriptions

### 3.1 CUSTOMER

Stores the personal and authentication information of customers.

| Attribute | Description |
|---|---|
| id | Primary key identifying each customer |
| name | Customer's full name |
| email | Unique customer email |
| password_hash | Hashed password for authentication; nullable |
| role | CUSTOMER or ADMIN |
| created_at | Customer registration timestamp |

### 3.2 ACCOUNT

Stores savings and current account information.

| Attribute | Description |
|---|---|
| account_number | Primary key identifying the account |
| customer_id | Foreign key referencing CUSTOMER |
| account_type | SAVINGS or CURRENT |
| balance | Current account balance |
| overdraft_limit | Overdraft limit for current accounts; nullable |
| created_at | Account creation timestamp |

### 3.3 TRANSACTION

Stores the financial activities performed on an account.

| Attribute | Description |
|---|---|
| id | Primary key identifying each transaction |
| account_number | Foreign key referencing ACCOUNT |
| tx_type | Type of transaction |
| amount | Transaction amount |
| balance_after | Account balance after the transaction |
| description | Transaction description |
| created_at | Transaction timestamp |

## 4. Relationships

### CUSTOMER – ACCOUNT

- One customer can own multiple accounts.
- Each account belongs to one customer.
- Relationship: One-to-Many (1:N).

### ACCOUNT – TRANSACTION

- One account can contain multiple transactions.
- Each transaction belongs to one account.
- Relationship: One-to-Many (1:N).

## 5. Database Constraints

- Primary keys uniquely identify records.
- Foreign keys maintain referential integrity.
- Customer email addresses must be unique.
- Customer roles are restricted to CUSTOMER and ADMIN.
- Account types distinguish SAVINGS and CURRENT accounts.
- The overdraft limit is applicable only to current accounts.
- Password hashes are nullable to maintain compatibility with existing console-created customers.

## 6. Database Indexes

The database uses the following indexes to improve query performance:

- `idx_account_type_balance`
- `idx_tx_account_created`
- `idx_tx_type`
- `uq_customer_email`

## 7. Design Notes

The database uses three entities without introducing unnecessary additional tables.

The overdraft limit remains part of the ACCOUNT entity because it is only applicable to current accounts.

The password_hash attribute supports future web authentication while allowing existing customers created through the console application to remain compatible.

The model supports both the existing Java console application and the planned responsive web interface.