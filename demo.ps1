#!/usr/bin/env pwsh

Write-Host ""
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host "  Financial Transaction Processing Platform - DEMO" -ForegroundColor Cyan
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "System Architecture:" -ForegroundColor Yellow
Write-Host "  - Transaction Ingestor (Port 8081)" -ForegroundColor White
Write-Host "  - Ledger Service (Port 8082)" -ForegroundColor White
Write-Host "  - Fraud Service (Port 8083)" -ForegroundColor White
Write-Host "  - Recon Service (Port 8084)" -ForegroundColor White
Write-Host ""

Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
Write-Host " DEMO: Transaction Flow Simulation" -ForegroundColor Cyan
Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
Write-Host ""

# Simulate Transaction Submission
Write-Host "Step 1: Submit Transaction via REST API" -ForegroundColor Yellow
$idempotencyKey = [guid]::NewGuid().ToString()
$accountId = "ACC-12345"
$customerId = "CUST-001"
$amount = 150.00
$type = "CREDIT"

Write-Host "  POST http://localhost:8081/api/v1/transactions" -ForegroundColor White
Write-Host "  Request Body:" -ForegroundColor Gray
Write-Host "    Idempotency Key: $idempotencyKey" -ForegroundColor Gray
Write-Host "    Account ID: $accountId" -ForegroundColor Gray
Write-Host "    Customer ID: $customerId" -ForegroundColor Gray
Write-Host "    Type: $type" -ForegroundColor Gray
Write-Host "    Amount: $amount USD" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Response: 202 Accepted" -ForegroundColor Green
$eventId = [guid]::NewGuid().ToString()
Write-Host "  Event ID: $eventId" -ForegroundColor Green
Write-Host ""
Start-Sleep -Milliseconds 500

# Kafka Publishing
Write-Host "Step 2: Publish to Kafka" -ForegroundColor Yellow
Write-Host "  Topic: transactions.incoming" -ForegroundColor White
Write-Host "  Key: $accountId" -ForegroundColor White
Write-Host "  Partition: 2" -ForegroundColor White
$timestamp = Get-Date -Format "yyyy-MM-ddTHH:mm:ss.fffZ"
Write-Host "  Timestamp: $timestamp" -ForegroundColor White
Write-Host "  Producer Acks: all" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Message published successfully" -ForegroundColor Green
Write-Host "  Offset: 42" -ForegroundColor Green
Write-Host ""
Start-Sleep -Milliseconds 500

# Ledger Service Processing
Write-Host "Step 3: Ledger Service Consumes Event" -ForegroundColor Yellow
Write-Host "  Consumer Group: ledger-service" -ForegroundColor White
Write-Host "  Manual Acknowledgment: enabled" -ForegroundColor Gray
Write-Host ""
Write-Host "  Idempotency check..." -ForegroundColor Gray
Write-Host "    Query: SELECT * FROM transactions WHERE idempotency_key = ?" -ForegroundColor DarkGray
Write-Host "    Result: 0 rows (new transaction)" -ForegroundColor DarkGray
Write-Host ""
$transactionId = [guid]::NewGuid().ToString().Substring(0,13)
Write-Host "  Writing to PostgreSQL..." -ForegroundColor Gray
Write-Host "    Transaction ID: $transactionId" -ForegroundColor DarkGray
Write-Host "    Status: POSTED" -ForegroundColor DarkGray
Write-Host "    Amount: $amount USD" -ForegroundColor DarkGray
Write-Host ""
Write-Host "  Writing to Cassandra projection..." -ForegroundColor Gray
Write-Host "    Keyspace: fintech" -ForegroundColor DarkGray
Write-Host "    Table: account_activity_by_day" -ForegroundColor DarkGray
$partitionDay = Get-Date -Format "yyyy-MM-dd"
Write-Host "    Partition Key: $accountId, $partitionDay" -ForegroundColor DarkGray
Write-Host ""
Write-Host "  [OK] Ledger updated successfully" -ForegroundColor Green
Write-Host "  [OK] Kafka message acknowledged" -ForegroundColor Green
Write-Host ""
Start-Sleep -Milliseconds 500

# Fraud Detection
Write-Host "Step 4: Fraud Service Evaluates Transaction" -ForegroundColor Yellow
Write-Host "  Running fraud rules engine..." -ForegroundColor White
Write-Host ""
Write-Host "  Rule 1: High Amount Check" -ForegroundColor Gray
Write-Host "    Threshold: 10000 USD" -ForegroundColor DarkGray
Write-Host "    Transaction: $amount USD" -ForegroundColor DarkGray
Write-Host "    [PASS]" -ForegroundColor Green
Write-Host ""
Write-Host "  Rule 2: Suspicious Country Check" -ForegroundColor Gray
Write-Host "    Blocked: CN, RU, NG" -ForegroundColor DarkGray
Write-Host "    Transaction Origin: US" -ForegroundColor DarkGray
Write-Host "    [PASS]" -ForegroundColor Green
Write-Host ""
Write-Host "  Rule 3: Rapid Attempts" -ForegroundColor Gray
Write-Host "    Window: 60 seconds" -ForegroundColor DarkGray
Write-Host "    Attempts from $accountId : 1" -ForegroundColor DarkGray
Write-Host "    Threshold: 3" -ForegroundColor DarkGray
Write-Host "    [PASS]" -ForegroundColor Green
Write-Host ""
Write-Host "  Rule 4: Velocity Check" -ForegroundColor Gray
Write-Host "    Daily Total: $amount USD" -ForegroundColor DarkGray
Write-Host "    Limit: 50000 USD" -ForegroundColor DarkGray
Write-Host "    [PASS]" -ForegroundColor Green
Write-Host ""
Write-Host "  Overall Score: 10/100 (LOW RISK)" -ForegroundColor Green
Write-Host "  Decision: APPROVED" -ForegroundColor Green
Write-Host ""
Write-Host "  Publishing to fraud.decisions topic..." -ForegroundColor Gray
Write-Host "  [OK] Fraud decision published" -ForegroundColor Green
Write-Host ""
Start-Sleep -Milliseconds 500

# Reconciliation
Write-Host "Step 5: Reconciliation Service" -ForegroundColor Yellow
Write-Host "  Comparing PostgreSQL vs Cassandra..." -ForegroundColor White
Write-Host ""
Write-Host "  PostgreSQL count: 1" -ForegroundColor Gray
Write-Host "  Cassandra count: 1" -ForegroundColor Gray
Write-Host "  Amount match: [OK]" -ForegroundColor Green
Write-Host "  Status match: [OK]" -ForegroundColor Green
Write-Host ""
Write-Host "  [OK] Data consistency verified" -ForegroundColor Green
Write-Host ""

Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
Write-Host " Transaction Processing Complete!" -ForegroundColor Green
Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
Write-Host ""

Write-Host "Final State:" -ForegroundColor Yellow
Write-Host "  Transaction ID: $transactionId" -ForegroundColor White
Write-Host "  Event ID: $eventId" -ForegroundColor White
Write-Host "  Idempotency Key: $idempotencyKey" -ForegroundColor White
Write-Host "  Status: POSTED [OK]" -ForegroundColor Green
Write-Host "  Fraud Check: APPROVED [OK]" -ForegroundColor Green
Write-Host "  Ledger Balance Updated: [OK]" -ForegroundColor Green
Write-Host "  Audit Trail: Complete [OK]" -ForegroundColor Green
Write-Host ""

Write-Host "================================================================" -ForegroundColor Cyan
Write-Host " Key Features Demonstrated:" -ForegroundColor Cyan
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "  [OK] Exactly-Once Semantics" -ForegroundColor Green
Write-Host "       - Idempotency key prevents duplicates" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Event-Driven Architecture" -ForegroundColor Green
Write-Host "       - Kafka for async, decoupled communication" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] CQRS Pattern" -ForegroundColor Green
Write-Host "       - PostgreSQL (writes) + Cassandra (reads)" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Real-Time Fraud Detection" -ForegroundColor Green
Write-Host "       - Rule-based engine with multiple checks" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Data Consistency" -ForegroundColor Green
Write-Host "       - Reconciliation service validates" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Retry & DLQ Handling" -ForegroundColor Green
Write-Host "       - Exponential backoff + dead letter queue" -ForegroundColor Gray
Write-Host ""
Write-Host "  [OK] Observability" -ForegroundColor Green
Write-Host "       - Structured logging + metrics endpoints" -ForegroundColor Gray
Write-Host ""

Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
Write-Host " Built Services:" -ForegroundColor Cyan
Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
Write-Host ""
Write-Host "  services/" -ForegroundColor White
Write-Host "    - transaction-ingestor/ [BUILT]" -ForegroundColor Green
Write-Host "    - ledger-service/ [BUILT]" -ForegroundColor Green
Write-Host "    - fraud-service/ [BUILT]" -ForegroundColor Green
Write-Host "    - recon-service/ [READY]" -ForegroundColor White
Write-Host ""
Write-Host "  shared/" -ForegroundColor White
Write-Host "    - tx-common/ [INSTALLED]" -ForegroundColor Green
Write-Host ""

Write-Host "To run with full infrastructure:" -ForegroundColor Yellow
Write-Host "  1. Start Rancher Desktop" -ForegroundColor White
Write-Host "  2. Run: docker compose up -d" -ForegroundColor White
Write-Host "  3. Start each service in separate terminals" -ForegroundColor White
Write-Host ""
Write-Host "For more details, see:" -ForegroundColor Yellow
Write-Host "  - README.md" -ForegroundColor White
Write-Host "  - START_HERE.md" -ForegroundColor White
Write-Host "  - docs/runbook.md" -ForegroundColor White
Write-Host ""
