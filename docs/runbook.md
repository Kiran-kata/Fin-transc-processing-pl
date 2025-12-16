# Runbook

Operations guide for running and managing the Financial Transaction Processing Platform.

---

## Prerequisites

- Docker Desktop (for Redpanda, PostgreSQL, Cassandra)
- Java 17 or higher
- Maven 3.8+ (or use `./mvnw` wrapper)

---

## Initial Setup

### 1. Start Infrastructure

```bash
# Start all infrastructure services
docker compose up -d

# Verify all services are healthy
docker compose ps
```

Expected output:
```
NAME                COMMAND                  SERVICE             STATUS              PORTS
cassandra          "docker-entrypoint.s…"    cassandra           running (healthy)   0.0.0.0:9042->9042/tcp
postgres           "docker-entrypoint.s…"    postgres            running (healthy)   0.0.0.0:5432->5432/tcp
redpanda           "redpanda start --ov…"    redpanda            running (healthy)   0.0.0.0:9092->9092/tcp, 0.0.0.0:8082->8082/tcp
redpanda-console   "/app/console"            redpanda-console    running             0.0.0.0:8080->8080/tcp
```

### 2. Create Kafka Topics

```bash
# Create transactions.incoming topic (6 partitions)
docker exec -it redpanda rpk topic create transactions.incoming -p 6 -r 1

# Create transactions.dlq topic (3 partitions)
docker exec -it redpanda rpk topic create transactions.dlq -p 3 -r 1

# Create fraud.decisions topic (6 partitions)
docker exec -it redpanda rpk topic create fraud.decisions -p 6 -r 1

# Verify topics
docker exec -it redpanda rpk topic list
```

### 3. Initialize Cassandra Keyspace and Tables

```bash
# Connect to Cassandra
docker exec -it cassandra cqlsh

# Run these commands in cqlsh:
CREATE KEYSPACE IF NOT EXISTS fintech 
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};

USE fintech;

CREATE TABLE IF NOT EXISTS account_activity_by_day (
    account_id TEXT,
    day DATE,
    occurred_at TIMESTAMP,
    transaction_id TEXT,
    amount TEXT,
    type TEXT,
    status TEXT,
    PRIMARY KEY ((account_id, day), occurred_at)
) WITH CLUSTERING ORDER BY (occurred_at DESC);

# Exit cqlsh
exit;
```

### 4. Build Shared Module

```bash
# Build and install tx-common to local Maven repository
cd shared/tx-common
mvn clean install
cd ../..
```

---

## Running Services

Open 4 terminal windows and run each service:

### Terminal 1: transaction-ingestor
```bash
cd services/transaction-ingestor
./mvnw spring-boot:run
```
**Port**: 8081

### Terminal 2: ledger-service
```bash
cd services/ledger-service
./mvnw spring-boot:run
```
**Port**: 8082

### Terminal 3: fraud-service
```bash
cd services/fraud-service
./mvnw spring-boot:run
```
**Port**: 8083

### Terminal 4: recon-service
```bash
cd services/recon-service
./mvnw spring-boot:run
```
**Port**: 8084

**Startup Time**: ~30-60 seconds per service

---

## Verification & Testing

### 1. Check Service Health

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
curl http://localhost:8083/actuator/health
curl http://localhost:8084/actuator/health
```

All should return: `{"status":"UP"}`

### 2. Submit a Test Transaction

```bash
curl -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{
    "idempotencyKey": "test-001",
    "customerId": "CUST-1001",
    "accountId": "ACC-9001",
    "type": "DEBIT",
    "amount": "125.50",
    "currency": "USD",
    "metadata": {"merchant": "AMAZON", "country": "US"}
  }'
```

**Expected Response**:
```json
{
  "accepted": true,
  "eventId": "...",
  "status": "RECEIVED",
  "receivedAt": "..."
}
```

### 3. Verify in Redpanda Console

Open: http://localhost:8080

- Navigate to **Topics** → **transactions.incoming**
- You should see 1 message
- Check **fraud.decisions** topic for fraud analysis result

### 4. Verify in PostgreSQL

```bash
docker exec -it postgres psql -U app -d ledger
```

```sql
-- Check transaction was recorded
SELECT * FROM transactions ORDER BY created_at DESC LIMIT 1;

-- Check ledger entry
SELECT * FROM ledger_entries ORDER BY created_at DESC LIMIT 1;

-- Check processed events
SELECT * FROM processed_events ORDER BY processed_at DESC LIMIT 1;

\q
```

### 5. Verify in Cassandra

```bash
docker exec -it cassandra cqlsh
```

```cql
USE fintech;

SELECT * FROM account_activity_by_day 
WHERE account_id = 'ACC-9001' 
LIMIT 10;

exit;
```

### 6. Test Idempotency

Submit the **same** transaction again (same `idempotencyKey`):

```bash
curl -X POST http://localhost:8081/api/v1/transactions \
  -H "Content-Type: application/json" \
  -d '{
    "idempotencyKey": "test-001",
    "customerId": "CUST-1001",
    "accountId": "ACC-9001",
    "type": "DEBIT",
    "amount": "125.50",
    "currency": "USD",
    "metadata": {"merchant": "AMAZON", "country": "US"}
  }'
```

Check PostgreSQL - there should still be only **1** transaction with `idempotency_key = 'test-001'`

---

## Operations

### Viewing Logs

Each service logs to stdout. Watch for:
- `INFO` level for normal operations
- `WARN` for retries
- `ERROR` for failures

**Example log patterns**:
```
ledger-service: "Processing transaction event: {eventId}"
ledger-service: "Idempotent hit for idempotencyKey: {key}"
fraud-service: "Rule triggered: HIGH_AMOUNT"
```

### Monitoring Consumer Lag

```bash
# Check consumer group lag
docker exec -it redpanda rpk group describe ledger-service
docker exec -it redpanda rpk group describe fraud-service
```

### Handling DLQ Messages

#### View DLQ Messages

Check Redpanda Console: http://localhost:8080 → Topics → **transactions.dlq**

#### Replay DLQ Messages

```bash
curl -X POST "http://localhost:8084/api/v1/recon/replay/dlq?limit=100"
```

**Response**:
```json
{
  "replayed": 42,
  "status": "success"
}
```

### Running Reconciliation

```bash
# Generate reconciliation report for today
FROM=$(date -u +"%Y-%m-%dT00:00:00Z")
TO=$(date -u +"%Y-%m-%dT23:59:59Z")

curl "http://localhost:8084/api/v1/recon/report?from=$FROM&to=$TO"
```

**Example Output**:
```json
{
  "timeRange": "2025-12-15T00:00:00Z to 2025-12-15T23:59:59Z",
  "postgresCount": 1542,
  "cassandraCount": 1538,
  "missingInCassandra": 4,
  "status": "WARNING"
}
```

**Actions by Status**:
- `CLEAN`: No action needed
- `WARNING`: Investigate missing records, may be eventual consistency delay
- `CRITICAL`: Immediate investigation required

---

## Troubleshooting

### Service won't start - "Port already in use"

**Problem**: Another process is using the port

**Solution**:
```bash
# Windows - find process on port
netstat -ano | findstr :8081
taskkill /PID <pid> /F

# Or change port in application.yml
```

### "Unable to connect to Kafka"

**Problem**: Redpanda not ready

**Solution**:
```bash
docker compose restart redpanda
# Wait 10 seconds
docker compose ps
```

### "PostgreSQL connection timeout"

**Problem**: PostgreSQL not healthy or connection pool exhausted

**Solution**:
```bash
docker compose restart postgres
# Or check connection pool settings in application.yml
```

### "Cassandra connection refused"

**Problem**: Cassandra takes longer to start (can be 30-60 seconds)

**Solution**:
```bash
# Wait for healthy status
docker compose ps cassandra

# Check logs
docker compose logs cassandra

# Restart if needed
docker compose restart cassandra
```

### Messages stuck in DLQ

**Problem**: Persistent failures (validation errors, schema issues)

**Investigation**:
1. Check DLQ messages in Redpanda Console
2. Read `classification` field:
   - `TRANSIENT`: Safe to replay
   - `PERMANENT`: Needs manual fix
3. Review `errorMessage` for root cause

**Solution**:
```bash
# For transient errors, replay
curl -X POST "http://localhost:8084/api/v1/recon/replay/dlq?limit=100"

# For permanent errors, fix data and replay
```

### High consumer lag

**Problem**: Processing slower than ingestion

**Investigation**:
```bash
docker exec -it redpanda rpk group describe ledger-service
```

**Solutions**:
- Increase `spring.kafka.listener.concurrency` in application.yml
- Check database performance
- Review logs for slow queries

---

## Shutdown

### Stop Services

Press `Ctrl+C` in each terminal running a service

### Stop Infrastructure

```bash
# Stop containers
docker compose down

# Stop and remove volumes (clean slate)
docker compose down -v
```

---

## Performance Tuning

### Increase Kafka Consumer Concurrency

Edit `services/ledger-service/src/main/resources/application.yml`:

```yaml
spring:
  kafka:
    listener:
      concurrency: 6  # Increase from 3
```

### Increase PostgreSQL Connection Pool

Edit `services/ledger-service/src/main/resources/application.yml`:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20  # Increase from 10
```

### Tune Retry Behavior

Edit `services/ledger-service/src/main/resources/application.yml`:

```yaml
retry:
  maxAttempts: 3     # Decrease for faster DLQ routing
  backoffMs: 1000    # Increase for less aggressive retries
```

---

## Metrics & Observability

### Prometheus Metrics

All services expose metrics at:
- http://localhost:8081/actuator/prometheus
- http://localhost:8082/actuator/prometheus
- http://localhost:8083/actuator/prometheus
- http://localhost:8084/actuator/prometheus

**Key Metrics**:
- `kafka_consumer_records_consumed_total`
- `kafka_producer_records_sent_total`
- `hikari_connections_active`
- `http_server_requests_seconds`

### Future: Grafana Dashboards

To add Grafana:
1. Add Prometheus and Grafana to `docker-compose.yml`
2. Configure Prometheus to scrape service endpoints
3. Import Spring Boot dashboard in Grafana

---

## Backup & Recovery

### Backup PostgreSQL

```bash
docker exec postgres pg_dump -U app ledger > ledger_backup.sql
```

### Restore PostgreSQL

```bash
cat ledger_backup.sql | docker exec -i postgres psql -U app -d ledger
```

### Backup Cassandra

```bash
docker exec cassandra nodetool snapshot fintech
```

---

## Production Considerations

Before going to production, consider:

1. **Security**:
   - Change default passwords
   - Enable TLS for Kafka, PostgreSQL, Cassandra
   - Add authentication/authorization

2. **High Availability**:
   - Run Kafka with replication factor > 1
   - Use PostgreSQL with replication
   - Deploy Cassandra with multiple nodes

3. **Monitoring**:
   - Set up Prometheus + Grafana
   - Configure alerting (PagerDuty, Slack)
   - Add distributed tracing (Jaeger, Zipkin)

4. **Data Retention**:
   - Configure Kafka topic retention
   - Implement archival strategy for old transactions

5. **Load Testing**:
   - Use JMeter or Gatling to test throughput
   - Verify system can handle peak load

6. **Disaster Recovery**:
   - Regular backups
   - Test restore procedures
   - Document runbook updates
