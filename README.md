# LEDGR
**A production-grade double-entry bookkeeping engine**

## What is Double-Entry Bookkeeping?
Double-entry bookkeeping is an accounting method where every financial transaction is recorded in at least two different accounts: a debit to one account and an equal credit to another. This means that for every transaction, the sum of debits must exactly equal the sum of credits. It ensures the accounting equation (Assets = Liabilities + Equity) remains balanced and makes it easier to detect errors.

## Core Rules Enforced
1. **IMMUTABILITY:** Transactions are never updated or deleted. Corrections are made by posting a reversing transaction.
2. **BALANCE INVARIANT:** `sum(debits) == sum(credits)` per currency per transaction. Violations are rejected with a 422 Unprocessable Entity.
3. **ATOMICITY:** All entries in a transaction commit together or none do, enforced by `SERIALIZABLE` transaction isolation.
4. **IDEMPOTENCY:** If a request with an existing idempotency key arrives, the engine returns the original result without re-processing, preventing accidental double-posting.
5. **MULTI-CURRENCY:** A single transaction can have entries in multiple currencies (e.g. FX trades) but each currency sub-group must individually balance.
6. **AUDIT TRAIL:** Every API call that mutates state writes an immutable AuditEvent including who, what, when, and the request details.

## Quickstart

Run PostgreSQL and Redis via Docker Compose, then start the Spring Boot application:

```bash
docker-compose up -d
./mvnw spring-boot:run
```

The service will start on port 8080.
OpenAPI (Swagger) documentation is available at: `http://localhost:8080/swagger-ui.html`

## Running Tests

Tests use Testcontainers to spin up real instances of PostgreSQL and Redis. To run the tests, execute:

```bash
./mvnw clean test
```
*(Note: Requires a functional Docker daemon running on your host machine)*

## API Examples

### 1. Create Accounts

```bash
curl -X POST http://localhost:8080/api/v1/accounts \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Corporate Cash",
    "type": "ASSET",
    "currency": "USD"
  }'

curl -X POST http://localhost:8080/api/v1/accounts \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Product Sales",
    "type": "REVENUE",
    "currency": "USD"
  }'
```

### 2. Post a Transfer (Transaction)

*(Replace the account UUIDs with the ones obtained from the previous steps)*

```bash
curl -X POST http://localhost:8080/api/v1/transactions \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: a-unique-id-per-request-123" \
  -d '{
    "description": "Initial Client Payment",
    "effectiveDate": "2024-01-01",
    "entries": [
      {
        "accountId": "<ASSET_ACCOUNT_ID>",
        "direction": "DEBIT",
        "amount": 5000.00,
        "currency": "USD"
      },
      {
        "accountId": "<REVENUE_ACCOUNT_ID>",
        "direction": "CREDIT",
        "amount": 5000.00,
        "currency": "USD"
      }
    ]
  }'
```

### 3. Check Balance

```bash
curl http://localhost:8080/api/v1/accounts/<ASSET_ACCOUNT_ID>/balance
```

### 4. Reverse a Transaction

```bash
curl -X POST http://localhost:8080/api/v1/transactions/<TRANSACTION_ID>/reverse \
  -H "Idempotency-Key: a-unique-id-for-reversal-456"
```