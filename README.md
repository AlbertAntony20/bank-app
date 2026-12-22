# Bank Account Management System (BAMS)

A Java-based bank account management application developed using Object-Oriented Programming principles, JDBC, and MySQL.

## Overview

BAMS provides a console-based interface for managing customer bank accounts and financial transactions. It supports savings and current accounts, transaction history, and account summary reports.

The project also includes static HTML and CSS pages for the planned responsive web interface.

## Technology Stack

- **Language:** Java 17
- **Build Tool:** Apache Maven
- **Database:** MySQL
- **Database Connectivity:** JDBC
- **MySQL Driver:** MySQL Connector/J 8.4.0
- **Frontend:** HTML5 and CSS3
- **CI:** GitHub Actions

## Features

### Account Management
- Open savings accounts.
- Open current accounts with configurable overdraft limits.
- View account information.
- List all accounts.

### Banking Operations
- Deposit money.
- Withdraw money.
- Transfer money between accounts.
- Check account balances.
- View transaction statements.
- Apply interest to savings accounts.

### Account Rules
- Savings accounts require a minimum initial deposit of 1,000.
- Savings accounts maintain a minimum balance of 1,000.
- Savings accounts receive 4% interest when interest is applied.
- Current accounts support withdrawals within their configured overdraft limits.

### Reports
- High-value accounts.
- Total balances by account type.
- Deposit totals by account type.
- Top transactions.
- Richest account.
- Accounts grouped by type.
- Top customers by balance.

## Project Structure

```text
bank-app/
├── .github/
│   └── workflows/
│       └── build.yml
├── docs/
│   ├── ER_MODEL.md
│   ├── PROBLEM_STATEMENT.md
│   └── TEAM.md
├── sql/
│   └── schema_v4.sql
├── src/
│   └── main/
│       ├── java/com/example/bank/
│       └── resources/static/
├── .env.example
├── .gitignore
└── pom.xml
```

## Prerequisites

- JDK 17 or later.
- MySQL Server 8.0 or compatible.
- Apache Maven.
- A MySQL database named `bank`.

## Database Configuration

The application connects to MySQL through JDBC.

Configure these environment variables before running the application:

| Variable | Description |
|---|---|
| `BANK_DB_URL` | MySQL JDBC connection URL |
| `BANK_DB_USER` | MySQL username |
| `BANK_DB_PASSWORD` | MySQL password |

Example configuration for Windows PowerShell:

```powershell
$env:BANK_DB_URL = "jdbc:mysql://localhost:3306/bank?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:BANK_DB_USER = "root"
$env:BANK_DB_PASSWORD = "your_mysql_password"
```

Replace the example password with your own MySQL password. Do not commit real credentials to Git.

**Note:** `.env.example` is a configuration template. `DatabaseConfig` reads operating-system environment variables; it does not automatically load a `.env` file.

## Database Schema

The database contains three main entities:

- `customer`
- `account`
- `transaction`

The SQL file `sql/schema_v4.sql` contains a Phase 4 migration. It modifies existing tables by adding authentication and presentation-related columns and an index.

**Important:** This migration assumes that the original database tables already exist. It is not a complete initial database creation script and should not be run against an empty database.

Refer to [ER_MODEL.md](docs/ER_MODEL.md) for the database relationships and structure.

## Build the Project

From the project root, run:

```bash
mvn clean verify
```

This compiles the project and runs the Maven verification lifecycle.

## Run the Application

The current Java application starts through:

```text
com.example.bank.Main
```

In Eclipse:

1. Import or open the Maven project.
2. Configure the required JDK.
3. Set the database environment variables.
4. Open `Main.java`.
5. Run it as a Java Application.

The console menu provides access to the banking operations and reports.

## Continuous Integration

GitHub Actions automatically runs the Maven build when changes are pushed to `main` or a pull request targets `main`.

Workflow file:

```text
.github/workflows/build.yml
```

## Documentation

- [Problem Statement](docs/PROBLEM_STATEMENT.md)
- [Entity Relationship Model](docs/ER_MODEL.md)
- [Team Composition and Roles](docs/TEAM.md)

## Project Status

The Java console application, MySQL JDBC persistence, database documentation, and GitHub Actions Maven build are included in the repository.

Static HTML and CSS files for the responsive web interface are also included. Their presence does not imply that a complete web backend or authentication flow is integrated.