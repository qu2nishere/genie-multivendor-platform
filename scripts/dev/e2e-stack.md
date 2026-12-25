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

Windows báo `ports are not available … forbidden by its access permissions` thì cổng đó đang bị hệ điều hành giữ (xem bằng
`netsh interface ipv4 show excludedportrange protocol=tcp`): đổi mọi cổng `5xxxx` trong `e2e.env` sang số khác, ví dụ `4xxxx`, và đổi theo ở
lệnh mục 2.

Biến môi trường thắng giá trị trong `.env` ở gốc repo, nên cấu hình máy dev không lọt vào. Trước khi chạy tiếp, kiểm dòng
`jdbc:postgresql://localhost:55432/genie` trong log khởi động: thấy cổng khác thì dừng lại.

Ảnh sản phẩm mẫu không nằm trong CSDL, tải lên một lần (cửa sổ khác, cũng nạp `e2e.env` như trên):

```bash
COMPOSE_PROJECT_NAME=genie-e2e bash scripts/seed/upload-assets.sh
```

Web (cửa sổ khác), dùng khi cần thao tác bằng tay:

```bash
cd web
PUBLIC_REAL_API="$(grep '^PUBLIC_REAL_API=' .env.example | cut -d= -f2)" PUBLIC_S3_URL=http://localhost:59000 \
INTERNAL_API_URL=http://localhost:18080/api/v1 PUBLIC_API_URL=http://localhost:18080/api/v1 npm run dev -- --port 4330
```

## 2. Chạy

```bash
BASE=http://localhost:18080 MAILPIT=http://localhost:58025 PG=genie-e2e-postgres-1 node scripts/dev/real-run.mjs
docker exec -i genie-e2e-postgres-1 psql -U genie -d genie < scripts/sql/ledger-reconciliation.sql   # mọi khối phải (0 rows)
```

Lệnh rút cần mã xác minh: mỗi phút xin được một mã, mỗi giờ tối đa 5 mã cho một email. Chạy lại liền tay thì luồng `WITHDRAW` tự chờ;
hết 5 mã thì đợi sang giờ sau.

Danh sách luồng, và cách mở mọi trang bằng trình duyệt: [kich-ban-quet-toan-dien.md](../../docs/kiem-thu/kich-ban-quet-toan-dien.md) mục 5 và 6.

## 3. Bật từng dịch vụ thật

Mỗi lần chỉ bật một dịch vụ, chạy xong trả về `stub`. Khóa điền thẳng vào `scripts/dev/e2e.env`, không gửi qua chat, không commit.
Ý nghĩa từng biến ở [cau-hinh-moi-truong.md](../../docs/cau-hinh-moi-truong.md).

| Dịch vụ | Đổi | Cần thêm |
|---|---|---|
| VNPay, SePay | `PAYMENT_MODE=http` | Khóa VNPay sandbox; `SEPAY_API_KEY` tự đặt. Muốn thử riêng một dịch vụ thì đặt `VNPAY_MODE` hoặc `SEPAY_MODE`. Không có địa chỉ công khai thì script tự gửi lại tin báo: chạy `VNPAY_SANDBOX`, hoặc `SEPAY_KEY=<cùng khóa> … SEPAY_WEBHOOK` |
| GHN, chỉ báo phí | `GHN_MODE=http` | Token; chạy luồng `FEES` với `GHN_REAL_SHOP_ID=<mã shop GHN>`. Tài khoản GHN mới không nhận khai giá trên 500.000đ: đặt `GHN_MAX_DECLARED_VALUE=500000` |
| GHN, tạo vận đơn | thêm `CARRIER_MODE`, `GHN_PICKUP_MODE` = `http` | **Token môi trường thử của GHN.** Dùng token thật là gọi shipper tới lấy hàng. Shop phải lưu lại kho vì kho mẫu dùng mã phường cũ |
| GHTK | `GHTK_MODE=http` | Token |
| Gemini | `GEMINI_MODE=http` | Khóa API. Admin còn phải bật kiểm duyệt bằng AI ở trang Kiểm duyệt; luồng `AI` tự bật |
| AI Worker | `AI_WORKER_MODE=http` | Xem mục 4 |

## 4. AI Worker và thẻ CCCD giả

Worker chạy trong container nên không hiểu `localhost` của máy. Dùng địa chỉ mạng nội bộ của máy (`ipconfig` hoặc `ip a`) cho cả kho tệp lẫn backend:

```bash
IP=192.168.1.10                                          # địa chỉ của máy bạn
scripts/fetch-models.sh                                  # mô hình KYC và PhoBERT, tải một lần
docker build -t genie-e2e-ai server-python
docker run -d --name genie-e2e-ai -p 58000:8000 -v "$PWD/server-python/models:/app/models:ro" \
  -e INTERNAL_TOKEN="$INTERNAL_TOKEN" -e BACKEND_URL=http://$IP:18080 -e STORAGE_ALLOWED_HOSTS=$IP:59000 genie-e2e-ai
```

Chạy lại backend với `AI_WORKER_MODE=http`, `AI_WORKER_URL=http://localhost:58000`, `MINIO_ENDPOINT` và `PUBLIC_S3_URL` cùng bằng `http://$IP:59000`.

Thẻ thử là thẻ giả do script vẽ ra. **Không dùng CCCD thật.**

```bash
cd server-python && PYTHONPATH=. .venv/bin/python ../scripts/dev/kyc-cards.py ../run/e2e/cards && cd ..
KYC_DIR=run/e2e/cards BASE=… MAILPIT=… PG=… node scripts/dev/real-run.mjs KYC SENTIMENT
```

Thẻ giả không có khuôn mặt nên hồ sơ tốt nhất cũng chỉ tới hàng chờ duyệt tay, không bao giờ được tự duyệt.

## 5. Tắt và xóa

```bash
docker compose -p genie-e2e --env-file scripts/dev/e2e.env -f deploy/docker-compose.local.yml down      # giữ dữ liệu
docker compose -p genie-e2e --env-file scripts/dev/e2e.env -f deploy/docker-compose.local.yml down -v   # xóa sạch để làm lại
docker rm -f genie-e2e-ai                                                                              # nếu có bật AI Worker
```

`-p genie-e2e` là phần giữ cho hai lệnh trên không chạm container của máy dev; đừng bỏ.
