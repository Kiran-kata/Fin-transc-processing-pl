# Quick Start Guide

## Prerequisites Issue Detected

Docker Desktop is not currently accessible. To run this project, you need:

1. **Docker Desktop installed and running**
   - Download from: https://www.docker.com/products/docker-desktop
   - After installation, ensure it's running (check system tray)
   - Wait for Docker to fully start (WSL backend must be ready)

## Once Docker is Ready

### Step 1: Start Infrastructure

Open PowerShell as Administrator and run:

```powershell
cd "d:\Projects\Financial Transaction Processing Platform"
docker compose up -d
```

Wait 30-60 seconds for all services to be healthy.

### Step 2: Create Kafka Topics

```powershell
docker exec -it redpanda rpk topic create transactions.incoming -p 6 -r 1
docker exec -it redpanda rpk topic create transactions.dlq -p 3 -r 1
docker exec -it redpanda rpk topic create fraud.decisions -p 6 -r 1
```

### Step 3: Initialize Cassandra

```powershell
$cqlScript = "CREATE KEYSPACE IF NOT EXISTS fintech WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}; USE fintech; CREATE TABLE IF NOT EXISTS account_activity_by_day (account_id TEXT, day DATE, occurred_at TIMESTAMP, transaction_id TEXT, amount TEXT, type TEXT, status TEXT, PRIMARY KEY ((account_id, day), occurred_at)) WITH CLUSTERING ORDER BY (occurred_at DESC);"
$cqlScript | docker exec -i cassandra cqlsh
```

### Step 4: Build Shared Module

```powershell
cd shared\tx-common
mvn clean install
cd ..\..
```

### Step 5: Start Services (in 4 separate terminals)

**Terminal 1 - Transaction Ingestor:**
```powershell
cd services\transaction-ingestor
mvn spring-boot:run
```

**Terminal 2 - Ledger Service:**
```powershell
cd services\ledger-service
mvn spring-boot:run
```

**Terminal 3 - Fraud Service:**
```powershell
cd services\fraud-service
mvn spring-boot:run
```

**Terminal 4 - Recon Service:**
```powershell
cd services\recon-service
mvn spring-boot:run
```

## Test the System

Once all services are running:

```powershell
curl -X POST http://localhost:8081/api/v1/transactions -H "Content-Type: application/json" -d '{\"idempotencyKey\":\"test-001\",\"customerId\":\"CUST-1001\",\"accountId\":\"ACC-9001\",\"type\":\"DEBIT\",\"amount\":\"125.50\",\"currency\":\"USD\",\"metadata\":{\"merchant\":\"AMAZON\",\"country\":\"US\"}}'
```

## View Results

- **Redpanda Console:** http://localhost:8080
- **Check PostgreSQL:** `docker exec -it postgres psql -U app -d ledger -c "SELECT * FROM transactions;"`
- **Check Cassandra:** `docker exec -it cassandra cqlsh -e "SELECT * FROM fintech.account_activity_by_day;"`

## Troubleshooting

If Docker commands don't work:
1. Restart Docker Desktop
2. Open PowerShell as Administrator
3. Run: `wsl --shutdown` then restart Docker Desktop
4. Wait 2-3 minutes for full startup
