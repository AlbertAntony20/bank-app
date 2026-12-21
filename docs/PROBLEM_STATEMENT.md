# Problem Statement

## 1. Project Title

**Bank Account Management System (BAMS)**

## 2. Problem Statement

Bank Account Management System (BAMS) is a role-based banking application designed for a single-branch retail bank.

Customers can sign in, open savings and current accounts, deposit, withdraw, transfer between accounts, view statements, and generate summary reports.

The system enforces banking rules, including minimum balance requirements for savings accounts, overdraft limits for current accounts, and atomic transfers.

All application data is persisted in a normalized MySQL database.

The system provides two clients that share the same domain layer:

- Existing Java console client (Phases 1–3).
- New responsive web client (Phase 4).

## 3. Project Objectives

- Manage customer and account information.
- Support savings and current accounts.
- Perform banking transactions securely.
- Maintain transaction history and account statements.
- Generate summary reports.
- Provide email and password authentication for the web client.
- Provide a responsive user interface.
- Maintain a shared MySQL database for both clients.

## 4. Project Scope

### 4.1 In Scope

1. **Account Management**
   - Open savings accounts with a minimum balance of $1,000.
   - Apply 4% interest to savings accounts.
   - Open current accounts with configurable overdraft limits.

2. **Transactions**
   - Deposit.
   - Withdraw.
   - Transfer between accounts atomically.
   - Apply interest to savings accounts.

3. **Transaction History**
   - View transaction history.
   - Generate per-account statements.

4. **Reports**
   - High-value accounts.
   - Totals by account type.
   - Top transactions.
   - Top customers.

5. **Authentication**
   - Email and password authentication for the web client.

6. **Responsive Web Interface**
   - Sign-in page.
   - Dashboard.
   - Account details.
   - Transfer form.
   - Reports.

7. **Database**
   - Use a single MySQL schema shared by the console and web clients.

### 4.2 Out of Scope

- Multi-branch or multi-tenant banking.
- Loans, cards, and cheque books.
- KYC and AML functionality.
- Real payment rails such as SWIFT, ACH, and UPI.
- Native mobile applications for iOS and Android.
- Admin back-office functionality beyond read-only reports.

## 5. Technology Stack

- **Programming Language:** Java
- **Database:** MySQL
- **Frontend:** HTML and CSS
- **Database Connectivity:** JDBC
- **Interface:** Java Console and Responsive Web Pages

## 6. Expected Outcome

The completed system will provide a banking application with a shared Java domain layer and MySQL database, supporting both the existing console interface and the responsive web interface.

## 7. Responsive Behavior Matrix

| Page | Mobile (<640px) | Tablet (640–959px) | Desktop (≥960px) |
|---|---|---|---|
| `index.html` | Single column, brand hidden, form centered | Same as mobile | Split layout — brand left, form right |
| `dashboard.html` | KPI cards and accounts stacked; tables become labelled cards | KPI cards and accounts in two columns; table intact | KPI cards in four columns; accounts in three columns; full table |
| `account.html` | Summary in one column; filters wrap; transactions become cards | Summary in two columns; table intact | Summary in three columns; full table |
| `transfer.html` | Form first, summary below | Form and summary side by side | Form and summary side by side |
| `reports.html` | Charts stacked; tables become cards | Charts in two columns; tables intact | Charts in two columns; tables intact |