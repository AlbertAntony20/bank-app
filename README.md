# Banking Application — Java OOP & Spring Boot

A Java-based banking application developed using Object-Oriented Programming principles, Spring Boot, REST APIs and MySQL.

**Current Phase:** Phase 8 — First Spring Boot Service  
**Latest Release:** `v0.8.0`  
**Backend:** Spring Boot 3.3.5  
**Database:** MySQL 8  
**Build Tool:** Maven

---

## 1. Project Overview

This project began as a Java console-based banking application and progressively evolved into a layered banking application with a web frontend and REST API.

The application supports banking operations such as:

- Opening savings and current accounts.
- Depositing and withdrawing money.
- Transferring money between accounts.
- Checking account balances.
- Viewing transaction statements.
- Calculating savings account interest.
- Generating banking reports.

Phase 8 introduces Spring Boot to expose the existing banking functionality through REST APIs while preserving the original Java console application.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming Language | Java |
| Backend Framework | Spring Boot 3.3.5 |
| Build Tool | Apache Maven |
| API Architecture | REST |
| Data Format | JSON |
| Database | MySQL 8 |
| Database Connectivity | JDBC |
| Frontend | HTML, CSS, JavaScript |
| Monitoring | Spring Boot Actuator |
| Validation | Jakarta Bean Validation |
| Version Control | Git and GitHub |

## 3. Architecture

The application follows a layered architecture.

```text
Frontend (HTML, CSS, JavaScript)
              |
              | HTTP / JSON
              v
     Spring Boot REST API
              |
       Controller Layer
              |
         BankService
              |
       Domain / Model Layer
              |
       AccountRepository
              |
       +------+------+
       |             |
       v             v
 In-Memory         JDBC
 Repository     Repository
                     |
                     v
                  MySQL
```

### Main architectural layers

**Presentation Layer**
- HTML, CSS and JavaScript frontend.
- Communicates with the backend through HTTP requests.

**Controller Layer**
- Handles incoming REST requests.
- Returns JSON responses.

**Service Layer**
- Contains banking operations and business logic.
- Uses the existing banking domain classes.

**Domain Layer**
- Account
- SavingsAccount
- CurrentAccount
- Customer
- Transaction
- AccountType
- TransactionType

**Repository Layer**
- `AccountRepository`
- `InMemoryAccountRepository`
- `JdbcAccountRepository`

**Database Layer**
- MySQL database named `bank`.
- Stores customers, accounts and transactions.

## 4. Project Structure

```text
bank-app/
│
├── src/
│   ├── main/
│   │   ├── java/com/example/bank/
│   │   │   ├── Account.java
│   │   │   ├── AccountRepository.java
│   │   │   ├── AccountType.java
│   │   │   ├── BankApplication.java
│   │   │   ├── BankService.java
│   │   │   ├── BankUI.java
│   │   │   ├── CurrentAccount.java
│   │   │   ├── Customer.java
│   │   │   ├── DatabaseConfig.java
│   │   │   ├── InMemoryAccountRepository.java
│   │   │   ├── JdbcAccountRepository.java
│   │   │   ├── Main.java
│   │   │   ├── SavingsAccount.java
│   │   │   ├── Transaction.java
│   │   │   │
│   │   │   ├── config/
│   │   │   │   ├── DatabaseHealthIndicator.java
│   │   │   │   ├── RepositoryConfig.java
│   │   │   │   └── WebConfig.java
│   │   │   │
│   │   │   └── web/
│   │   │       ├── AccountController.java
│   │   │       ├── GlobalExceptionHandler.java
│   │   │       ├── HealthController.java
│   │   │       ├── ReportController.java
│   │   │       ├── TransactionController.java
│   │   │       └── dto/
│   │   │
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── application-dev.properties
│   │       ├── application-prod.properties
│   │       ├── application-test.properties
│   │       └── static/
│   │
│   └── test/
│
├── sql/
├── docs/
├── pom.xml
└── README.md
```

## 5. Features

### Account Management
- Create savings accounts.
- Create current accounts.
- Retrieve account details.
- Retrieve all accounts.

### Transactions
- Deposit money.
- Withdraw money.
- Transfer money between accounts.
- View account transaction history.

### Banking Operations
- Check account balances.
- Apply savings account interest.
- Enforce minimum balance requirements.
- Support current account overdraft limits.

### Reports
- High-value accounts.
- Total balances grouped by account type.
- Deposits grouped by account type.
- Top transactions.
- Top customers by balance.

### Backend Features
- REST API endpoints.
- Request validation.
- Centralized exception handling.
- Database health monitoring.
- Spring profiles.
- CORS configuration.

## 6. REST API Endpoints

Base URL:

```text
http://localhost:8080
```

### Health

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/health` | Application health |
| GET | `/actuator/health` | Spring Boot health |

### Accounts

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/accounts` | Retrieve all accounts |
| GET | `/api/accounts/{number}` | Retrieve account details |
| GET | `/api/accounts/{number}/transactions` | Retrieve transactions |
| POST | `/api/accounts` | Create an account |
| POST | `/api/accounts/{number}/interest` | Apply savings interest |

### Transactions

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/transactions/deposit` | Deposit money |
| POST | `/api/transactions/withdraw` | Withdraw money |
| POST | `/api/transactions/transfer` | Transfer money |

### Reports

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/reports/high-value?threshold=5000` | High-value accounts |
| GET | `/api/reports/totals-by-type` | Balance totals by account type |
| GET | `/api/reports/deposits-by-type` | Deposit totals by account type |
| GET | `/api/reports/top-transactions?n=5` | Top transactions |
| GET | `/api/reports/top-customers?n=5` | Top customers |

## 7. Database Configuration

The application uses MySQL 8.

Database name:

```sql
bank
```

Configure the following environment variables:

```text
BANK_DB_URL=jdbc:mysql://localhost:3306/bank
BANK_DB_USER=root
BANK_DB_PASSWORD=your_mysql_password
```

The database configuration reads these environment variables through `DatabaseConfig`.

Do not commit actual database passwords or other credentials to GitHub.

## 8. Spring Boot Profiles

The application supports three profiles.

| Profile | Repository | Purpose |
|---|---|---|
| dev | In-memory | Development |
| prod | JDBC / MySQL | Persistent database operation |
| test | In-memory | Testing configuration |

### Development mode

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

### Production mode

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=prod"
```

### Test mode

The test profile is configured through:

```properties
spring.profiles.active=test
```

## 9. Running the Application

### Prerequisites

- Java Development Kit.
- Apache Maven.
- MySQL Server 8.
- Git.

### Clone the repository

```powershell
git clone https://github.com/AlbertAntony20/bank-app.git
```

Navigate into the project:

```powershell
cd bank-app
```

### Build the project

```powershell
mvn clean compile
```

### Run the Spring Boot application

Ensure MySQL is running and database environment variables are configured.

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=prod"
```

Open the frontend:

```text
http://localhost:8080/index.html
```

### Run the original Java console application

```powershell
mvn exec:java
```

The console application remains available independently of the Spring Boot REST API.

## 10. Frontend API Modes

The frontend supports two API modes.

| Mode | Description |
|---|---|
| `mock` | Uses frontend mock data |
| `live` | Communicates with the Spring Boot REST API |

To enable live mode, open the browser developer console and execute:

```javascript
localStorage.setItem("API_MODE", "live");
location.reload();
```

To switch back to mock mode:

```javascript
localStorage.setItem("API_MODE", "mock");
location.reload();
```

Live mode retrieves banking data through the backend API. When the production profile is active, the backend uses MySQL through JDBC.

## 11. Exception Handling

The application provides centralized exception handling.

| Error | HTTP Status |
|---|---:|
| Account not found | 404 |
| Insufficient funds | 422 |
| Invalid amount | 400 |
| Request validation failure | 400 |

Errors are returned using a structured JSON response.

## 12. Testing and Verification

Phase 8 verification included:

- Maven compilation.
- Maven test lifecycle execution.
- Maven package generation.
- Spring Boot application startup.
- REST API endpoint testing.
- Account creation and retrieval.
- Deposit and withdrawal operations.
- Insufficient funds validation.
- Transaction history retrieval.
- Banking reports.
- Savings interest calculation.
- MySQL connectivity.
- Original console application execution.
- Executable JAR startup.

**Note:** The Maven test lifecycle completed successfully, but a comprehensive automated unit-test suite has not yet been established.

## 13. Current Limitations

The following features are planned for later phases:

| Feature | Planned Phase |
|---|---|
| JPA and Hibernate integration | Phase 9 |
| Advanced transaction safety and pagination | Phase 10 |
| Spring Security and JWT authentication | Phase 11 |
| Containerization and deployment | Phase 12 |

The backend does not yet implement real user authentication. The Alice demo credentials belong to the frontend mock login flow and are not backend authentication credentials.

## 14. Development Roadmap

| Phase | Description | Status |
|---|---|---|
| Phase 1 | Core Java OOP Banking System | Completed |
| Phase 2 | Banking Reports and Analytics | Completed |
| Phase 3 | JDBC and MySQL Integration | Completed |
| Phase 4 | Database Schema Enhancements | Completed |
| Phase 5 | Interactive Frontend | Completed |
| Phase 6 | Modular Component UI | Completed |
| Phase 7 | Frontend Routing and Guards | Completed |
| Phase 8 | First Spring Boot Service | Completed |
| Phase 9 | JPA Entities, Repositories and Mapper | Upcoming |
| Phase 10 | Advanced Transaction Reliability | Planned |
| Phase 11 | Authentication and Authorization | Planned |
| Phase 12 | Containerization and Deployment | Planned |

## 15. Version History

| Version | Description |
|---|---|
| `v0.6.0` | Modular Component UI |
| `v0.7.0` | Frontend Router and Guards |
| `v0.8.0` | First Spring Boot Service |

Latest release: `v0.8.0`

## 16. Repository

GitHub:

https://github.com/AlbertAntony20/bank-app

---

**Current Milestone:** Phase 8 completed and merged into the `main` branch. Phase 9 introduces Spring Data JPA and Hibernate while preserving the existing REST API contract and Java domain model.
