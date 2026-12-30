# API Reference — OOP Bank

Base path: `/api/v1`. All endpoints except health and auth require
`Authorization: Bearer <jwt>` (JWT from `/api/v1/auth/login` or `/api/v1/auth/register`).

## Common shapes

**Error payload** (every handled 4xx/5xx response):

```json
{ "code": "ACCOUNT_NOT_FOUND", "message": "Account not found: ACC9999", "field": "accountNumber" }
```

**Paged response envelope:**

```json
{
  "content": [ ... ],
  "page": 0,
  "size": 20,
  "totalElements": 42,
  "totalPages": 3,
  "first": true,
  "last": false
}
```

**Error codes:**

| Code | HTTP | Meaning |
|---|---|---|
| `ACCOUNT_NOT_FOUND` | 404 | Account does not exist |
| `INSUFFICIENT_FUNDS` | 422 | Min-balance or overdraft rule violated |
| `INVALID_AMOUNT` | 400 | Bad numeric input |
| `VALIDATION_ERROR` | 400 | Field validation or business rule check failed |
| `UNAUTHORIZED` | 401 | Missing/invalid/expired token or bad credentials |
| `FORBIDDEN` | 403 | Role not allowed on this endpoint |
| `DUPLICATE_ENTRY` | 409 | Unique constraint violation |
| `CONCURRENT_MODIFICATION` | 409 | Optimistic lock conflict |
| `NETWORK_ERROR` | — | Client-side fetch failure |

---

## Auth

### `POST /api/v1/auth/register`

Create a new `CUSTOMER` account. Returns JWT + customer object.

Request:

```json
{ "id": "C999", "name": "Jane", "email": "jane@test.com", "password": "password123" }
```

Response `201`:

```json
{ "token": "eyJ...", "customer": { "id": "C999", "name": "Jane", "email": "jane@test.com", "role": "CUSTOMER" } }
```

Errors: `409` if email exists, `400` if validation fails.

### `POST /api/v1/auth/login`

Request: `{ "email": "...", "password": "..." }`

Response `200`: same shape as register. `401` if wrong credentials.

---

## Accounts

### `GET /api/v1/accounts`

Query params:

| Param | Type | Description |
|---|---|---|
| `page` | int | default `0` |
| `size` | int | `1–100`, default `20` |
| `sort` | string | `field,asc\|desc` — e.g. `balance,desc` |
| `type` | string | `SAVINGS` or `CURRENT` |
| `customerId` | string | Filter by customer |
| `minBalance` | double | Balance >= value |
| `search` | string | Substring match on `accountNumber` |

Response: `PageResponse<AccountDto>`.
**Roles:** `ADMIN`, `TELLER`, `CUSTOMER`.

### `GET /api/v1/accounts/{number}`

Response: `AccountDto`. Errors: `404` if unknown.
**Roles:** `ADMIN`, `TELLER`, `CUSTOMER`.

### `GET /api/v1/accounts/{number}/transactions`

Query: `page`, `size`.
Response: `PageResponse<TransactionDto>` ordered by `id ASC` (chronological).
**Roles:** `ADMIN`, `TELLER`, `CUSTOMER`.

### `POST /api/v1/accounts`

**Roles:** `ADMIN`, `TELLER`.

Request:

```json
{
  "customer": { "id": "C001", "name": "Alice", "email": "alice@mail.com" },
  "accountType": "SAVINGS",
  "initialDeposit": 5000,
  "overdraftLimit": null
}
```

Response `201`: `AccountDto`. Errors:
- `400` if customer does not exist
- `400` if savings deposit < 1000
- `400` if `accountType` not in `{SAVINGS, CURRENT}`

### `PATCH /api/v1/accounts/{number}`

**Roles:** `ADMIN`, `TELLER`. Body: `{ "overdraftLimit": 2000 }`.

Only valid on `CURRENT` accounts. `400` on `SAVINGS`.

### `DELETE /api/v1/accounts/{number}`

**Roles:** `ADMIN` only.

Response: `204`. Errors:
- `400` if balance != 0 (withdraw all funds first)

### `POST /api/v1/accounts/{number}/interest`

**Roles:** `ADMIN`, `TELLER`. Applies 4% annual interest to `SAVINGS` accounts.

Response: `AccountDto`. `400` on `CURRENT`.

---

## Transactions

### `POST /api/v1/transactions/deposit`

**Roles:** `ADMIN`, `TELLER`. Body: `{ "accountNumber": "...", "amount": 100 }`.

Response `200`: `{ "account": AccountDto, "transaction": TransactionDto }`.

### `POST /api/v1/transactions/withdraw`

**Roles:** `ADMIN`, `TELLER`. Same shape.

Response `422 INSUFFICIENT_FUNDS` if the balance would drop below the min (`1000` for `SAVINGS`, `-overdraftLimit` for `CURRENT`).

### `POST /api/v1/transactions/transfer`

**Roles:** all authenticated users. Optional header: `Idempotency-Key: <uuid>`.

Request: `{ "fromAccount": "ACC1001", "toAccount": "ACC1002", "amount": 200 }`.

Response `200`: `{ "from": AccountDto, "to": AccountDto, "txOut": TransactionDto, "txIn": TransactionDto }`.

**Idempotency:** if the same `Idempotency-Key` is re-sent with the same body, the original response is returned with no second debit. Records expire after 24 h.

Errors:
- `422 INSUFFICIENT_FUNDS` — atomic rollback, no changes
- `404 ACCOUNT_NOT_FOUND` — either account missing
- `400 VALIDATION_ERROR` — same-account transfer

---

## Reports

**Roles:** `ADMIN`, `TELLER` for all.

### `GET /api/v1/reports/high-value?threshold=5000&page=0&size=5`

Response: `PageResponse<AccountDto>`, sorted balance `DESC`.

### `GET /api/v1/reports/totals-by-type`

Response: `{ "SAVINGS": 22000.0, "CURRENT": 12500.0 }`.

### `GET /api/v1/reports/deposits-by-type`

Response: same shape — total of `DEPOSIT` transactions grouped by account type.

### `GET /api/v1/reports/top-transactions`

Query modes:
- `?n=3` -> `TransactionDto[]` (top-N flat, backward-compatible)
- `?page=0&size=20` -> `PageResponse<TransactionDto>` (paged)

### `GET /api/v1/reports/top-customers?n=5`

Response: `string[]` (formatted as `"<id - name> : <total>"`).

---

## Health

### `GET /api/health` · `GET /api/v1/health`

Public. Returns `{ "status": "UP", "service": "bank-app" }`.

### `GET /actuator/health`

Public. Full Spring Boot health: DB, disk, etc.

---

## RBAC matrix

| Endpoint | ADMIN | TELLER | CUSTOMER | Unauth |
|---|---|---|---|---|
| `POST /api/v1/auth/*` | ✓ | ✓ | ✓ | ✓ |
| `GET /api/health`, `/api/v1/health`, `/actuator/health` | ✓ | ✓ | ✓ | ✓ |
| `GET /api/v1/accounts` | ✓ | ✓ | ✓ | 401 |
| `GET /api/v1/accounts/{n}` | ✓ | ✓ | ✓ | 401 |
| `GET /api/v1/accounts/{n}/transactions` | ✓ | ✓ | ✓ | 401 |
| `POST /api/v1/accounts` | ✓ | ✓ | ✗ (403) | 401 |
| `PATCH /api/v1/accounts/{n}` | ✓ | ✓ | ✗ (403) | 401 |
| `DELETE /api/v1/accounts/{n}` | ✓ | ✗ (403) | ✗ (403) | 401 |
| `POST /api/v1/accounts/{n}/interest` | ✓ | ✓ | ✗ (403) | 401 |
| `POST /api/v1/transactions/deposit` | ✓ | ✓ | ✗ (403) | 401 |
| `POST /api/v1/transactions/withdraw` | ✓ | ✓ | ✗ (403) | 401 |
| `POST /api/v1/transactions/transfer` | ✓ | ✓ | ✓ | 401 |
| `GET /api/v1/reports/**` | ✓ | ✓ | ✗ (403) | 401 |
