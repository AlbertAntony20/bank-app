# OOP Bank — Banking Operations Portal

Full-stack banking app: Spring Boot REST API + Spring Security JWT + MySQL + responsive Web Components SPA.

**Status:** Phases 1–12 complete. All business rules from Phase 1 (min-balance, overdraft, atomic transfer) are enforced server-side, all endpoints are role-guarded, and the entire stack is one-command deployable.

---

## Quick start (Docker)

```bash
cp .env.example .env
# Edit .env — set MYSQL_ROOT_PASSWORD and BANK_JWT_SECRET (32+ chars)
docker compose up --build -d

# Wait ~60s for stack to be healthy
docker compose ps
# -> mysql: healthy, bankops-api: healthy, bankops-web: running

# Run smoke test
BASE_URL=http://localhost:8081 ./scripts/smoke-test.sh
```

**Open -> http://localhost:8081**

The `sql/init/` directory contains ordered MySQL initialization scripts (`01-schema.sql`, `02-schema-v4.sql`, `03-schema-v10.sql`) executed automatically on first Docker boot.

### Seeded demo users (`dev` / `test` / `default` profiles)

| Email | Password | Role |
|---|---|---|
| `admin@bank.local` | `admin123` | `ADMIN` |
| `teller@bank.local` | `teller123` | `TELLER` |
| `alice@mail.com` | `alice123` | `CUSTOMER` |

---

## Manual setup (no Docker)

**Prerequisites:** Java 17+, Maven 3.9+, MySQL 8.

```bash
# 1. Create schema (Workbench or mysql CLI)
mysql -u root -p < sql/init/01-schema.sql
mysql -u root -p bank < sql/init/02-schema-v4.sql
mysql -u root -p bank < sql/init/03-schema-v10.sql

# 2. Configure env
export BANK_DB_URL="jdbc:mysql://localhost:3306/bank?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
export BANK_DB_USER=root
export BANK_DB_PASSWORD=yourpass

# 3. Run the API + static SPA
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

On Windows PowerShell:

```powershell
$env:BANK_DB_URL="jdbc:mysql://localhost:3306/bank?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:BANK_DB_USER="root"
$env:BANK_DB_PASSWORD="yourpass"
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

**Open -> http://localhost:8080/index.html**

---

## Run the tests

```bash
mvn clean test                          # all tests (unit + integration)
mvn -Dtest=BankServiceTest test         # only unit tests
mvn -Dtest=ApiIntegrationTest test      # only integration tests
```

Tests use H2 in-memory (per `src/test/resources/application-test.properties`) — no MySQL needed.

*(If running locally on JDK 24+, pass `-DargLine="-Dnet.bytebuddy.experimental=true"` for Mockito's `@SpyBean` test.)*

---

## Architecture

```text
Browser (SPA)
   │  fetch /api/v1/* (Bearer JWT in Authorization header)
   ▼
Spring Boot (bankops-api)
   ├─ Security: JwtAuthFilter -> SecurityContext -> @PreAuthorize guards
   ├─ Controllers: Auth, Account, Transaction, Report (all under /api/v1)
   ├─ Service: BankService -> JpaBankingService (transactional, pessimistic lock)
   ├─ Repositories: Spring Data JPA (AccountEntity / TransactionEntity / UserEntity)
   └─ Persistence: MySQL 8
```

- **Phases 1–3:** OOP domain model (`Account` / `SavingsAccount` / `CurrentAccount` / `Transaction`), console UI, MySQL persistence
- **Phases 4–7:** responsive SPA with hash router, role guards, component library (Web Components)
- **Phases 8–10:** Spring Boot REST + JPA + pagination + idempotency
- **Phase 11:** Spring Security + JWT + RBAC + live frontend default
- **Phase 12:** unit & integration tests + Docker stack + smoke test + docs

See [docs/API.md](docs/API.md) for the full endpoint reference.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Build | Maven 3.9 |
| Backend | Spring Boot 3.3.5, Spring Security 6, Spring Data JPA, Hibernate 6, JJWT 0.12 |
| Database | MySQL 8.4 (production), H2 (tests) |
| Frontend | Vanilla ES Modules + Web Components, no bundler |
| Routing | Hash router |
| Container | Multi-stage Docker + nginx |

---

## Environment variables

| Variable | Required | Default | Purpose |
|---|---|---|---|
| `MYSQL_ROOT_PASSWORD` | yes (docker) | — | MySQL root password |
| `BANK_JWT_SECRET` | yes (prod/docker) | dev fallback in `application.properties` | HS256 signing key — 32+ random bytes |
| `BANK_DB_URL` | no | `jdbc:mysql://localhost:3306/bank?...` | DB JDBC URL |
| `BANK_DB_USER` | no | `root` | DB user |
| `BANK_DB_PASSWORD` | no | empty | DB password |
| `SPRING_PROFILES_ACTIVE` | no | `dev` (compose) / `prod` (Dockerfile) | `dev` / `prod` / `test` |
| `WEB_PORT` | no | `8081` | Host port for frontend nginx |

---

## Operations

```bash
# View logs
docker compose logs -f bankops-api

# Restart only the API
docker compose restart bankops-api

# Tear down (preserve DB)
docker compose down

# Tear down + delete DB volume
docker compose down -v
```

---

## Troubleshooting

| Problem | Fix |
|---|---|
| `bankops-api` unhealthy | `docker compose logs bankops-api` — usually DB connection or short/missing `BANK_JWT_SECRET` |
| Login returns 401 for seeded users | Profile isn't `dev` (or `test` / `default`). Check `SPRING_PROFILES_ACTIVE` |
| 403 on valid role | JWT `role` claim doesn't match endpoint's `@PreAuthorize` — check the RBAC matrix in [docs/API.md](docs/API.md) |
| CORS error in browser | Use the nginx container (`:8081`) or Spring Boot (`:8080`) directly |
| Smoke test fails on Docker | Wait for `bankops-api` healthcheck (~40s) before running |
