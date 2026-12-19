# KontoWerk

**A banking backend built the way real ones are structured: a modular monolith with clean architecture, rich domain objects and a REST API.**

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen)
![Maven](https://img.shields.io/badge/build-Maven-blue)
![Tests](https://img.shields.io/badge/tests-152%20passing-success)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-migration%20in%20progress-lightgrey)

KontoWerk is a learning and portfolio project. It focuses on getting the fundamentals of a
banking system right: money arithmetic without floating point, validated IBANs, explicit
account lifecycles, atomic account numbering and strict boundaries between business logic
and frameworks.

> **Simulation only.** KontoWerk uses a fictional bank code (BLZ `10020030`). Generated IBANs
> are mathematically valid but are **not** real bank accounts and must not be used with real
> banks or payment systems.

---

## Contents

- [Features](#features)
- [Architecture](#architecture)
- [Domain model](#domain-model)
- [REST API](#rest-api)
- [Getting started](#getting-started)
- [Configuration and profiles](#configuration-and-profiles)
- [Testing](#testing)
- [Roadmap](#roadmap)
- [Further documentation](#further-documentation)

---

## Features

- **Open an account:** `POST /accounts` creates an `ACTIVE` EUR account with a zero balance and a system-generated IBAN.
- **Get an account:** `GET /accounts/{accountId}` returns an existing account.
- **Money value object:** `BigDecimal` amounts, always two decimal places, banker's rounding (`HALF_EVEN`), no negative amounts, currency-safe `add` / `subtract`.
- **German IBAN value object:** normalization (whitespace, upper case with `Locale.ROOT`) and full ISO 13616 MOD-97 validation.
- **Account lifecycle:** `ACTIVE → FROZEN → CLOSED` with enforced rules: no deposits or withdrawals unless active, no overdraft, closing only with a zero balance.
- **Deterministic account numbering:** branch code + atomic serial number, German IBAN with calculated check digits, safe failure when the number range is exhausted.
- **Consistent errors:** RFC 9457 problem details (`application/problem+json`) without stack traces.

## Architecture

KontoWerk is a **modular monolith** organized **by feature**. Each module follows
**clean architecture / ports and adapters**. Dependencies always point inwards: the domain
knows nothing about Spring, JPA or HTTP.

```mermaid
flowchart LR
    client([HTTP client]) --> api

    subgraph account [account module]
        api["api<br/>AccountController, DTOs"]
        app["application<br/>OpenAccountService, GetAccountService<br/>ports: AccountRepository, IbanGenerator"]
        domain["domain<br/>Account, Money, Iban, AccountStatus"]
        infra["infrastructure<br/>InMemoryAccountRepository<br/>KontoWerkIbanGenerator, AccountConfiguration"]
    end

    api --> app
    app --> domain
    infra -. implements ports .-> app
    infra --> domain
```

| Layer | Responsibility | Framework dependencies |
|---|---|---|
| `domain` | Entities, value objects and business rules | none, plain Java |
| `application` | Use cases and the ports they need | none, plain Java |
| `api` | HTTP endpoints, request/response DTOs, mapping | Spring Web, Bean Validation |
| `infrastructure` | Adapters for the ports and Spring wiring | Spring, and soon JPA |

### Project structure

```text
src/main/java/de/kontower/kontower
├── KontowerApplication.java
├── account
│   ├── api                     REST controller, request/response DTOs
│   ├── application             use cases, ports, application exceptions
│   ├── domain                  Account, AccountStatus, Money, Iban
│   └── infrastructure
│       ├── config              Spring bean wiring
│       ├── iban                account numbering and IBAN calculation
│       └── persistence         in-memory repository adapter
└── shared                      reserved for code shared by several modules
src/main/resources
├── application.properties              default profile (in-memory)
├── application-postgres.properties     PostgreSQL profile
└── db/migration                        Flyway migrations
```

Planned modules such as `customer` and `transfer` will follow the same layout.

## Domain model

### Account lifecycle

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: open
    ACTIVE --> FROZEN: freeze()
    ACTIVE --> CLOSED: close() with zero balance
    FROZEN --> CLOSED: close() with zero balance
    CLOSED --> [*]
```

- Deposits and withdrawals are only allowed while the account is `ACTIVE`.
- A withdrawal can never make the balance negative.
- `CLOSED` is final. Freezing a frozen account and closing a closed account do nothing.
- Account identity is based only on its id, so balance and status changes do not affect equality.

### Account numbers and IBANs

```text
Account number = branch code (3 digits) + serial number (7 digits)
                 001                     + 0000001              →  0010000001

IBAN           = DE + check digits + BLZ      + account number
                 DE   66             10020030   0010000001        →  DE66100200300010000001
```

Serial numbers come from an atomic sequence, so concurrent requests never get the same
number. The check digits are calculated with MOD-97, and every generated IBAN is validated
again by the `Iban` value object. The full explanation is in
[docs/account-numbering-and-iban.md](docs/account-numbering-and-iban.md).

## REST API

| Method | Path | Description | Success |
|---|---|---|---|
| `POST` | `/accounts` | Open a new account for a customer | `201 Created` |
| `GET` | `/accounts/{accountId}` | Get an account by id | `200 OK` |

### Open an account

```bash
curl -i -X POST http://localhost:8080/accounts \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"3f2c1a9e-8b4d-4e6f-9a12-5c7d8e9f0a1b"}'
```

```json
{
  "accountId": "24855468-9f3c-4106-b31f-f843f3b65c75",
  "customerId": "3f2c1a9e-8b4d-4e6f-9a12-5c7d8e9f0a1b",
  "iban": "DE66100200300010000001",
  "balance": 0.00,
  "currency": "EUR",
  "status": "ACTIVE"
}
```

### Get an account

```bash
curl -i http://localhost:8080/accounts/24855468-9f3c-4106-b31f-f843f3b65c75
```

The response has the same format as above.

### Errors

Request errors are returned as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details:

```json
{"detail":"Account 00000000-0000-0000-0000-000000000000 was not found","status":404,"title":"Not Found"}
```

| Status | When |
|---|---|
| `400 Bad Request` | missing or invalid `customerId`, malformed JSON, invalid UUID in the path |
| `404 Not Found` | the account does not exist |
| `415 Unsupported Media Type` | the request body is not JSON |

No authentication is implemented yet; see the [roadmap](#roadmap).

## Getting started

### Prerequisites

- **JDK 21** (developed with Eclipse Temurin 21)
- No local Maven installation is needed; the Maven wrapper (`./mvnw`) is included.

If your default JDK is not version 21, point `JAVA_HOME` to a JDK 21 installation first. On macOS:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

### Run

```bash
./mvnw spring-boot:run
```

The application starts on `http://localhost:8080` with in-memory persistence; no database is required.

### Build and test

```bash
./mvnw clean test
```

## Configuration and profiles

| Profile | Activate with | Persistence |
|---|---|---|
| default | nothing | In memory. DataSource, JPA and Flyway are not started. Data is lost on restart. |
| `postgres` | `SPRING_PROFILES_ACTIVE=postgres` | PostgreSQL. Flyway (`db/migration`) creates the schema, JPA validates it (`ddl-auto=validate`); accounts are stored by the JPA adapter and account numbers come from the PostgreSQL sequence `account_number_serial_seq`. |

The `postgres` profile reads its connection settings from environment variables. No
credentials are stored in the repository.

| Variable | Required | Default |
|---|---|---|
| `KONTOWER_DB_URL` | no | `jdbc:postgresql://localhost:5432/kontower` |
| `KONTOWER_DB_USERNAME` | yes | none |
| `KONTOWER_DB_PASSWORD` | yes | none |

> **Migration status:** the `postgres` profile is fully database-backed and covered by
> integration tests against a real PostgreSQL (Testcontainers). The default profile is still
> in-memory. Use cases do not yet run in a single transaction; that is required before
> deposits and withdrawals are added.

## Testing

The project has **152 automated tests** (JUnit 5, AssertJ, Spring MockMvc). They cover:

- **Domain:** money arithmetic and rounding, IBAN normalization and checksum, account rules and status transitions.
- **Application:** both use cases, with test doubles for the ports, including duplicate-IBAN retries and input validation.
- **Infrastructure:** in-memory repository, account numbering, MOD-97 check digits, concurrent number allocation and Spring wiring.
- **API:** end-to-end MockMvc tests for every endpoint, including all error responses.

## Roadmap

- [x] Account domain model, `Money` and `Iban` value objects
- [x] Open account and get account use cases
- [x] Deterministic account numbering and IBAN generation
- [x] REST API with problem-detail error responses
- [x] PostgreSQL, JPA and Flyway infrastructure with Flyway schema migrations
- [x] Validate the migrations against PostgreSQL with Testcontainers
- [x] JPA persistence adapter and database-backed account-number sequence
- [ ] PostgreSQL as the default profile
- [ ] Deposits and withdrawals with transactional use cases and optimistic locking
- [ ] Customer module
- [ ] Money transfers between accounts
- [ ] Authentication and authorization

## Further documentation

- [Account numbering and IBAN generation](docs/account-numbering-and-iban.md): numbering policy, IBAN structure, MOD-97 calculation, why allocation must be atomic, and the full API reference.
