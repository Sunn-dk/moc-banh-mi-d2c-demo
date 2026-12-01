# Mộc Bánh Mì · Nền Tảng Đặt Món D2C & Điều Phối Giao Hàng 3PL Tự Động

Đồ án môn **Phát triển Ứng dụng Di động (TDTU 503074)**.  
Hệ thống gồm **4 NestJS Microservices** + **Android Native App (Kotlin + Jetpack Compose)** mô phỏng trọn vẹn quy trình bán hàng trực tiếp cho quán bánh mì:
- **Khách hàng:** Duyệt thực đơn không cần đăng nhập (Guest Browse) -> gợi ý món Signature & gợi ý chọn món theo ngân sách -> tùy biến cỡ ổ/nhân thêm/ghi chú -> tự động tách dòng giỏ hàng theo cấu hình (`configHash` SHA-256) -> Giao tận nơi (báo giá km) hoặc Ghé quán lấy (`0đ` ship) -> chọn/sửa nhiều vị trí, **Đặt hộ người khác (SĐT khác)** & **Hẹn giờ đặt/nhận bánh** -> theo dõi lộ trình tài xế & đặt lại y hệt.
- **Bếp & Chủ quán (KDS):** Chuông báo đơn mới realtime, phiếu bếp `#XXXX` kèm khung giờ hẹn, cảnh báo lưu ý chế biến & đồng hồ `MM:SS`, nút 1 chạm bật/tắt món hết hàng, công tắc Mở / Quán bận hẹn giờ / Đóng cửa, từ chối kèm **hoàn tiền 100% tự động**, và bảng so sánh cước 3PL (**Simulator / AhaMove / Lalamove**) gửi đơn sang tài xế.
- **Giao diện Sáng / Tối / Tự động** đổi trực tiếp trong mục **Tài khoản & Thiết lập**.

---

## 1. Cấu trúc Repository

```text
.
├── docker-compose.yml                      # PostgreSQL 16 + khởi tạo 3 schema tách biệt
├── docker/init-schemas.sql                 # CREATE SCHEMA catalog, orders, delivery
├── backend/                                # 4 Microservices (NestJS 11 + Prisma 6 + Socket.IO + Vitest)
│   ├── .env.example                        # Cấu hình mẫu chạy ngay với Simulator nội bộ
│   ├── prisma/                             # Multi-schema Prisma (catalog | orders | delivery) & seed.ts
│   ├── src/shared/                         # 5 Pure Domain Engines, JWT/RBAC Guards, Internal HTTP Client
│   ├── src/services/
│   │   ├── api-gateway/                    # Port 3000: Reverse Proxy, Socket.IO Hub, Web /simulator
│   │   ├── catalog-service/                # Port 3001: Auth, Store 3-Tier Schedule, Menu/Stock, Vouchers
│   │   ├── order-service/                  # Port 3002: Smart Cart, Pricing, Orders/KDS, Refund, Reviews
│   │   └── delivery-service/               # Port 3003: 3PL Adapter (AhaMove/Lalamove/Simulator), Webhooks
│   └── test/                               # Vitest unit & integration tests
├── android-app/                            # Android Native App (Kotlin + Jetpack Compose Material 3)
│   └── app/src/main/java/com/tdtu/bunrieud2c/
│       ├── domain/                         # CartConfigSignature, GeoDeliveryEstimator, AuthValidator
│       ├── data/local/                     # Room Database + SessionManager (Guest locations & contacts)
│       ├── data/remote/                    # Retrofit 2 + Moshi (KSP) + OkHttp + Socket.IO Client
│       ├── data/repository/                # Repository Pattern (Single Source of Truth)
│       ├── worker/                         # WorkManager (MenuSyncWorker, OrderWatchWorker)
│       ├── notification/                   # Notification Channels (Chuông Bếp & Rung Khách)
│       └── ui/                             # Jetpack Compose screens (Customer Menu/Cart/Orders/Hub & KDS)
├── docs/D2C_FnB_Postman_Collection.json    # Bộ collection kiểm thử API qua Gateway :3000
└── scripts/
    ├── start-demo.ps1                      # Script 1 chạm cho Windows PowerShell
    └── start-demo.sh                       # Script 1 chạm cho macOS / Linux / Git Bash
```

---

## 2. Yêu cầu Cài đặt Trên Máy Clone

- **Docker Desktop** (chạy PostgreSQL 16 container `d2c_fnb_postgres`)
- **Node.js 20+** & `npm`
- **Android Studio** (JDK 17+ / JBR đi kèm) hoặc **ADB** nếu cài file APK có sẵn trong **GitHub Releases**

---

## 3. Hướng dẫn Clone & Chạy Mượt Trong 2 Phút

### Bước 1: Clone & Bật Backend (1 lệnh duy nhất)
```bash
git clone https://github.com/Sunn-dk/moc-banh-mi-d2c-demo.git
cd moc-banh-mi-d2c-demo
```

- **Windows (PowerShell):** Mở Docker Desktop trước, rồi chạy:
  ```powershell
  .\scripts\start-demo.ps1
  ```
- **macOS / Linux / Git Bash:**
  ```bash
  bash ./scripts/start-demo.sh
  ```

Script tự động: bật PostgreSQL Docker -> copy `backend/.env.example` sang `backend/.env` nếu chưa có -> chạy `npm install` -> đẩy 3 schema Prisma & nạp dữ liệu mẫu *Mộc Bánh Mì* -> build & khởi chạy đủ 4 services tại port `3000–3003`.

*(Nếu nhóm bạn có file `.env` / `PRIVATE_TEAM_HANDOFF.md` gửi riêng để test key 3PL sandbox, hãy chép đè vào `backend/.env` trước khi chạy `npm run start:all`.)*

Kiểm tra nhanh trên trình duyệt:
- Mesh Health: `http://localhost:3000/health`
- **Web giả lập Tài xế 3PL:** `http://localhost:3000/simulator`
- Swagger từng Service: `http://localhost:3001/docs`, `http://localhost:3002/docs`, `http://localhost:3003/docs`

### Bước 2: Chạy Ứng dụng Android (Máy ảo hoặc Điện thoại thật)

#### Cách A — Mở source trong Android Studio (Khuyên dùng)
1. Chọn **File > Open...** -> trỏ đúng vào thư mục **`android-app`** (không mở thư mục cha).
2. Chờ Gradle Sync hoàn tất -> chọn Emulator (Android API 26+) hoặc cắm điện thoại bật **USB Debugging** -> bấm **Run (`Shift + F10`)**.

#### Cách B — Cài nhanh file `.apk` dựng sẵn (không cần mở Android Studio)
Tải file `.apk` mới nhất từ mục **Releases** của repo, rồi cài qua ADB:
```bash
adb install -r -d -g moc-banh-mi-v1.4.0-debug.apk
```

#### Cấu hình kết nối Server từ App Android
- **Android Emulator:** tự trỏ sẵn `http://10.0.2.2:3000/`.
- **Điện thoại thật qua cáp USB (khuyên dùng):** chạy lệnh sau trên laptop để chuyển tiếp cổng:
  ```bash
  adb reverse tcp:3000 tcp:3000
  ```
- **Điện thoại thật qua Wi-Fi cùng mạng:** vào icon **Tài khoản & Thiết lập** (góc trên phải app) -> **Cấu hình nâng cao (API Gateway URL)** -> nhập `http://<IP_LAN_LAPTOP>:3000/` -> **Lưu**. *(Đảm bảo Windows Firewall cho phép inbound TCP port `3000`.)*

### Bước 3: Thao tác Test Nhanh Các Vai Trò Demo
Mở icon **Tài khoản & Thiết lập** (góc trên phải):
- Bấm **`Khách hàng`** hoặc **`Bếp & Chủ quán`** ở mục *Chuyển nhanh vai trò Demo* để đăng nhập 1 chạm mà không cần nhớ mật khẩu.
- Thử chuyển **Giao diện hiển thị (`Sáng` / `Tối` / `Tự động`)**, đặt món -> tách dòng giỏ hàng -> chuyển sang tab **`Vị trí & SĐT`** để sửa địa chỉ / đặt hộ người khác -> sang **Bếp & Chủ quán** nhận đơn & gọi tài xế -> đẩy trạng thái giao hàng tại `http://localhost:3000/simulator`.

---

## 4. Chạy Kiểm thử Tự động

```bash
# Backend Vitest (15 tests: Cart hash, Pricing/Voucher, Store 3-Tier Schedule, State Machine, SLA, Webhook Idempotency)
cd backend && npm test

# Android JUnit 4 Unit Tests
cd android-app && ./gradlew :app:testDebugUnitTest
```
