# Design Decisions

This document captures key architectural and implementation decisions made during the design of the Financial Transaction Processing Platform.

---

## 1. PostgreSQL + Cassandra (CQRS Pattern)

### Decision
Use PostgreSQL as the source of truth and Cassandra for read projections.

### Rationale
- **PostgreSQL**: 
  - ACID transactions essential for financial ledger
  - Strong consistency guarantees
  - Proven reliability for financial systems
  - Excellent for complex queries and joins
  
- **Cassandra**:
  - Optimized for high-throughput writes
  - Fast reads with proper partition key design
  - Horizontal scalability
  - Good for time-series data (account activity timeline)

- **CQRS Pattern**:
  - Separate write model (PostgreSQL) from read model (Cassandra)
  - Optimizes each for its specific use case
  - Allows independent scaling

### Trade-offs
- **Complexity**: Dual-write pattern adds complexity
- **Eventual Consistency**: Cassandra may lag behind PostgreSQL
- **Mitigation**: Reconciliation service detects and fixes inconsistencies

### Alternatives Considered
- **PostgreSQL only**: Simpler, but harder to scale reads
- **Cassandra only**: Would compromise transactional guarantees
- **MongoDB**: Easier but less battle-tested for financial systems

---

## 2. Kafka Partition Key: accountId

### Decision
Use `accountId` as the Kafka message key for partitioning.

### Rationale
- **Ordering per account**: Financial operations on the same account must be ordered
- **No global ordering needed**: Transactions across different accounts can be processed in parallel
- **Load distribution**: Assuming even distribution of accounts, partitions get balanced load

### Trade-offs
- **Hot partitions**: If one account has very high volume, one partition could become hot
- **Mitigation**: In production, use consistent hashing or composite key (e.g., `accountId + region`)

### Alternatives Considered
- **Random partitioning**: Better load distribution but loses ordering guarantees
- **Customer ID**: Would group all customer's accounts together (not necessary)

---

## 3. Idempotency via Database Unique Constraint

### Decision
Enforce idempotency using PostgreSQL unique constraint on `idempotency_key`.

### Rationale
- **Database-enforced**: Constraint provides atomic check-and-insert
- **Race condition safe**: No application-level race conditions
- **Simple**: No distributed locks or external coordination needed
- **Correct**: Guarantees exactly-once semantics at business level

### Trade-offs
- **Database round-trip**: Every request checks database
- **Mitigation**: Fast index lookup, negligible overhead

### Alternatives Considered
- **Redis cache**: Faster but adds dependency and complexity
- **Kafka Streams**: More complex, requires Kafka Streams framework
- **Application-level lock**: Prone to race conditions

---

## 4. Manual Kafka Acknowledgment

### Decision
Use manual acknowledgment (`ack-mode: manual`) instead of auto-commit.

### Rationale
- **Transactional guarantee**: Only acknowledge after successful database write
- **At-least-once delivery**: Combined with idempotency = effectively exactly-once
- **Control**: Full control over when message is considered processed

### Trade-offs
- **Complexity**: Must manually call `acknowledgment.acknowledge()`
- **Failure handling**: Need careful error handling to avoid infinite retry loops

### Alternatives Considered
- **Auto-commit**: Simpler but could lose messages on crash after commit but before processing
- **Kafka transactions**: More complex, requires Kafka 0.11+, not always necessary

---

## 5. Retry with Exponential Backoff + DLQ

### Decision
Retry failed messages up to N times with exponential backoff, then send to DLQ.

### Rationale
- **Resilience**: Handles transient failures (network blips, temporary DB issues)
- **Backpressure**: Exponential backoff prevents overwhelming downstream systems
- **Observability**: DLQ provides visibility into persistent failures
- **Recovery**: DLQ replay allows manual intervention and reprocessing

### Configuration
- Max attempts: 5
- Base backoff: 500ms
- Pattern: 500ms, 1s, 2s, 4s, 8s

### Trade-offs
- **Latency**: Retries add latency to failed messages
- **Ordering**: Retry delays could cause out-of-order processing within partition
- **Mitigation**: Failures are rare in steady state; DLQ provides safety net

### Alternatives Considered
- **Immediate DLQ**: No retries, but transient errors would fail unnecessarily
- **Infinite retries**: Could block partition indefinitely
- **Circuit breaker**: Adds complexity, may not be needed for this scale

---

## 6. Amounts as String (No Floats)

### Decision
Represent monetary amounts as strings in JSON, parse as `BigDecimal` in Java.

### Rationale
- **Precision**: Avoid floating-point precision errors (0.1 + 0.2 ≠ 0.3)
- **Financial correctness**: Critical for money calculations
- **Industry standard**: Financial APIs typically use string representation

### Implementation
- JSON: `"amount": "125.50"` (string)
- Java: `BigDecimal amount = new BigDecimal(amountString)`
- Database: `NUMERIC(18, 2)` in PostgreSQL

### Trade-offs
- **Parsing overhead**: Minimal, negligible for this use case

### Alternatives Considered
- **Integer cents**: Common pattern but complicates currency handling
- **Float/Double**: Absolutely not for financial data

---

## 7. Event Schema Versioning

### Decision
Include `schemaVersion` field in all events.

### Rationale
- **Evolution**: Allows schema changes over time
- **Backward compatibility**: Consumers can handle multiple versions
- **Production-ready**: Shows awareness of long-term system evolution

### Future Extensions
- Schema registry (e.g., Confluent Schema Registry)
- Avro or Protobuf for strict schema validation

### Trade-offs
- **Overhead**: Adds one field to every message (minimal)

---

## 8. Fraud Detection: Rule-Based Engine

### Decision
Use simple rule-based fraud detection instead of ML model.

### Rationale
- **Simplicity**: Easy to understand and explain
- **Deterministic**: Predictable behavior
- **Fast**: Low latency, no model inference overhead
- **Demo-friendly**: Shows the pattern without ML infrastructure

### Rules Implemented
1. High amount threshold
2. Suspicious country check
3. Rapid repeated attempts
4. Baseline checks

### Trade-offs
- **Limited accuracy**: ML would be more sophisticated
- **Future path**: Replace with ML model when needed (same architecture)

### Production Enhancement
- Integrate ML model via API
- A/B test rules vs ML
- Feature store for ML features

---

## 9. No Service-to-Service Synchronous Calls

### Decision
Services communicate via Kafka events, not HTTP APIs.

### Rationale
- **Decoupling**: Services don't depend on each other's availability
- **Scalability**: Kafka handles backpressure and buffering
- **Resilience**: Temporary service outages don't cause cascading failures
- **Event-driven**: Natural fit for async processing

### Exception
`recon-service` reads from databases directly (operational tool, not critical path).

### Trade-offs
- **Latency**: Events add latency vs synchronous calls
- **Complexity**: Requires understanding event-driven patterns

### Alternatives Considered
- **Synchronous HTTP**: Simpler but creates tight coupling
- **gRPC**: Better performance but still synchronous

---

## 10. Spring Boot Framework

### Decision
Use Spring Boot 3.2 for all services.

### Rationale
- **Productivity**: Rapid development with minimal boilerplate
- **Ecosystem**: Excellent integration with Kafka, JPA, Actuator
- **Production-ready**: Built-in health checks, metrics, observability
- **Industry standard**: Widely used in Java microservices

### Trade-offs
- **Size**: Spring Boot apps are heavier than plain Java
- **Startup time**: ~30-60 seconds per service

### Alternatives Considered
- **Quarkus**: Faster startup, but less mature ecosystem
- **Micronaut**: Similar to Spring Boot, slightly faster
- **Plain Java**: More control but much more boilerplate

---

## 11. Monorepo Structure

### Decision
Use monorepo with all services in one repository.

### Rationale
- **Simplicity**: Easier for demo and learning
- **Shared code**: `tx-common` module shared across services
- **Atomic changes**: Changes across services can be made together

### Structure
```
fintech-tx-platform/
  services/
    transaction-ingestor/
    ledger-service/
    fraud-service/
    recon-service/
  shared/
    tx-common/
  docs/
  docker-compose.yml
```

### Trade-offs
- **Scaling complexity**: In large teams, monorepo can be challenging
- **Build time**: Full rebuild touches all services

### Production Consideration
Could split into separate repos per service with CI/CD pipelines.

---

## 12. Reconciliation Service

### Decision
Implement dedicated reconciliation service instead of embedding logic.

### Rationale
- **Separation of concerns**: Operational tool, not transactional
- **On-demand**: Reconciliation runs when needed, not in critical path
- **Observability**: Provides clear view of system health
- **Production pattern**: Common in financial systems

### Features
- Compare PostgreSQL vs Cassandra counts
- Detect missing records
- DLQ replay capability

### Trade-offs
- **Additional service**: One more thing to deploy and monitor
- **Value**: Essential for production confidence

---

## Summary

These design decisions prioritize:
1. **Correctness**: Financial accuracy above all
2. **Resilience**: Retry, DLQ, idempotency
3. **Observability**: Logging, metrics, reconciliation
4. **Scalability**: Kafka partitioning, Cassandra projections
5. **Production-readiness**: Patterns used in real financial systems

The system demonstrates understanding of distributed systems challenges and solutions appropriate for a financial transaction platform.
