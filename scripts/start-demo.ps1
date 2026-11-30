# Khởi động nhanh toàn bộ hệ thống Demo (PostgreSQL Docker + Env + Prisma Push/Seed + 4 Microservices)
$ErrorActionPreference = "Stop"

Write-Host "[1/5] Starting PostgreSQL 16 via Docker Compose..." -ForegroundColor Cyan
docker compose up -d

Write-Host "[2/5] Waiting for PostgreSQL to accept connections..." -ForegroundColor Cyan
Start-Sleep -Seconds 4

Push-Location backend

if (-not (Test-Path ".env")) {
    Write-Host "[3/5] Creating backend/.env from .env.example (local dev defaults)..." -ForegroundColor Yellow
    Copy-Item ".env.example" ".env"
}

if (-not (Test-Path "node_modules")) {
    Write-Host "[3/5] Installing npm dependencies in backend/..." -ForegroundColor Cyan
    npm install
}

Write-Host "[4/5] Generating Prisma client, pushing 3 schemas & seeding Mộc Bánh Mì D2C..." -ForegroundColor Cyan
npx prisma generate
npx prisma db push
npm run prisma:seed

Write-Host "[5/5] Building & starting 4 Microservices (Gateway:3000, Catalog:3001, Order:3002, Delivery:3003)..." -ForegroundColor Green
Write-Host "  -> 3PL Driver Simulator: http://localhost:3000/simulator" -ForegroundColor Yellow
Write-Host "  -> Health Check:         http://localhost:3000/health" -ForegroundColor Yellow
npm run build
npm run start:all
Pop-Location
