# Quick Start Script for Windows
# Initializes the platform infrastructure and creates Kafka topics

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Financial Transaction Platform Setup" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Start infrastructure
Write-Host "[1/4] Starting infrastructure (Redpanda, PostgreSQL, Cassandra)..." -ForegroundColor Yellow
docker compose up -d

Write-Host "Waiting for services to be healthy (this may take 30-60 seconds)..." -ForegroundColor Yellow
Start-Sleep -Seconds 30

# Check status
Write-Host ""
Write-Host "[2/4] Checking service status..." -ForegroundColor Yellow
docker compose ps

# Create Kafka topics
Write-Host ""
Write-Host "[3/4] Creating Kafka topics..." -ForegroundColor Yellow
docker exec -it redpanda rpk topic create transactions.incoming -p 6 -r 1
docker exec -it redpanda rpk topic create transactions.dlq -p 3 -r 1
docker exec -it redpanda rpk topic create fraud.decisions -p 6 -r 1

Write-Host ""
Write-Host "Verifying topics..." -ForegroundColor Yellow
docker exec -it redpanda rpk topic list

# Initialize Cassandra
Write-Host ""
Write-Host "[4/4] Initializing Cassandra keyspace and tables..." -ForegroundColor Yellow
$cassandraScript = @"
CREATE KEYSPACE IF NOT EXISTS fintech WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};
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
"@

$cassandraScript | docker exec -i cassandra cqlsh

Write-Host ""
Write-Host "========================================" -ForegroundColor Green
Write-Host "Setup Complete!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Green
Write-Host ""
Write-Host "Infrastructure is ready:" -ForegroundColor White
Write-Host "  - Redpanda Console:  http://localhost:8080" -ForegroundColor Cyan
Write-Host "  - PostgreSQL:        localhost:5432 (user: app, password: app, db: ledger)" -ForegroundColor Cyan
Write-Host "  - Cassandra:         localhost:9042 (keyspace: fintech)" -ForegroundColor Cyan
Write-Host ""
Write-Host "Next steps:" -ForegroundColor White
Write-Host "  1. Build shared module:  cd shared/tx-common && mvn clean install" -ForegroundColor Yellow
Write-Host "  2. Run services in separate terminals:" -ForegroundColor Yellow
Write-Host "     - cd services/transaction-ingestor && mvn spring-boot:run" -ForegroundColor Gray
Write-Host "     - cd services/ledger-service && mvn spring-boot:run" -ForegroundColor Gray
Write-Host "     - cd services/fraud-service && mvn spring-boot:run" -ForegroundColor Gray
Write-Host "     - cd services/recon-service && mvn spring-boot:run" -ForegroundColor Gray
Write-Host ""
Write-Host "  3. Submit a test transaction:" -ForegroundColor Yellow
Write-Host "     curl -X POST http://localhost:8081/api/v1/transactions -H 'Content-Type: application/json' -d '{\"idempotencyKey\":\"test-001\",\"customerId\":\"CUST-1001\",\"accountId\":\"ACC-9001\",\"type\":\"DEBIT\",\"amount\":\"125.50\",\"currency\":\"USD\",\"metadata\":{\"merchant\":\"AMAZON\"}}'" -ForegroundColor Gray
Write-Host ""
