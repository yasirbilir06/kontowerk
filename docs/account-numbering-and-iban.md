# Account numbering and IBAN generation

> **Simulation only.** KontoWerk is a learning and portfolio project. The bank code below is
> fictional and the generated IBANs, while mathematically valid, are **not** real, assignable
> bank accounts and must not be used with actual banks or payment systems.

## Customer number vs. account number

| | Identifies | Cardinality |
|---|---|---|
| Customer number | a customer (person or company) | one per customer |
| Account number | a bank account | one per account; a customer may own many accounts |

The two are independent. The customer number is never used as the account number, otherwise a
customer could not own a second account and account numbers would leak customer identity.
KontoWerk has no customer module yet; accounts currently reference their owner by a
`UUID customerId`. The planned customer number has 10 digits but is not implemented.

## KontoWerk numbering configuration

| Setting | Value |
|---|---|
| Country code | `DE` |
| Bank code (BLZ) | `10020030` (fictional, not an assigned bank code) |
| Branch code | `001` |
| Account number length | 10 digits |

Account number = **3-digit branch code + 7-digit serial number**

```text
branch 001 + serial 0000001  →  account number 0010000001
branch 001 + serial 0000002  →  account number 0010000002
```

The serial number range per branch is `1..9,999,999`. Exceeding it fails with an
`IllegalStateException`; numbers are never wrapped around or reused.

## German IBAN structure

```text
DE  66  10020030  0010000001
│   │   │         └─ account number (10 digits)
│   │   └─ bank code / BLZ (8 digits)
│   └─ check digits (2 digits, MOD-97)
└─ country code
```

The BLZ and the account number together form the BBAN (18 digits). Total IBAN length: 22.

## MOD-97 check-digit calculation (ISO 13616)

Example: BLZ `10020030`, account number `0010000001`.

1. BBAN = BLZ + account number = `100200300010000001`
2. Append country code and placeholder check digits `00`: `100200300010000001DE00`
3. Replace letters with numbers (A=10 … Z=35, so D=13, E=14): `100200300010000001131400`
4. Remainder of that number modulo 97 = `32`
5. Check digits = 98 − 32 = `66` (always padded to two digits)
6. IBAN = `DE` + `66` + BBAN = **`DE66100200300010000001`**

Verification works the other way round: move the first four characters to the end, replace
letters, and the remainder modulo 97 must be `1`. The `Iban` value object performs this
verification on every IBAN, including generated ones. The calculation uses `BigInteger`;
floating-point types are never used.

## Code structure

| Responsibility | Class | Layer |
|---|---|---|
| Ask for a new IBAN | `IbanGenerator` (port) | application |
| Validate an IBAN | `Iban` | domain |
| Hand out unique serial numbers | `AccountNumberSequence`; `InMemoryAccountNumberSequence` (default profile), `JdbcAccountNumberSequence` (`postgres` profile) | infrastructure |
| BLZ, branch code, account-number format and range | `BankNumberingPolicy` | infrastructure |
| MOD-97 check digits | `GermanIbanCalculator` | infrastructure |
| Combine the above | `KontoWerkIbanGenerator` (adapter) | infrastructure |
| Spring wiring | `AccountConfiguration` | infrastructure |

`OpenAccountService` only knows the `IbanGenerator` port. It does not know the BLZ, the branch
rules, MOD-97 or how serial numbers are allocated.

## Why allocation must be atomic

Two account-opening requests that run at the same time must never receive the same serial
number. A non-atomic "read current value, add one, write back" would let both requests read
the same value and produce the same account number and IBAN. The in-memory sequence uses
`AtomicLong.getAndIncrement()`, which hands out each value exactly once across threads.

`OpenAccountService` additionally checks `existsByIban` and the repository rejects a second
account with an already assigned IBAN. These checks are a defensive layer, not the primary
uniqueness mechanism.

## Why the `postgres` profile uses a PostgreSQL sequence

The in-memory sequence guarantees uniqueness only **inside one running JVM**:

- it restarts at `1` after every application restart, so numbers would be reused once
  accounts are persisted;
- several application instances each have their own counter, so they would hand out the
  same numbers.

With persistence, allocation therefore moves to the database: in the `postgres` profile,
`JdbcAccountNumberSequence` calls `nextval('account_number_serial_seq')`, which is atomic,
durable and shared by all instances, backed by the unique constraint on the IBAN column.
Only the `AccountNumberSequence` implementation changes; the generator, the application layer
and the domain stay as they are. `nextval` is not transactional, so a failed account opening
leaves a gap in the numbers, which is acceptable. When the sequence reaches `9999999` it is
exhausted (`NO CYCLE`) and `nextValue()` throws `IllegalStateException`. The default profile
keeps the in-memory sequence.

## Why this is a simulation

Real IBANs are derived from account numbers that a licensed bank allocates under its own,
officially assigned BLZ, often with a bank-specific account-number check method
(*Prüfziffernverfahren*). KontoWerk has no assigned BLZ and implements no bank-specific check
method. Its IBANs demonstrate the structure and the MOD-97 algorithm only.

## REST API: open an account

`POST /accounts` opens a new account through `OpenAccountService` and returns it.
No authentication is implemented yet.

### Request

```bash
curl -i -X POST http://localhost:8080/accounts \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"3f2c1a9e-8b4d-4e6f-9a12-5c7d8e9f0a1b"}'
```

| Field | Type | Required | Notes |
|---|---|---|---|
| `customerId` | UUID string | yes | id of the owning customer |

### Successful response: `201 Created`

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

| Field | Type | Notes |
|---|---|---|
| `accountId` | UUID string | generated technical id of the account |
| `customerId` | UUID string | as sent in the request |
| `iban` | string | simulated KontoWerk IBAN without spaces (fictional BLZ, not a real bank account) |
| `balance` | JSON number | always two decimal places; `0.00` for a new account |
| `currency` | string | ISO 4217 code; always `EUR` for now |
| `status` | string | `ACTIVE`, `FROZEN` or `CLOSED`; `ACTIVE` for a new account |

### Error responses

Request errors (`400`, `415`) use RFC 9457 problem details
(`Content-Type: application/problem+json`). Unexpected server errors (`500`) use Spring Boot's
default error JSON. Neither contains stack traces. Example `400` body:

```json
{"detail":"Invalid request content.","status":400,"title":"Bad Request"}
```

| Status | When |
|---|---|
| `201 Created` | account opened |
| `400 Bad Request` | `customerId` missing or `null`, not a valid UUID, malformed JSON, or no body |
| `415 Unsupported Media Type` | request body is not `application/json` |
| `500 Internal Server Error` | unexpected server-side failure, e.g. the branch's account-number range is exhausted |

## REST API: get an account

`GET /accounts/{accountId}` returns an existing account in the same JSON format as `POST /accounts`.

```bash
curl -i http://localhost:8080/accounts/a5525955-6f1d-47c6-bf85-da643629fa6c
```

| Status | When |
|---|---|
| `200 OK` | account found; body as in the `201` response above |
| `400 Bad Request` | `accountId` is not a valid UUID |
| `404 Not Found` | no account with this id exists |

Example `404` body (`application/problem+json`):

```json
{"detail":"Account 00000000-0000-0000-0000-000000000000 was not found","status":404,"title":"Not Found"}
```
