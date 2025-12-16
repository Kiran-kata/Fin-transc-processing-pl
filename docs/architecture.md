# Architecture

## System Overview

This is an event-driven financial transaction processing platform demonstrating production-grade patterns including:

- **Event-driven architecture** with Kafka (Redpanda)
- **Idempotent processing** ensuring exactly-once semantics at the business level
- **CQRS pattern** with PostgreSQL (write/source of truth) and Cassandra (read projections)
- **Fraud detection** with a rule-based engine
- **Resilience patterns** including retry, exponential backoff, and DLQ
- **Reconciliation** for eventual consistency validation

## Architecture Diagram

```mermaid
flowchart LR
  A[Client] -->|POST /api/v1/transactions| B(transaction-ingestor)

  B -->|Kafka produce key=accountId| T1[(transactions.incoming)]

  T1 --> C(ledger-service)
  T1 --> D(fraud-service)

  C -->|Write source of truth| PG[(PostgreSQL ledger)]
  C -->|Write projection| CS[(Cassandra views)]

  D -->|Kafka produce key=accountId| T2[(fraud.decisions)]

  C -->|On failure| DLQ[(transactions.dlq)]

  E(recon-service) --> PG
  E --> CS
  E -->|Optional replay| T1
```

## Services

### 1. transaction-ingestor (Port 8081)

**Purpose**: REST API gateway for transaction submission

**Responsibilities**:
- Validate incoming transaction requests
- Generate unique `eventId` for each request
- Publish `TransactionEvent` to Kafka topic `transactions.incoming`
- Return immediate acknowledgment to client

**Key Features**:
- Kafka producer with `acks=all` and idempotence enabled
- Amount validation (positive, max 2 decimal places)
- Partitioning by `accountId` for ordering guarantees

### 2. ledger-service (Port 8082)

**Purpose**: Core ledger processing with dual-write pattern

**Responsibilities**:
- Consume from `transactions.incoming`
- Enforce idempotency using `idempotency_key`
- Write to PostgreSQL (source of truth):
  - `transactions` table
  - `ledger_entries` table
  - `processed_events` table
- Write to Cassandra (query projection):
  - `account_activity_by_day` table
- Retry failed messages with exponential backoff
- Send failed messages to `transactions.dlq` after max retries

**Key Features**:
- Manual Kafka acknowledgment (at-least-once delivery)
- Transactional writes to PostgreSQL
- Idempotency check before processing
- Retry up to 5 attempts with 500ms base backoff
- Failure classification (TRANSIENT vs PERMANENT)

### 3. fraud-service (Port 8083)

**Purpose**: Real-time fraud detection

**Responsibilities**:
- Consume from `transactions.incoming`
- Apply rule-based fraud scoring
- Publish `FraudDecisionEvent` to `fraud.decisions`

**Rules**:
- **HIGH_AMOUNT**: Amount > $5000 → +40 score
- **MEDIUM_AMOUNT**: Amount > $1500 → +20 score
- **SUSPICIOUS_COUNTRY**: Blacklisted countries → +50 score
- **RAPID_ATTEMPTS**: >3 attempts in 2 minutes → +30 score

**Decisions**:
- Score >= 70: **BLOCK**
- Score >= 40: **REVIEW**
- Score < 40: **ALLOW**

### 4. recon-service (Port 8084)

**Purpose**: Reconciliation and DLQ management

**Responsibilities**:
- Compare PostgreSQL vs Cassandra for consistency
- Generate reconciliation reports
- Provide DLQ replay endpoint

**Endpoints**:
- `GET /api/v1/recon/report?from=<timestamp>&to=<timestamp>` - Generate reconciliation report
- `POST /api/v1/recon/replay/dlq?limit=100` - Replay DLQ messages

## Data Flow

### Happy Path

1. **Client** submits transaction to `transaction-ingestor`
2. **transaction-ingestor** publishes event to `transactions.incoming` (key: `accountId`)
3. **ledger-service** consumes event:
   - Checks idempotency in PostgreSQL
   - If new: writes to PostgreSQL + Cassandra
   - Acknowledges Kafka message
4. **fraud-service** consumes event:
   - Evaluates against rules
   - Publishes decision to `fraud.decisions`

### Failure Path

1. **ledger-service** fails to process (e.g., DB timeout)
2. Retries up to 5 times with exponential backoff
3. If still failing: publishes to `transactions.dlq` with:
   - Original event
   - Error message
   - Classification (TRANSIENT/PERMANENT)
   - Retry count
4. **recon-service** can replay DLQ messages on demand

## Idempotency Strategy

**Guarantee**: Same `idempotencyKey` → Same result

**Implementation**:
- Client provides `idempotencyKey` in request
- `ledger-service` checks `transactions.idempotency_key` (unique index)
- If exists: skip processing (idempotent hit)
- If new: process and insert

**Kafka Semantics**:
- Producer: exactly-once semantics (idempotence + transactions)
- Consumer: at-least-once delivery + idempotent processing = effectively exactly-once

## Ordering Guarantees

**Partition Key**: `accountId`

**Guarantee**: Transactions for the same account are processed in order

**Rationale**: 
- Financial correctness requires ordering per account
- No need for global ordering across all accounts
- Enables horizontal scaling by partition

## Database Schemas

### PostgreSQL (Source of Truth)

**transactions**:
- `transaction_id` (PK, UUID)
- `idempotency_key` (UNIQUE)
- `account_id` (indexed)
- `customer_id`
- `type` (DEBIT/CREDIT/TRANSFER)
- `amount` (NUMERIC(18,2))
- `currency`
- `status` (POSTED/REJECTED/PENDING)
- `created_at` (indexed)

**ledger_entries**:
- `entry_id` (PK, UUID)
- `transaction_id` (FK)
- `account_id` (indexed)
- `direction` (DEBIT/CREDIT)
- `amount`
- `created_at`

**processed_events**:
- `event_id` (PK, UUID)
- `processed_at`
- `checksum`

### Cassandra (Query Projections)

**account_activity_by_day**:
- Partition key: `(account_id, day)`
- Clustering key: `occurred_at DESC`
- Columns: `transaction_id`, `amount`, `type`, `status`

**Purpose**: Fast retrieval of account activity timeline

## Technology Choices

### Why Redpanda?
- Kafka-compatible API
- Zero-cost for local development
- Simpler operations than Kafka
- Built-in console UI

### Why PostgreSQL + Cassandra?
- **PostgreSQL**: Strong consistency, ACID, perfect for financial ledger
- **Cassandra**: High availability, fast reads, good for query patterns
- **CQRS Pattern**: Write to PG (source of truth), read from Cassandra (fast queries)

### Why Manual Kafka Acknowledgment?
- Control over when message is considered processed
- Only ack after successful write to both databases
- Enables at-least-once + idempotency = effectively exactly-once

## Scalability Considerations

**Horizontal Scaling**:
- Each service can scale independently
- Kafka consumer concurrency configurable per service
- Partitioning enables parallel processing

**Bottlenecks**:
- PostgreSQL writes (can add read replicas)
- Cassandra writes are fast and scale horizontally

**Future Enhancements**:
- Add caching layer (Redis) for fraud checks
- Implement saga pattern for distributed transactions
- Add monitoring with Prometheus/Grafana
- Add distributed tracing with OpenTelemetry
