# Genie Platform

Sàn thương mại điện tử đa người bán — bản TLCN. Monorepo gồm:

| Thư mục | Nội dung |
|---|---|
| `server-spring/` | Backend — Spring Boot 3.3 / Java 21, modular monolith 11 module |
| `server-python/` | AI Worker — FastAPI: KYC (ONNX + OpenCV) + PhoBERT cảm xúc đánh giá |
| `web/` | Frontend — Astro SSR + React 19 islands + Tailwind |
| `deploy/` | Máy dev: Compose PostgreSQL / Redis / Silo / Mailpit. Production: Compose app + **AWS RDS + S3** (`deploy/aws/` — ADR 0010), Nginx, sao lưu |
| `scripts/` | Seed, tải mô hình, giả lập webhook, kiểm i18n / cờ API / tài liệu |
| `docs/` | [Bộ tài liệu dự án](docs/Document/README.md), [ADR](docs/adr/README.md), [kịch bản kiểm thử](docs/kiem-thu/README.md), file gọi API mẫu (`docs/api-tests/`), OpenAPI (`docs/openapi/`) |
| `plan/` | Kế hoạch từng đợt + bảng tiến độ |

Quy ước code, git, đặt tên: [TECH_STACK_VA_QUY_UOC.md](docs/Document/kien-thuc/TECH_STACK_VA_QUY_UOC.md). Mọi biến môi trường: [cau-hinh-moi-truong.md](docs/cau-hinh-moi-truong.md). Hướng dẫn chi tiết cho Windows + PowerShell: [huong-dan-chay-local.md](docs/huong-dan-chay-local.md).

## Chạy local trong 15 phút

Yêu cầu: Docker Desktop, **JDK 21** (bản 24 trở lên làm Lombok lỗi), Node.js 22. Python 3.12 chỉ cần khi chạy AI Worker thật.
Lệnh viết cho Git Bash / macOS / Linux, **đứng ở thư mục gốc repo**; bước 3 và 4 mỗi bước một cửa sổ riêng.

```bash
# 1. Công cụ gốc và biến môi trường (giá trị mẫu dùng được ngay, chưa cần khóa của bên nào)
npm install
cp .env.example .env
cp web/.env.example web/.env

# 2. Hạ tầng: PostgreSQL, Redis, Silo (kho tệp), Mailpit (hộp thư thử)
docker compose --env-file .env -f deploy/docker-compose.local.yml up -d

# 3. Backend: tự tạo bảng và nạp dữ liệu mẫu ở lần chạy đầu
(cd server-spring && ./mvnw spring-boot:run)

# 4. Web
(cd web && npm ci && npm run dev)

# 5. Ảnh mẫu (một lần, khi Docker đang chạy)
./scripts/seed/upload-assets.sh
```

Đăng nhập thử, mật khẩu chung `Genie@123`:

| Email | Vai |
|---|---|
| `mai.tran@gmail.com` | Người mua, chủ shop TechZone |
| `yen.dh@genie.example` | Admin |
| `phat.nt@genie.example` · `linh.tm@genie.example` · `truc.ht@genie.example` | Nhân viên kiểm duyệt · tài chính · chăm sóc khách |

| Dịch vụ | URL |
|---|---|
| Storefront | http://localhost:4321 |
| API | http://localhost:8080/api/v1 · Swagger UI http://localhost:8080/swagger-ui.html |
| Silo Console (kho tệp) | http://localhost:9001 |
| Mailpit (xem email OTP) | http://localhost:8025 |

**Cổng bị chiếm** (thường là 5432): đổi cổng trong `.env`, bảng biến ở [cau-hinh-moi-truong.md mục 4](docs/cau-hinh-moi-truong.md).

**Dịch vụ ngoài.** Mặc định máy dev giả lập VNPay, SePay, hãng vận chuyển, Gemini và AI Worker nên không cần khóa. Muốn gọi thật thì điền khóa và đổi công tắc trong `.env`:
`PAYMENT_MODE`, `CARRIER_MODE`, `GHN_MODE`, `GHTK_MODE`, `GHN_PICKUP_MODE`, `GEMINI_MODE`, `AI_WORKER_MODE` từ `stub` sang `http`.

AI Worker thật:

```bash
./scripts/fetch-models.sh
cd server-python && python -m venv .venv && .venv/bin/pip install -e ".[dev]"      # Windows: .venv/Scripts/pip
.venv/bin/uvicorn app.main:app --port 8000                                         # Windows: .venv/Scripts/uvicorn
```

Webhook đối tác khi dev: `cloudflared tunnel --url http://localhost:8080` hoặc `scripts/webhooks/*.http`.

## Xem giao diện không cần backend (dữ liệu giả)

Cách phụ, dùng khi chỉ sửa giao diện. Mỗi nhóm chức năng gọi backend khi tên cờ của nó có trong `PUBLIC_REAL_API`; còn lại lấy dữ liệu mẫu trong
trình duyệt. Muốn mọi thứ là dữ liệu mẫu: để `PUBLIC_USE_MOCK=true` và `PUBLIC_REAL_API=` trống trong `web/.env`, rồi `npm run dev`.

| Biến (`web/.env`) | Mặc định | Ý nghĩa |
|---|---|---|
| `PUBLIC_USE_MOCK` | `true` | `false`: mọi nhóm gọi API thật, bỏ qua `PUBLIC_REAL_API` |
| `PUBLIC_REAL_API` | rỗng (`.env.example` bật đủ) | Các nhóm gọi backend thật, cách nhau dấu phẩy |
| `PUBLIC_API_URL` | `http://localhost:8080/api/v1` | API gọi từ trình duyệt |
| `INTERNAL_API_URL` | = `PUBLIC_API_URL` | API gọi khi SSR (trong Docker: `http://backend:8080/api/v1`) |
| `PUBLIC_WEB_URL` | `http://localhost:4321` | Tên miền công khai — canonical, sitemap, Open Graph |
| `PUBLIC_S3_URL` | — | Ảnh / tệp trên Silo |

**Dữ liệu mẫu ở chế độ mock**

- Đăng nhập: `mai.tran@gmail.com` / mật khẩu `Genie@123`, mã OTP luôn là `123456`.
  Tài khoản này vừa là người mua vừa là chủ shop TechZone Official (`/seller`).
- `/admin` đăng nhập bằng Admin mẫu đủ 13 quyền. Muốn xem dưới quyền nhân viên: đặt
  `sessionStorage['genie.mock.staff_title']` = `MODERATOR` | `FINANCE_OFFICER` | `CS_SPECIALIST` rồi tải lại.
- Thay đổi (giỏ, đơn, địa chỉ, duyệt KYC…) giữ trong `sessionStorage` của tab (`genie.mock.*`) — đóng tab là về dữ liệu gốc.
- Theme storefront: `?theme=genie|classic|dongho|dongson|hoian|polymer|buudien|saigon|sleeve`.

**Thư viện giao diện `/dev/ui`** — mọi component `shared/ui` với đủ biến thể (nút, form, overlay,
thẻ sản phẩm, bộ thống kê). Chỉ có ở `npm run dev`; bản build trả 404.

**Lệnh kiểm tra**

| Lệnh | Việc |
|---|---|
| `npm run verify` | lint → `astro check` + `tsc` → Vitest → build → kiểm i18n và cờ API (cổng trước mỗi commit) |
| `npm run test` | Vitest (`src/**/*.test.ts`) |
| `node ../scripts/check-docs.mjs` | Tài liệu có khớp code không |
| `npm run test:e2e` | Playwright 360 px + 1440 px trên bản build production cổng 4322 (`E2E_DEV=1`: chạy trên dev server; `E2E_PORT`: đổi cổng) |

Quyết định kiến trúc: [`docs/adr/`](docs/adr/README.md).

## Quy trình nhóm

- Nhánh: `main` (bản phát hành), `develop` (tích hợp), `feature/<mo-ta>`, `bugfix/…`, `docs/…`, `release/vX.Y.Z`, `hotfix/…`.
- Commit: `<type>(<scope>): <subject> [#GNE-<số>]` — commitlint chặn khi sai.
- PR vào `develop`: CI xanh, ≥ 2 duyệt, gộp bằng merge commit.
- Release: tag `vX.Y.Z` trên `main` → `release.yml` build 3 image → `deploy.yml` triển khai VPS.
