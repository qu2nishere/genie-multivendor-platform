# Dựng môi trường chạy thử riêng

Môi trường này có CSDL, Redis, kho tệp, hộp thư và cổng riêng, nên không đụng dữ liệu máy dev đang dùng. Mọi lệnh chạy ở gốc repo,
trong Git Bash hoặc shell Linux / macOS.

| Thành phần | Cổng | Ghi chú |
|---|---|---|
| Postgres | 55432 | Container `genie-e2e-postgres-1`, CSDL `genie` |
| Redis | 56379 | |
| Kho tệp Silo | 59000 | Bảng điều khiển 59001 |
| Mailpit | 51025 (gửi), 58025 (xem thư) | Mọi mã xác minh nằm ở đây |
| Backend | 18080 | |
| Web | 4330 | Chỉ cần khi thử bằng trình duyệt |

## 1. Bật

```bash
cp scripts/dev/e2e.env.example scripts/dev/e2e.env      # e2e.env không commit
docker compose -p genie-e2e --env-file scripts/dev/e2e.env -f deploy/docker-compose.local.yml up -d

(cd server-spring && ./mvnw -q -DskipTests package)
set -a; . scripts/dev/e2e.env; set +a
mkdir -p run/e2e && cp server-spring/target/genie-backend-*.jar run/e2e/app.jar
java -jar run/e2e/app.jar                               # lần đầu tự tạo bảng và nạp dữ liệu mẫu
```

Biến môi trường thắng giá trị trong `.env` ở gốc repo, nên cấu hình máy dev không lọt vào. Trước khi chạy tiếp, kiểm dòng
`jdbc:postgresql://localhost:55432/genie` trong log khởi động: thấy cổng khác thì dừng lại.

Web (cửa sổ khác), dùng khi cần thao tác bằng tay:

```bash
cd web
INTERNAL_API_URL=http://localhost:18080/api/v1 PUBLIC_API_URL=http://localhost:18080/api/v1 npm run dev -- --port 4330
```

## 2. Chạy

```bash
BASE=http://localhost:18080 MAILPIT=http://localhost:58025 PG=genie-e2e-postgres-1 node scripts/dev/real-run.mjs
docker exec -i genie-e2e-postgres-1 psql -U genie -d genie < scripts/sql/ledger-reconciliation.sql   # mọi khối phải (0 rows)
```

Lệnh rút cần mã xác minh, mỗi phút chỉ xin được một mã. Chạy lại script liền tay thì luồng `WITHDRAW` tự chờ.

## 3. Bật từng dịch vụ thật

Mỗi lần chỉ bật một dịch vụ, chạy xong trả về `stub`. Khóa điền thẳng vào `scripts/dev/e2e.env`, không gửi qua chat, không commit.
Ý nghĩa từng biến ở [cau-hinh-moi-truong.md](../../docs/cau-hinh-moi-truong.md).

| Dịch vụ | Đổi | Cần thêm |
|---|---|---|
| VNPay, SePay | `PAYMENT_MODE=http` | Khóa sandbox; địa chỉ công khai để nhận IPN và webhook. Hai dịch vụ dùng chung công tắc này |
| GHN | `CARRIER_MODE`, `GHN_MODE`, `GHN_PICKUP_MODE` = `http` | Token, mã shop; shop lưu lại kho để có mã kho thật |
| GHTK | `GHTK_MODE=http` | Token |
| Gemini | `GEMINI_MODE=http` | Khóa API |
| AI Worker | `AI_WORKER_MODE=http` | Chạy `server-python` với cùng `INTERNAL_TOKEN` |

## 4. Tắt và xóa

```bash
docker compose -p genie-e2e --env-file scripts/dev/e2e.env -f deploy/docker-compose.local.yml down      # giữ dữ liệu
docker compose -p genie-e2e --env-file scripts/dev/e2e.env -f deploy/docker-compose.local.yml down -v   # xóa sạch để làm lại
```

`-p genie-e2e` là phần giữ cho hai lệnh trên không chạm container của máy dev; đừng bỏ.
