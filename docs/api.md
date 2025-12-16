# API Documentation

## transaction-ingestor (Port 8081)

### Submit Transaction

**Endpoint**: `POST /api/v1/transactions`

**Description**: Submit a new financial transaction for processing

**Request Body**:
```json
{
  "idempotencyKey": "idem-2025-000001",
  "customerId": "CUST-1001",
  "accountId": "ACC-9001",
  "type": "DEBIT",
  "amount": "125.50",
  "currency": "USD",
  "metadata": {
    "merchant": "AMAZON",
    "country": "US"
  }
}
```

**Request Fields**:
- `idempotencyKey` (required, string): Unique key for idempotent processing
- `customerId` (required, string): Customer identifier
- `accountId` (required, string): Account identifier (used as Kafka partition key)
- `type` (required, string): Transaction type - `DEBIT`, `CREDIT`, or `TRANSFER`
- `amount` (required, string): Transaction amount as decimal string (max 2 decimal places)
- `currency` (required, string): ISO currency code (e.g., `USD`, `EUR`)
- `metadata` (optional, object): Additional transaction metadata

**Success Response** (200 OK):
```json
{
  "accepted": true,
  "eventId": "a7b4b56b-9d20-4bfb-8df6-7cc5d5b0c2a1",
  "status": "RECEIVED",
  "receivedAt": "2025-12-15T22:10:30Z"
}
```

**Error Response** (400 Bad Request):
```json
{
  "accepted": false,
  "status": "ERROR",
  "message": "Amount must be positive"
}
```

**Validation Rules**:
- `amount` must be positive
- `amount` cannot have more than 2 decimal places
- All required fields must be present

**Example cURL**:
```bash
curl -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{
    "idempotencyKey": "idem-2025-000001",
    "customerId": "CUST-1001",
    "accountId": "ACC-9001",
    "type": "DEBIT",
    "amount": "125.50",
    "currency": "USD",
    "metadata": {"merchant": "AMAZON", "country": "US"}
  }'
```

**Idempotency Behavior**:
- Same `idempotencyKey` submitted multiple times will result in the same transaction
- Ledger service ensures no duplicate transactions are created
- Client can safely retry with the same key

---

### Health Check

**Endpoint**: `GET /api/v1/transactions/health`

**Success Response** (200 OK):
```
Transaction Ingestor is healthy
```

---

## recon-service (Port 8084)

### Get Reconciliation Report

**Endpoint**: `GET /api/v1/recon/report`

**Description**: Compare PostgreSQL and Cassandra for consistency

**Query Parameters**:
- `from` (required, ISO 8601 timestamp): Start of time range
- `to` (required, ISO 8601 timestamp): End of time range

**Example Request**:
```
GET /api/v1/recon/report?from=2025-12-15T00:00:00Z&to=2025-12-15T23:59:59Z
```

**Success Response** (200 OK):
```json
{
  "timeRange": "2025-12-15T00:00:00Z to 2025-12-15T23:59:59Z",
  "postgresCount": 1542,
  "cassandraCount": 1538,
  "missingInCassandra": 4,
  "mismatchedRecords": 0,
  "dlqCount": 2,
  "missingTransactionIds": [
    "tx-001",
    "tx-002",
    "tx-003",
    "tx-004"
  ],
  "status": "WARNING"
}
```

**Response Fields**:
- `timeRange`: The queried time range
- `postgresCount`: Number of transactions in PostgreSQL
- `cassandraCount`: Number of transactions in Cassandra
- `missingInCassandra`: Count of transactions in PG but not in Cassandra
- `mismatchedRecords`: Count of records with different values
- `dlqCount`: Number of messages in DLQ
- `missingTransactionIds`: Sample of missing transaction IDs (max 10)
- `status`: `CLEAN`, `WARNING`, or `CRITICAL`

**Status Logic**:
- `CLEAN`: No discrepancies
- `WARNING`: <1% discrepancy
- `CRITICAL`: ≥1% discrepancy

**Example cURL**:
```bash
curl "http://localhost:8084/api/v1/recon/report?from=2025-12-15T00:00:00Z&to=2025-12-15T23:59:59Z"
```

---

### Replay DLQ Messages

**Endpoint**: `POST /api/v1/recon/replay/dlq`

**Description**: Replay failed messages from DLQ back to the main topic

**Query Parameters**:
- `limit` (optional, integer, default=100): Maximum number of messages to replay

**Example Request**:
```
POST /api/v1/recon/replay/dlq?limit=50
```

**Success Response** (200 OK):
```json
{
  "replayed": 50,
  "status": "success"
}
```

**Error Response** (500 Internal Server Error):
```json
{
  "error": "Failed to connect to Kafka"
}
```

**Example cURL**:
```bash
curl -X POST "http://localhost:8084/api/v1/recon/replay/dlq?limit=50"
```

**Behavior**:
- Reads up to `limit` messages from `transactions.dlq`
- Republishes original events to `transactions.incoming`
- Messages will be reprocessed by `ledger-service`
- Idempotency ensures no duplicates if message was already processed

---

### Health Check

**Endpoint**: `GET /api/v1/recon/health`

**Success Response** (200 OK):
```
Recon Service is healthy
```

---

## Actuator Endpoints (All Services)

All services expose Spring Boot Actuator endpoints:

### Health

**Endpoint**: `GET /actuator/health`

**Response**:
```json
{
  "status": "UP"
}
```

### Metrics

**Endpoint**: `GET /actuator/metrics`

**Response**: List of available metrics

### Prometheus

**Endpoint**: `GET /actuator/prometheus`

**Response**: Metrics in Prometheus format (for scraping)

---

## Event Schemas

### TransactionEvent (Kafka: transactions.incoming)

Published by `transaction-ingestor`, consumed by `ledger-service` and `fraud-service`

**Key**: `accountId` (string)

**Value**:
```json
{
  "schemaVersion": 1,
  "eventId": "a7b4b56b-9d20-4bfb-8df6-7cc5d5b0c2a1",
  "idempotencyKey": "idem-2025-000001",
  "customerId": "CUST-1001",
  "accountId": "ACC-9001",
  "type": "DEBIT",
  "amount": "125.50",
  "currency": "USD",
  "occurredAt": "2025-12-15T22:10:30Z",
  "metadata": {
    "merchant": "AMAZON",
    "country": "US"
  }
}
```

---

### FraudDecisionEvent (Kafka: fraud.decisions)

Published by `fraud-service`

**Key**: `accountId` (string)

**Value**:
```json
{
  "schemaVersion": 1,
  "eventId": "a7b4b56b-9d20-4bfb-8df6-7cc5d5b0c2a1",
  "accountId": "ACC-9001",
  "riskScore": 25,
  "decision": "ALLOW",
  "rulesTriggered": ["BASELINE_CHECKS"],
  "decidedAt": "2025-12-15T22:10:31Z"
}
```

**Decision Values**:
- `ALLOW`: Transaction approved
- `REVIEW`: Manual review required
- `BLOCK`: Transaction blocked

---

### DLQ Envelope (Kafka: transactions.dlq)

Published by `ledger-service` when processing fails

**Key**: `accountId` (string)

**Value**:
```json
{
  "failedAt": "2025-12-15T22:10:35Z",
  "service": "ledger-service",
  "topic": "transactions.incoming",
  "classification": "TRANSIENT",
  "errorMessage": "PostgreSQL timeout",
  "retryCount": 5,
  "originalEvent": {
    "schemaVersion": 1,
    "eventId": "a7b4b56b-9d20-4bfb-8df6-7cc5d5b0c2a1",
    "idempotencyKey": "idem-2025-000001",
    "customerId": "CUST-1001",
    "accountId": "ACC-9001",
    "type": "DEBIT",
    "amount": "125.50",
    "currency": "USD",
    "occurredAt": "2025-12-15T22:10:30Z",
    "metadata": {
      "merchant": "AMAZON",
      "country": "US"
    }
  }
}
```

**Classification Values**:
- `TRANSIENT`: Temporary failure (network, timeout) - worth retrying
- `PERMANENT`: Permanent failure (validation error) - needs manual intervention
