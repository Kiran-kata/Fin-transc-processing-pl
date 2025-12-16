# Running Without Docker - Local Installation Guide

This guide shows how to run the Financial Transaction Processing Platform using locally installed software instead of Docker.

## Required Software

### 1. PostgreSQL 16
**Download:** https://www.postgresql.org/download/windows/

**Installation:**
1. Download and install PostgreSQL 16
2. During installation, set password to: `app`
3. Default port: 5432

**Setup:**
```sql
-- Open pgAdmin or psql
CREATE USER app WITH PASSWORD 'app';
CREATE DATABASE ledger OWNER app;
GRANT ALL PRIVILEGES ON DATABASE ledger TO app;
```

### 2. Apache Cassandra 4.1
**Download:** https://cassandra.apache.org/download/

**Alternative (Easier):** DataStax Astra (Free cloud-based Cassandra)
- https://www.datastax.com/products/datastax-astra

**Local Setup:**
1. Download Apache Cassandra 4.1
2. Extract to `C:\cassandra`
3. Set `JAVA_HOME` to Java 11 or 17
4. Start: `C:\cassandra\bin\cassandra.bat`

**Initialize Schema:**
```sql
-- Connect with cqlsh
cqlsh

-- Run these commands:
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
```

### 3. Apache Kafka or Redpanda

**Option A: Kafka with KRaft (No Zookeeper)**

**Download:** https://kafka.apache.org/downloads

**Setup:**
1. Download Kafka 3.6+
2. Extract to `C:\kafka`
3. Generate cluster ID:
   ```powershell
   cd C:\kafka
   .\bin\windows\kafka-storage.bat random-uuid
   ```
4. Format storage (use the UUID from above):
   ```powershell
   .\bin\windows\kafka-storage.bat format -t YOUR-UUID -c .\config\kraft\server.properties
   ```
5. Start Kafka:
   ```powershell
   .\bin\windows\kafka-server-start.bat .\config\kraft\server.properties
   ```

**Create Topics:**
```powershell
cd C:\kafka

.\bin\windows\kafka-topics.bat --create --topic transactions.incoming --partitions 6 --bootstrap-server localhost:9092
.\bin\windows\kafka-topics.bat --create --topic transactions.dlq --partitions 3 --bootstrap-server localhost:9092
.\bin\windows\kafka-topics.bat --create --topic fraud.decisions --partitions 6 --bootstrap-server localhost:9092
```

**Option B: Redpanda (Simpler)**

**Download:** https://github.com/redpanda-data/redpanda/releases
- Download Windows binary
- Or use WSL: `curl -1sLf 'https://dl.redpanda.com/install.sh' | sudo bash`

### 4. Kafka UI (Optional but Recommended)

**Download:** https://github.com/provectus/kafka-ui/releases

Run:
```powershell
java -jar kafka-ui.jar --spring.config.additional-location=application.yml
```

**application.yml:**
```yaml
kafka:
  clusters:
    - name: local
      bootstrapServers: localhost:9092
```

Access at: http://localhost:8080

## Running the Services

### 1. Build Shared Module
```powershell
cd "d:\Projects\Financial Transaction Processing Platform\shared\tx-common"
mvn clean install
```

### 2. Start All Services (in 4 separate PowerShell windows)

**Terminal 1 - Transaction Ingestor (Port 8081):**
```powershell
cd "d:\Projects\Financial Transaction Processing Platform\services\transaction-ingestor"
mvn spring-boot:run
```

**Terminal 2 - Ledger Service (Port 8082):**
```powershell
cd "d:\Projects\Financial Transaction Processing Platform\services\ledger-service"
mvn spring-boot:run
```

**Terminal 3 - Fraud Service (Port 8083):**
```powershell
cd "d:\Projects\Financial Transaction Processing Platform\services\fraud-service"
mvn spring-boot:run
```

**Terminal 4 - Recon Service (Port 8084):**
```powershell
cd "d:\Projects\Financial Transaction Processing Platform\services\recon-service"
mvn spring-boot:run
```

## Testing

### Submit a Transaction
```powershell
curl -X POST http://localhost:8081/api/v1/transactions `
  -H "Content-Type: application/json" `
  -d '{"idempotencyKey":"test-001","customerId":"CUST-1001","accountId":"ACC-9001","type":"DEBIT","amount":"125.50","currency":"USD","metadata":{"merchant":"AMAZON","country":"US"}}'
```

### Check PostgreSQL
```sql
-- In psql or pgAdmin
SELECT * FROM transactions ORDER BY created_at DESC LIMIT 10;
SELECT * FROM ledger_entries ORDER BY created_at DESC LIMIT 10;
```

### Check Cassandra
```sql
-- In cqlsh
USE fintech;
SELECT * FROM account_activity_by_day WHERE account_id = 'ACC-9001';
```

### View Kafka Messages
If using Kafka UI: http://localhost:8080

Or command line:
```powershell
cd C:\kafka
.\bin\windows\kafka-console-consumer.bat --bootstrap-server localhost:9092 --topic transactions.incoming --from-beginning
```

## Simplified Alternative: Cloud Services

If local installation is too complex, use free cloud services:

1. **PostgreSQL:** ElephantSQL (https://www.elephantsql.com/) - Free tier
2. **Cassandra:** DataStax Astra (https://www.datastax.com/products/datastax-astra) - Free tier
3. **Kafka:** Confluent Cloud (https://confluent.cloud/) - Free tier

Update the `application.yml` files in each service with cloud connection strings.

## Quick Install Script (Chocolatey)

If you have Chocolatey installed:

```powershell
# Install Chocolatey if not installed
Set-ExecutionPolicy Bypass -Scope Process -Force
[System.Net.ServicePointManager]::SecurityProtocol = [System.Net.ServicePointManager]::SecurityProtocol -bor 3072
iex ((New-Object System.Net.WebClient).DownloadString('https://community.chocolatey.org/install.ps1'))

# Install software
choco install postgresql16 -y
choco install apache-kafka -y
choco install openjdk17 -y
```

## Recommendation

For the easiest setup:
1. Install **Rancher Desktop** (Docker Desktop alternative): https://rancherdesktop.io/
2. Rancher Desktop provides Docker-compatible CLI
3. Then use the original docker-compose.yml

Or use **Podman Desktop**: https://podman-desktop.io/
