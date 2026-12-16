# Payment Ledger Service

An event-driven, double-entry payment ledger built with **Java 17, Spring Boot 3, Kafka and PostgreSQL**.

It is a small, self-contained version of the problems I work on day to day in payments:
a client retries a request, Kafka redelivers a message, a ship (or any service) loses connectivity
and replays traffic, and finance still needs every account to balance to the cent.

![CI](https://github.com/harshitha8620/payment-ledger-service/actions/workflows/ci.yml/badge.svg)

## What it does

- **Exactly-once payment acceptance** with an `Idempotency-Key` header. A retried request returns the original payment; the same key with a different body is rejected.
- **Transactional outbox**: the payment row and its Kafka event are written in one DB transaction, so a payment is never saved without its event (or vice versa).
- **Idempotent Kafka consumer**: every event id is recorded in the same transaction as its ledger entries, so redelivered events are skipped.
- **Per-account ordering**: events are keyed by payer account id, so postings for one account are processed in order.
- **Double-entry ledger**: each payment writes exactly one DEBIT and one CREDIT (enforced by a unique index).
- **Retries + dead-letter queue**: transient errors retry with exponential backoff; bad data goes to a DLT, is stored, and can be **replayed** through an ops API after the fix.
- **Daily reconciliation**: rebuilds every account balance from the ledger and flags any account that does not match ("breaks").
- **Observability**: Prometheus metrics for postings (posted / rejected / duplicate) and reconciliation breaks.

## Architecture

```mermaid
flowchart LR
    C[Client] -- "POST /payments<br/>Idempotency-Key" --> API[Payment API]
    API -- "1 tx: payment + outbox row" --> DB[(PostgreSQL)]
    R[Outbox relay] -- polls --> DB
    R -- "key = payer account" --> K[[Kafka: payments.accepted]]
    K --> P[Ledger posting consumer]
    P -- "1 tx: 2 ledger entries<br/>+ balances + processed_event" --> DB
    P -. "after retries" .-> DLT[[payments.accepted.DLT]]
    DLT --> DLQ[Dead-letter store]
    DLQ -- "POST /ops/dead-letters/{id}/replay" --> K
    REC[Reconciliation job] -- "ledger vs balances" --> DB
```

## Run it locally

Requires Docker.

```bash
docker compose up --build
```

Then:

```bash
# Open two accounts
curl -X POST localhost:8080/api/v1/accounts -H 'Content-Type: application/json' \
  -d '{"id":"guest-1","name":"Guest","currency":"USD","openingBalanceMinor":10000}'
curl -X POST localhost:8080/api/v1/accounts -H 'Content-Type: application/json' \
  -d '{"id":"spa","name":"Onboard Spa","currency":"USD","openingBalanceMinor":0}'

# Make a payment (run it twice: the second call returns the same payment with 200)
curl -i -X POST localhost:8080/api/v1/payments \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: order-123' \
  -d '{"payerAccountId":"guest-1","payeeAccountId":"spa","amountMinor":2500,"currency":"USD"}'

# Check balances and the ledger
curl localhost:8080/api/v1/accounts/guest-1
curl localhost:8080/api/v1/accounts/guest-1/entries

# Run reconciliation
curl -X POST localhost:8080/api/v1/ops/reconciliation/run

# Metrics
curl localhost:8080/actuator/prometheus | grep ledger
```

## API

| Method | Path | Notes |
|---|---|---|
| POST | `/api/v1/accounts` | Open an account with an optional opening balance |
| GET | `/api/v1/accounts/{id}` | Current balance |
| GET | `/api/v1/accounts/{id}/entries` | Ledger entries |
| POST | `/api/v1/payments` | Requires `Idempotency-Key`. 202 new, 200 replay, 422 key reused with a different body |
| GET | `/api/v1/payments/{id}` | `RECEIVED` → `POSTED` or `REJECTED` |
| POST | `/api/v1/ops/reconciliation/run` | Run reconciliation now |
| GET | `/api/v1/ops/reconciliation/latest` | Latest run and its breaks |
| GET | `/api/v1/ops/dead-letters` | Dead letters not yet replayed |
| POST | `/api/v1/ops/dead-letters/{id}/replay` | Re-publish a dead letter |

Amounts are in **minor units** (cents) as `long` to avoid floating-point errors.

## Tests

```bash
mvn test     # unit tests (idempotency, posting rules, reconciliation)
mvn verify   # + end-to-end integration test with Testcontainers (Postgres + Kafka)
```

The integration test sends the same payment twice, waits for Kafka to post it, checks both balances,
and runs reconciliation to confirm zero breaks. CI runs everything on every push.

## Design decisions

| Problem | Decision |
|---|---|
| Client retries / double clicks | Unique `idempotency_key` + request hash; replay returns the original |
| Saving to DB and Kafka atomically | Transactional outbox instead of dual writes |
| Kafka at-least-once delivery | `processed_events` dedup table written in the same transaction |
| Concurrent postings on one account | Kafka key = account id, plus `SELECT ... FOR UPDATE` in a fixed lock order |
| Poison messages blocking a partition | Non-retryable errors go straight to the DLT; others retry with backoff first |
| Silent balance drift | Nightly reconciliation of cached balances against the ledger |

## What I would add next

- Multi-currency with FX rates and a currency-conversion ledger account
- Outbox relay with `SKIP LOCKED` so several instances can publish in parallel
- Grafana dashboard and alerts on posting lag and reconciliation breaks
- Auth (OAuth 2.0 / JWT) and per-account permissions on the API

## Tech

Java 17 · Spring Boot 3.3 · Spring Kafka · Spring Data JPA · PostgreSQL 16 · Flyway · Micrometer/Prometheus · JUnit 5 · Mockito · Testcontainers · Docker Compose · GitHub Actions
