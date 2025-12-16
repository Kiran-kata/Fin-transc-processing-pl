#!/usr/bin/env pwsh

Write-Host "=== Starting Financial Transaction Platform (Local Mode) ===" -ForegroundColor Cyan
Write-Host ""

# Set Java home if needed
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
if (-not (Test-Path $env:JAVA_HOME)) {
    Write-Host "Looking for Java 17..." -ForegroundColor Yellow
    $javaCmd = Get-Command java -ErrorAction SilentlyContinue
    if ($javaCmd) {
        Write-Host "Using system Java: $($javaCmd.Path)" -ForegroundColor Green
    } else {
        Write-Host "ERROR: Java 17 not found. Please install Java 17." -ForegroundColor Red
        exit 1
    }
}

# Navigate to project root
$projectRoot = $PSScriptRoot
Set-Location $projectRoot

Write-Host "Step 1: Building shared module..." -ForegroundColor Yellow
Set-Location "$projectRoot\shared\tx-common"
mvn clean install -DskipTests
if ($LASTEXITCODE -ne 0) {
    Write-Host "ERROR: Failed to build tx-common" -ForegroundColor Red
    exit 1
}
Write-Host "✓ Shared module built" -ForegroundColor Green
Write-Host ""

Write-Host "Step 2: Building all services..." -ForegroundColor Yellow

$services = @(
    "transaction-ingestor",
    "ledger-service",
    "fraud-service"
)

foreach ($service in $services) {
    Write-Host "  Building $service..." -ForegroundColor Gray
    Set-Location "$projectRoot\services\$service"
    mvn clean package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        Write-Host "ERROR: Failed to build $service" -ForegroundColor Red
        exit 1
    }
}
Write-Host "✓ All services built" -ForegroundColor Green
Write-Host ""

Set-Location $projectRoot

Write-Host "=== Build Complete ===" -ForegroundColor Cyan
Write-Host ""
Write-Host "To run the services, execute in separate terminals:" -ForegroundColor Yellow
Write-Host ""
Write-Host "Terminal 1 - Kafka (using testcontainers):" -ForegroundColor White
Write-Host "  cd services\transaction-ingestor" -ForegroundColor Gray
Write-Host "  mvn spring-boot:run -Dspring-boot.run.profiles=local" -ForegroundColor Gray
Write-Host ""
Write-Host "Terminal 2 - Ledger Service:" -ForegroundColor White
Write-Host "  cd services\ledger-service" -ForegroundColor Gray
Write-Host "  mvn spring-boot:run -Dspring-boot.run.profiles=local" -ForegroundColor Gray
Write-Host ""
Write-Host "Terminal 3 - Fraud Service:" -ForegroundColor White
Write-Host "  cd services\fraud-service" -ForegroundColor Gray
Write-Host "  mvn spring-boot:run -Dspring-boot.run.profiles=local" -ForegroundColor Gray
Write-Host ""
