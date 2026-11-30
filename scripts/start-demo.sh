#!/usr/bin/env bash
set -euo pipefail

echo "[1/5] Starting PostgreSQL 16 via Docker Compose..."
docker compose up -d

echo "[2/5] Waiting for PostgreSQL to accept connections..."
sleep 4

cd backend

if [ ! -f ".env" ]; then
  echo "[3/5] Creating backend/.env from .env.example (local dev defaults)..."
  cp .env.example .env
fi

if [ ! -d "node_modules" ]; then
  echo "[3/5] Installing npm dependencies in backend/..."
  npm install
fi

echo "[4/5] Generating Prisma client, pushing 3 schemas & seeding Mộc Bánh Mì D2C..."
npx prisma generate
npx prisma db push
npm run prisma:seed

echo "[5/5] Building & starting 4 Microservices (Gateway:3000, Catalog:3001, Order:3002, Delivery:3003)..."
echo "  -> 3PL Driver Simulator: http://localhost:3000/simulator"
echo "  -> Health Check:         http://localhost:3000/health"
npm run build
npm run start:all
