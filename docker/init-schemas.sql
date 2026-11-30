-- Tự động tạo 3 schema tách biệt (Database-per-Service) khi khởi chạy Postgres Docker lần đầu
CREATE SCHEMA IF NOT EXISTS catalog;
CREATE SCHEMA IF NOT EXISTS orders;
CREATE SCHEMA IF NOT EXISTS delivery;
