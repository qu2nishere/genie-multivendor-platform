# CLAUDE.md — Ngữ cảnh làm việc cho repo `genie-multivendor-platform`

> Đọc file này trước khi làm bất cứ việc gì. Mục tiêu: không phải đọc lại toàn bộ codebase / tài liệu.
> Cập nhật lần cuối: 2026-12-25 (plan đồng bộ toàn diện `plan/2026-12-24/dong-bo-toan-dien/`).
> Khi thay đổi lớn (xong một plan, đổi quy ước, thêm ADR) → **cập nhật mục 2 và mục 9 của file này**.

## 0. Dự án là gì

**Genie** — sàn TMĐT đa người bán (multi-vendor), bản **TLCN** (tiểu luận chuyên ngành), nhóm 4 người.
Phạm vi: **87 use case · 11 phân hệ · 16 tác nhân**. Số bảng, enum, API hiện tại: khối số liệu đầu `docs/Document/README.md`.
Bản mở rộng sau là DATN (206 UC) — chỉ được **thêm**, không đổi tên bảng / cột / enum / mã UC (NFR-12).

Ba bề mặt giao diện: **Storefront** (người mua) · **Seller Center** `/seller/*` · **Admin Portal** `/admin/*`.

## 1. Bản đồ repo

| Thư mục | Nội dung |
|---|---|
| `web/` | Astro 5 SSR + React 19 |
| `server-spring/` | Backend, modular monolith 11 module + `common` |
| `server-python/` | AI Worker: KYC, cảm xúc đánh giá |
| `deploy/` | Compose máy dev / production, Nginx, AWS, sao lưu |
| `docs/Document/` | Bộ tài liệu dự án (SRS, API_SPEC, ENTITY, policy…); bảng "cần gì mở file nào" ở mục 8 |
| `docs/adr/`, `docs/kiem-thu/`, `docs/api-tests/` | Quyết định kiến trúc; kịch bản kiểm thử tay; file gọi API mẫu |
| `plan/<ngày>/<chủ đề>/` | Kế hoạch + bảng tiến độ |
| `scripts/` | Seed, phép kiểm i18n / cờ API / tài liệu, SQL đối soát |

Repo trên GitHub: `qu2nishere/genie-multivendor-platform`. Tài liệu tham chiếu trong code ghi kiểu `TECH_STACK mục 8`, `TS 5.2`,
`Document_Vi 3.7.1`, `API_SPEC 6.1`, `ENTITY.md quy ước 9`, `plan G10.08`, `D3` — tra ở bảng mục 8 bên dưới.

## 2. Hiện trạng

| Phần | Trạng thái |
|---|---|
| Nghiệp vụ | Cả 11 phân hệ đã có backend thật và đã nối web. Tiến độ từng use case (GD / BE / Test / Nối / Chạy): `docs/Document/CHECKLIST_TIEN_DO_UC.md` — phần lớn việc còn lại là **chạy tay trên giao diện** (cột Chạy), làm theo `docs/kiem-thu/toan-dien/` |
| Dữ liệu giả ở web | Vẫn giữ để xem giao diện khi không có backend và cho Playwright. Nhóm nào gọi thật do cờ `PUBLIC_REAL_API` quyết định; `web/.env.example` đã bật đủ |
| AI Worker | KYC (QR, MRZ, khuôn mặt) và PhoBERT chạy thật với `AI_WORKER_MODE=http`; `stub` không cần worker |
| Dịch vụ ngoài | Chạy thật khi có khóa: VNPay, SePay, GHN, GHTK (phí), Gemini, Google. **Luôn giả lập**: ViettelPost, J&T, tra tên chủ tài khoản ngân hàng. **Chưa chạy thật**: đăng nhập Zalo (code xong, Zalo đòi tên miền thật). Không làm đăng nhập Apple |
| Production | Chạy trên EC2 + RDS + S3 (ADR 0010) từ `v0.1.0` (2026-12-18), có dữ liệu mẫu nên phải giữ `GENIE_SEED_DEMO=true`; thanh toán và tạo vận đơn để `stub`. Đẩy tag `v*` → `release.yml` xanh thì `deploy.yml` **tự chạy**: cập nhật `deploy/.env` trên máy chủ trước khi đẩy tag |
| Chạy thật | Mọi luồng đã chạy tự động với backend thật 2026-12-25, còn phần cần khóa hoặc tài khoản cá nhân: `docs/kiem-thu/ket-qua-chay-that.md`. Chạy lại: `scripts/dev/e2e-stack.md`, `scripts/dev/real-run.mjs` |
| CI | `ci.yml`: backend, web, ai-worker, tài liệu, tiêu đề PR. **Playwright không nằm trong CI**: chạy tay `npm run test:e2e` |

**Migration:** đổi schema bằng file `V<n+1>` mới, xem số lớn nhất trong `server-spring/src/main/resources/db/migration/`; sửa `ENTITY.md` trước.

### Các plan đã làm (cần biết vì sao code như vậy thì mở)

| Ngày | Plan | Nội dung chính |
|---|---|---|
| 11-11 | `web/plan_chuyen_giao_dien.md` | Chuyển prototype sang Astro + React; nguyên tắc R1–R19 |
| 11-14 | `auth.md`, `server-spring/implement-entity.md` | Phân hệ AUTH; toàn bộ entity và `V1`–`V13` |
| 11-16 | `README.md` (nhiều plan) | Nhật ký hệ thống, banner, Điểm Genie, yêu thích, theo dõi shop, mở shop & KYC, AI Worker, seed |
| 11-17 | `server-spring/plan_tim_kiem_va_trang_san_pham.md` | Tìm kiếm FTS + trigram, trang sản phẩm, gợi ý, trang shop |
| 11-19, 11-24 | `b1.md`, `b2.md`, `server-spring/plan_hoan_thien_b1_b2_b3.md` | Nhân viên & quyền, danh mục & thuộc tính, lọc nâng cao, hết hạn đình chỉ |
| 11-21 | `db/plan_seed_tu_excel.md` | Sinh dữ liệu mẫu từ Excel |
| 11-25 | `server-spring/plan_gio_hang_checkout_c2.md` | C2: giỏ, checkout, giữ hàng, phí ship |
| 11-26 | `c1.md`, `server-spring/` | C1 đăng sản phẩm + Gemini; thông báo, chat, voucher |
| 11-28 → 12-06 | `README.md`, `server-spring/`, `server-python/` | C3 thanh toán & ký quỹ, C4 vận chuyển, C5 sau giao hàng, C6 khuyến mãi khi mua, C7 đánh giá, C8 trả hàng, C9 ví & rút tiền, C10 báo cáo, C11 email |
| 12-18 | `hoan-hang-cho-xu-ly.md` | Đơn giao thất bại chờ shop quyết định |
| 12-22 | `code/`, `docs/`, `so-cai/` | Policy tiền 2.2 và 2.3: ship shop chịu, nợ shop, hàng thất lạc, trả trùng, tất toán, đối soát sổ cái |
| 12-23 | `ra-soat/` | Voucher 3 cấp ngành, nhật ký danh mục, hoa hồng riêng của shop, API công khai còn thiếu |
| 12-23 | `quet-toan-dien/` | Lớp nổi, ô ngày, phân trang, đổi email, địa chỉ khách sau SSR, chỉ mục khóa ngoại, đồng bộ tài liệu, chạy thật |
| 12-24 | `dong-bo-toan-dien/` | Shop bị khóa, tự hủy đơn trễ bàn giao, chữ trên giao diện, trang chính sách, đồng bộ tài liệu, bộ kịch bản 87 use case |

Plan mới đặt ở `plan/<yyyy-mm-dd>/<chủ đề>/`: `plan_*.md` có mã task, `progress_*.md` là bảng tick + nhật ký.

## 3. Lệnh hay dùng

```bash
# gốc repo
npm install                                   # husky + commitlint + lint-staged
cp .env.example .env                          # biến máy dev (profile local + CSDL) — docs/cau-hinh-moi-truong.md
docker compose --env-file .env -f deploy/docker-compose.local.yml up -d   # postgres, redis, silo, mailpit (genie / changeme); cổng đổi được qua .env

# web/ (Node 22)
npm run dev          # http://localhost:4321 ; /dev/ui = thư viện component (chỉ dev)
npm run verify       # CỔNG BẮT BUỘC trước commit: lint → astro check + tsc → vitest → build → check-i18n → cờ API → chữ trên giao diện
npm run test         # vitest (src/**/*.test.ts)
npm run test:e2e     # playwright trên bản build cổng 4322 (E2E_DEV=1 chạy trên dev server)
node ../scripts/i18n-lookup.mjs   # tra bản dịch

# server-spring/ (JDK 21)
./mvnw spring-boot:run   # JDK 21 (JDK 24+ làm Lombok lỗi); profile local lấy từ .env
./mvnw verify        # unit + Testcontainers + ArchUnit

# dữ liệu mẫu (máy dev — scripts/seed/README.md): backend profile local tự nạp khi GENIE_SEED_DEMO=true
scripts/seed/seed.sh --docker      # nạp lại R__seed_demo + db/seed vào Postgres Docker (Windows: seed.ps1 -Docker)
scripts/seed/upload-assets.sh      # ảnh mẫu sản phẩm / banner lên Silo

# tài liệu
node scripts/check-docs.mjs                       # tài liệu ↔ code; --write sinh lại khối số liệu
python scripts/sync-usecase-status.py --write     # checklist → câu Hiện trạng trong Usecase.md + Excel

# server-python/ (Python 3.12)
./scripts/fetch-models.sh && cd server-python && python -m venv .venv && .venv/bin/pip install -e ".[dev]"
.venv/bin/uvicorn app.main:app --port 8000
```

Mock: đăng nhập `mai.tran@gmail.com` / `Genie@123`, OTP luôn `123456` (vừa là người mua vừa chủ shop TechZone).
`/admin` = Admin đủ 13 quyền; xem dưới quyền nhân viên: `sessionStorage['genie.mock.staff_title']` =
`MODERATOR | FINANCE_OFFICER | CS_SPECIALIST`. Trạng thái mock giữ ở `sessionStorage['genie.mock.*']`.
Theme: `?theme=genie|classic|dongho|dongson|hoian|polymer|buudien|saigon|sleeve`.

## 4. Git & commit (commitlint CHẶN khi sai)

- Nhánh: `main` (phát hành) · `develop` (tích hợp, nhánh mặc định làm việc) · `feature/GNE-<số>-<mo-ta>` ·
  `bugfix/…` · `docs/…` · `ci/…` · `chore/…` · `release/vX.Y.Z` · `hotfix/…` — chữ thường, gạch nối; chưa có mã Jira thì bỏ `GNE-<số>`.
- Plan nhiều giai đoạn: mỗi giai đoạn một nhánh, nhánh sau tách từ nhánh trước, gộp vào `develop` lần lượt.
- Commit: `<type>(<scope>)!: <subject> [#GNE-<số>]`
  - `type`: feat · fix · perf · refactor · test · docs · build · ci · chore · revert
  - `scope` (cố định, `commitlint.config.cjs`): auth · catalog · order · payment · vendor · shipping · promotion ·
    social · support · notification · admin · common · web · seller-ui · admin-ui · ai-worker · db · deploy · deps · release · api
  - `subject`: **tiếng Anh**, mệnh lệnh, **chữ thường**, không dấu chấm cuối; header ≤ 100 ký tự. **Body cũng viết tiếng Anh** (toàn bộ nội dung commit bằng tiếng Anh).
  - Chưa có mã Jira thì bỏ `[#GNE-…]` (lịch sử hiện tại đều bỏ).
- PR vào `develop`, merge commit, CI xanh, ≥ 2 duyệt, PR ≤ ~400 dòng. Release: tag `vX.Y.Z` trên `main`.
- **Không** `--no-verify`, không `--author`. Một commit = một thay đổi logic, build được, test xanh.
- Ví dụ: `feat(seller-ui): add voucher and flash sale screens`, `fix(web): resolve hydration issue on cart`.

**Quy trình commit / PR khi làm cùng Claude (bắt buộc):**
1. **Chỉ đưa lệnh `git commit` khi người dùng yêu cầu** — làm xong việc thì báo kết quả, không tự đưa lệnh commit, không tự commit / push.
2. Khi được yêu cầu: chia commit theo từng thay đổi logic, `git add` đúng từng file (không `git add .`), mỗi lệnh có chú thích `#` tiếng Việt giải thích commit dùng để làm gì; nội dung commit (tiêu đề + body) bằng tiếng Anh.
3. Tác giả commit là người dùng (`Khoa18062005`). **Không** thêm dòng `Co-Authored-By: Claude`, `Claude-Session` hay bất kỳ dấu vết AI nào vào commit / PR.
4. **Đưa lệnh commit xong mới hỏi lại** người dùng có cần tạo nội dung PR không — chỉ viết nội dung PR khi người dùng đồng ý. PR luôn vào `develop` (không phải `main`), theo mẫu `.github/pull_request_template.md`, tiêu đề PR đúng chuẩn commit (CI kiểm bằng commitlint).

**Tài liệu đi cùng code (bắt buộc):**
- Đổi API, bảng, mã lỗi, luật tiền, biến môi trường… thì sửa tài liệu trong cùng PR; bảng "đổi gì thì sửa file nào" và nơi gốc của từng thông tin ở `docs/Document/README.md`.
- Không chép số bảng, enum, API, use case sang tài liệu khác; số nằm ở khối sinh tự động đầu file đó (`node scripts/check-docs.mjs --write`).
- Use case mới hoặc luồng mới → thêm ca vào `docs/kiem-thu/toan-dien/` và sửa bảng phủ ở README của bộ đó; phép kiểm so use case, API, mã lỗi và số ca.
- `node scripts/check-docs.mjs` phải xanh trước khi báo xong; CI chặn PR khi lệch.

**Cập nhật tiến độ sau mỗi việc (bắt buộc):**
1. Xong một task trong plan đang chạy (`progress_*.md`) → tick task, cập nhật bảng **Tiến độ** đầu file và ghi một dòng **Nhật ký** (ngày, việc đã làm, mã commit / PR).
2. Nếu việc đó làm xong (hoặc xong một phần) một **lớp** của use case liên quan — GD / BE / Test / Nối / Chạy — thì cập nhật luôn `docs/Document/CHECKLIST_TIEN_DO_UC.md` theo đúng *Quy trình cập nhật* ở mục 0 của file đó: đổi ô `☐` → `☑` (một phần `◐`, ghi phần thiếu ở dòng chữ nhỏ), cột **Trạng thái**, số liệu **mục 1. Tổng quan** + bảng *Tiến độ theo phân hệ*, mục 3 (việc còn lại), một dòng **mục 5. Nhật ký**.
3. Chạy `python scripts/sync-usecase-status.py --write` để chép trạng thái sang `Usecase.md` và `Quản Lý UseCase.xlsx`; không sửa tay hai nơi đó.
4. Chỉ tick **Chạy** khi người dùng đã tự thao tác trên giao diện với hệ thống thật và báo đúng; UC chỉ **✅ Đã triển khai** khi đủ 5 lớp.

## 5. Quy ước FRONTEND `web/` (Astro 5 SSR + React 19 islands + Tailwind 3, TS strict)

**Kiểu trang** (mỗi màn đúng 1 kiểu):
- Storefront công khai → **SSR + islands**; dữ liệu lấy trong frontmatter `.astro` qua `features/<x>/server.ts` hoặc `index.ts`.
- Trang người mua cần đăng nhập (giỏ, checkout, đơn, tài khoản, chat) → **SSR khung + 1 island lớn `client:load`**, `noindex`.
- `/seller/*`, `/admin/*` → **SPA** `client:only="react"` (`src/app/{seller,admin}/` : `SellerApp`, `routes.tsx` lazy, `nav.ts`, `KycGate`, `RequirePermission`).
- Hydrate: tĩnh = không JS · `client:load` (cần ngay) · `client:idle` (yêu thích, theo dõi) · `client:visible` (dưới màn đầu).

**Khuôn một feature** `src/features/<x>/` — 4 tầng, đặt tên file giống nhau:
```
domain/          <x>.types.ts · <x>.rules.ts (hàm thuần) · <x>.schema.ts (zod) · <x>.rules.test.ts
infrastructure/  <x>.dto.ts (snake_case đúng API) · <x>.mock.ts · <x>.mapper.ts (DTO⇄domain) · <x>.api.ts · <x>.storage.ts
application/     use<X>.ts (TanStack Query) · <x>.store.ts (nanostores) · <luồng>.ts
ui/              <X>Page.tsx (island/màn) · <Khối>.tsx · <Khối>.astro
index.ts         API công khai DUY NHẤT cho feature khác / pages / app
server.ts        (tùy) export component .astro cho trang SSR — .tsx không được import
```
Thứ tự làm: types → rules + test → dto → mock → mapper → api → application → ui → index.ts → gắn pages/routes → khóa i18n.

**Luật phụ thuộc** (ESLint `boundaries` + `no-restricted-imports` chặn):
`ui → application → domain ← infrastructure`; `ui` không gọi thẳng `infrastructure`; `domain` chỉ import `shared/lib` +
`shared/auth/permissions.ts`; feature khác chỉ qua `features/<x>/index.ts|server.ts` (import sâu bị chặn);
dùng chung ≥ 2 feature → `shared/`; `shared/` **không** import `features/`.

**Mẫu `*.api.ts`** (ADR 0003) — chữ ký hàm là bản cuối, thân rẽ nhánh mock:
```ts
export async function fetchCart(): Promise<CartLine[]> {
  if (isMocked('cart')) { await mockDelay(); return toCartLines(toCartDto(db.get())); }
  return toCartLines(await api.get<CartDto>('/me/cart'));
}
```
`shared/api/mock.ts`: `USE_MOCK`, `mockDelay`, `mockOk`, `mockFail('GNE-…')`, `mockState('<tên>', seed)`, `paginateCursor`.
Hàm mới dùng `isMocked('<cờ>')`, không dùng thẳng `USE_MOCK`. Dữ liệu mock dùng chung nhiều feature: `shared/api/mock/{seed,seller,admin,banners,activity,placed}.ts`.
HTTP: `shared/api/http.ts` (`api.get/post…`, Bearer, refresh 1 lần khi 401, `idempotencyKey`), SSR: `server-http.ts`.
Tải tệp: `shared/api/upload.ts` (presigned PUT → Silo → gửi `object_key` trong request nghiệp vụ).

**Trạng thái:** server data = TanStack Query · chia sẻ giữa island = nanostores · form = react-hook-form + zod
(`shared/lib/zodResolver.ts`) · phiên = `shared/auth/session.ts` (token trong bộ nhớ) · trình duyệt = `shared/lib/storage.ts`
(tiền tố `genie.`). Quyền: `shared/auth/permissions.ts` (13 mã + preset theo chức danh) — FE chỉ ẩn/hiện.

**i18n:** mọi chuỗi qua `t()` (`useT()` trong island, `createT(Astro.locals.lang)` trong .astro). Khóa
`<feature>.<màn>.<ý nghĩa>`; dùng chung `common.action.*`, `common.state.*`, `common.label.*`; lỗi `errors.GNE-*`;
khung `layout.*`. Thêm khóa ở `vi.json` **phải** thêm ở `en.json` (check-i18n chặn). Từ kỹ thuật và viết tắt bị `scripts/check-wording.mjs` chặn: dùng tên trong `docs/tu-dien-giao-dien.md`, thật cần thì khai `ALLOWED` kèm lý do. Tiền / ngày qua `shared/lib/format.ts`.

**CSS (ADR 0002):** component mới viết **utility Tailwind** theo token (`styles/tokens.css` → `tailwind.config.ts`), không
màu / px cứng. Lớp `tr-*` (storefront, `styles/storefront/*.css`, `@layer components`) và `dash-*` (`styles/dash.css`) giữ CSS.
`themes.css` không bọc `@layer`. Mọi màn mới kiểm tương phản ở **cả 9 theme** (ADR 0001).
Icon: `shared/ui/icon` (`<Icon name=…>`, kiểu `IconName`) — **không** thêm thư viện icon (ADR 0004).
UI kit: `shared/ui` (Button, Input, DateField / DateTimeField / DateRangeField, Modal, DataTable, Price, ProductCard, Voucher, Tabs…), `shared/ui/dash` (StatTile, TimeChart…), Danh sách dài: bảng dùng `usePagedQuery` + `TablePager` (trang và bộ lọc nằm trên URL), danh sách của khách dùng `useCursorList` + `LoadMore`; không gọi `size: 50` rồi bỏ các trang sau. Màn có bộ lọc: `useUrlFilters`, `DateRangeFilter`, `ClearFilters`, `EmptyList` (câu báo "chưa có" khác "lọc không ra"). Khung Seller / Admin: `app/SideNav.tsx`, màn ≤ 768 px là ngăn kéo. ESLint chặn `<select>` và ô ngày thô ngoài `shared/ui`; trang mới thêm đường dẫn vào `tests/e2e/pages.spec.ts`.
`shared/ui/brand` (GenieLogo, GenieCoin, ThemePicker).

**SEO / HTML (R14–R19):** link thật `<a href>` (không onClick điều hướng); nội dung cần index phải có trong HTML SSR;
mỗi trang 1 `<h1>`; ảnh có alt/width/height; 404 thật; slug sai → 301; trang sản phẩm có JSON-LD Product + BreadcrumbList
(`layouts/partials/SeoHead.astro`, `shared/lib/seo.ts`). Route `kebab-case`, sản phẩm `/p/{slug}-{id}`.

**Không làm (ADR 0005):** phần chỉ để trình diễn của prototype (dock đèn thần, tweaks panel, DemoBox, PREVIEW_ROLES,
công tắc kịch bản mock). Không `any`. Không biến toàn cục `window.LZ*`.

## 6. Quy ước BACKEND `server-spring/` (Java 21, Spring Boot 3.3.5, modular monolith)

- Package: `com.genie.<module>.<feature>.<layer>`; 11 module = `auth catalog order payment vendor shipping promotion social support notification admin` + `common` (shared kernel).
- Tầng: `api` (controller, DTO `record` `*Request/*Response`, mapper) → `application` (`*Service` mở `@Transactional`, `*Facade` cửa cho module khác, listener, **port** interface) → `domain` (`@Entity` = rich domain model, enum, Spring Data repo) ← `infra` (adapter: VNPay, GHN, Gemini, Silo (S3), AI Worker). `event/` = record sự kiện công khai (chỉ ID + giá trị). Feature chỉ tạo tầng cần.
- Giữa module: **chỉ** `*Facade` + `event/` + DTO facade trả; FK sang module khác lưu `Long xxxId`; không vòng phụ thuộc (ArchUnit trong `ModuleBoundaryTest`).
- Tiền / tồn / Điểm / suất Flash Sale xử lý **trong transaction chính**; `@Async @TransactionalEventListener(AFTER_COMMIT)` chỉ cho thông báo, email, cache, gọi AI, thống kê.
- Entity: Lombok `@Getter @Setter @Builder @NoArgsConstructor(PROTECTED) @AllArgsConstructor`, **không `@Data`**; PK `BIGINT GENERATED ALWAYS AS IDENTITY`; tiền `NUMERIC(19,2)`/`BigDecimal` (cấm float/double); thời gian `TIMESTAMPTZ`/`OffsetDateTime`; enum `@Enumerated(STRING)` + `VARCHAR CHECK`; JSON `JSONB` (`*Json`); `@Version` trên 10 bảng nóng; snapshot dữ liệu giao dịch; sổ cái chỉ ghi thêm.
- Migration Flyway viết tay từ `ENTITY.md`; `ddl-auto=validate`; **không sửa migration đã merge** → `V<n+1>__mo_ta.sql`. Tên: bảng snake_case số nhiều (ngoại lệ `financial_ledger`, `vendor_shipping_config`), `idx_<bảng>_<cột>`, `uk_<bảng>_<ý nghĩa>`, `fk_<bảng>_<bảng đích>`.
- API: `/api/v1/{public|me|seller|admin|internal}/…`, JSON **snake_case**, vỏ `ApiResponse{code:"SUCCESS",status,message,data,meta}`, lỗi `GNE-<MIỀN>-<HTTP><STT>` (danh mục Document_Vi 3.7.1 / API_SPEC 15), validation → `422 GNE-VAL-4220`, `Idempotency-Key` bắt buộc cho checkout / thanh toán / rút / hoàn (Redis SET NX 24h; Redis lỗi → 503), phân trang cursor, tiền = số nguyên VND, `@Operation(summary="UC-XXX-NN …")`.
- Bảo mật: JWT HS256 15 phút, refresh 7 ngày băm SHA-256 xoay vòng (cookie HttpOnly), Argon2id, `@PreAuthorize` 13 mã quyền, kiểm sở hữu (IDOR) ở service, rate limit Redis.
- Đồng thời: `UPDATE … WHERE còn >= ?` + `@Version`; ví shop `FOR UPDATE` + `balanceHash` HMAC; cron `FOR UPDATE SKIP LOCKED`; IPN/webhook idempotent; Return URL chỉ hiển thị.
- Test: `*Test` = unit, `*IT` = tích hợp (Testcontainers PG + Redis); 5 kịch bản tiền bắt buộc (TECH_STACK 14).

## 7. Quy ước AI Worker `server-python/` & từ ngữ

- FastAPI, chỉ nhận header token nội bộ; `POST /kyc/verify` → callback `PATCH /api/v1/internal/kyc/{id}/result`;
  `POST /sentiment` → `PATCH /api/v1/internal/reviews/{id}/sentiment`. Tiền xử lý PhoBERT giống lúc huấn luyện.
- **Thương hiệu:** "Genie"; điểm thưởng **"Điểm Genie / Điểm"** (không "Xu"); **"Chính hãng" / "Shop Chính Hãng"** (không "Mall");
  mã lỗi `GNE-*` (không `LZD-*`); mã đơn `TR-yyyyMMdd-NNNNNN`; chuyển khoản `TR{id}`, hoàn `TRRF{id}`, rút `TRWD{id}`.
  Tên kỹ thuật cũ (`UserCoin`, `isMall`) giữ nguyên.
- Tham số nghiệp vụ: hoa hồng 3,5–8% theo ngành (mặc định 5%); voucher 3 tầng Shop → Sàn → Freeship (chỉ sàn phát hành freeship), Shop+Sàn ≤ 85% từng dòng,
  tiền hàng còn lại của phiên ≥ 1.000đ; VNPay từ 5.000đ, VietQR từ 1.000đ;
  Điểm 1 = 1₫, tối đa 50% sau voucher; escrow giữ 7 ngày sau DELIVERED; giữ hàng 15 phút; KYC risk < 30 tự duyệt,
  30–69 người duyệt, ≥ 70 từ chối; rút tối thiểu 100.000đ; khiếu nại 7 ngày, shop phản hồi 48h.
- Hoa hồng: API nhận / trả **phần trăm** (`5.5`), CSDL lưu **phân số** (`0.0550`, `CommissionRates.toPercent / toFraction`).
  Tỷ lệ áp dụng cho một ngành luôn lấy qua `CategoryFacade.effectiveCommissionRate(categoryId)` (ngành → cha gần nhất →
  mặc định ở bảng `platform_settings` khóa `commission.default_rate`) — module khác không tự đọc `categories.commission_rate`.
- Comment code viết **tiếng Việt**, dòng đầu file thường ghi nguồn (vd `// … (plan G10.08; API_SPEC 6.1)`).

## 8. Tra tài liệu — `docs/Document/` (thứ tự ưu tiên khi mâu thuẫn: TECH_STACK mục 12 → Usecase/ENTITY → Document_Vi → implement)

| Cần gì | Mở file |
|---|---|
| **Mọi quy ước code / repo / git / CI / hạ tầng** | `kien-thuc/TECH_STACK_VA_QUY_UOC.md` (TS) — mục 4 backend, 5 frontend, 7 dữ liệu, 8 API, 9 bảo mật, 10 đồng thời, 11 đặt tên, 12 điểm đã chốt, 13 git, 17 checklist S1 |
| Dữ liệu lưu ở đâu (PG / Redis / Silo / trình duyệt), 9 bucket | `kien-thuc/LUU_TRU_DU_LIEU.md` |
| **Luật tiền: voucher, ship, hoa hồng, ký quỹ, hoàn tiền** (nguồn chuẩn, tài liệu khác chỉ tóm tắt) | `kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md`; mức tối thiểu của cổng: `kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md` |
| Bảng, cột, enum, phương thức entity (SSOT CSDL) | `diagrams/ClassDiagram/ENTITY.md` (rất lớn — grep theo `## <nhóm>.<số>`); giải nghĩa tiếng Việt: `GIAI_NGHIA_ENTITY.md`; Java mẫu: `ClassDiagram/java-code/Diagram01…10*.java` |
| Đặc tả 87 use case (UC-AUTH/CAT/ORD/PAY/VND/LOG/PRO/SOC/SUP/NOT/ADM/AI) | `diagrams/UseCaseDiagram/Usecase.md`; theo dõi tiến độ UC: `Quản Lý UseCase.xlsx` |
| Endpoint, request/response, mã lỗi, enum, bản đồ màn → API | `document/API_SPEC.md` (mục 0 quy ước, 14 màn→API, 15 mã lỗi, 16 enum) |
| Tài liệu gộp SRS + HLD + LLD (FR, NFR-01…15, ADR-01…14, sequence, state machine) | `document/Document_Vi.md` |
| Tách riêng | `document/BRD.md` · `PRD.md` · `SRS.md` · `HLD.md` · `LLD.md` (máy trạng thái LLD 6, thuật toán LLD 9, cron LLD 10) |
| Lộ trình 16 tuần, chi tiết hiện thực từng phân hệ | `kien-thuc/implement.md` |
| Kiến thức + câu hỏi bảo vệ | `kien-thuc/Kien_Thuc_Can_Nam.md` |
| Kinh doanh / chi phí & AI / pháp lý | `kien-thuc/BAO_CAO_KIEN_THUC_KINH_DOANH_KINH_TE_v1.0.md` · `BAO_CAO_DU_TOAN_CHI_PHI_VA_GIAI_PHAP_AI_v1.0.md` · `BAO_CAO_HE_THONG_CHINH_SACH_HOP_DONG_PHAP_LY_v1.0.md` |
| Vì sao chọn / bỏ UC so với DATN; đối chiếu giao diện ↔ tài liệu | `BAO_CAO_PHAM_VI_MVP.md` · `BAO_CAO_DOI_CHIEU_GIAO_DIEN.md` |

Ngoài `docs/Document/`: `README.md` và `docs/huong-dan-chay-local.md` (chạy local), `docs/cau-hinh-moi-truong.md` (mọi biến môi trường),
`docs/adr/` (quyết định kiến trúc), `docs/tu-dien-giao-dien.md` (từ dùng trên giao diện), `docs/kiem-thu/README.md` (mục lục kịch bản),
`docs/kiem-thu/toan-dien/README.md` (bộ ca nghiệm thu đủ 87 use case).

## 9. Bẫy đã biết

- Đổi luật tiền: sửa policy trước, rồi code và `PolicyScenariosIT` cùng PR. `Voucher.CO_SPONSOR`, `platform_share_percent` chỉ còn để đọc dữ liệu cũ. "Tiền hàng còn lại ≥ 1.000đ" (không gồm ship) khác với "tổng khách trả ≥ 5.000đ mới dùng VNPay".
- Mức tối thiểu đọc từ `VNPAY_MIN_AMOUNT`, `VIETQR_MIN_AMOUNT`, `CHECKOUT_MIN_NET_GOODS`; đừng ghi cứng số ở web, lấy từ `payment_methods` của 6.8.

- Địa chỉ khách: web gửi tiếp `X-Forwarded-For` khi render phía máy chủ (`web/src/shared/api/server-context.ts`), backend chỉ tin khi kết nối đến từ mạng nội bộ (`genie.security.trusted-proxies`, ADR 0013). Gọi API phía máy chủ mà bỏ qua `server-http.ts` thì mọi khách bị tính chung một lượt gọi → `429`.
- Đơn hàng giữ tên biến thể lúc đặt (`order_items.variant_name_snapshot`, `V48`); đừng JOIN ngược về `product_variants` để hiển thị đơn cũ.
- Xóa tài khoản: module nào giữ tiền hoặc việc dở của người dùng thì cài `AccountDeletionBlocker` (đơn đang giao, ví và ký quỹ của shop); job ngày 30 gọi lại đúng các bộ chặn đó.
- `.env`: ghi chú cuối dòng được bỏ khi trước `#` có khoảng trắng; giá trị thật có ` #` thì bọc nháy.
- Thêm cờ `isMocked('…')` ở web → thêm vào `PUBLIC_REAL_API` của `web/.env.example`, `web/Dockerfile`, `deploy/.env.example`, `deploy/docker-compose.yml`; `scripts/check-api-flags.mjs` (chạy trong `npm run verify`) đỏ khi thiếu. Hàm dùng thẳng `USE_MOCK` thì phép kiểm không thấy — đừng viết kiểu đó.
- `system_logs` chỉ ghi thêm (trigger `V46`): test muốn dọn bảng phải `TRUNCATE`, không `DELETE`. Mã nhật ký mới → `ck_system_logs_action_type`, `AuditAction.category()`, nhãn `admin-system.audit.actions.*` vi / en (`audit-labels.test.ts` chặn khi thiếu).
- Tìm theo chữ người dùng gõ: dùng `position(… IN …)` hoặc `LIKE … ESCAPE`, đừng ghép thẳng vào `LIKE '%' || :q || '%'` (`%` và `_` thành ký tự đại diện).

- C4: truyền thời điểm giao thực tế vào `EscrowFacade.scheduleRelease`; facade tự cộng 7 ngày. Kho seed có mã GHN giả nên chỉ dùng với chế độ stub.

- C11: bảng `notifications` chứa cả dòng `EMAIL` (outbox) — mọi truy vấn hộp thư / đếm chưa đọc / test đếm thông báo phải lọc `channel = 'IN_APP'`. Biến email đi qua JSON (`metadata_json`) nên số trong `FakeEmailSender.variables()` có thể là `Integer` thay vì `Long`; thư outbox gửi trên luồng `mail-*` → test phải chờ (poll), và gọi `TransactionalMailer.queue` ngoài transaction là lỗi lập trình (`IllegalStateException`). Không khai báo bean `Executor` mới (Spring Boot 3.3 sẽ bỏ `applicationTaskExecutor` của mọi `@Async`).
- Sổ cái (plan 2026-12-22 sổ cái): bút toán tất toán (`STL-…`), `CLAIM-…` xóa nợ và lệnh hoàn `TRDP` **không** gắn `order_id` (riêng `CLAIM-` gắn đơn để tra) — gắn đơn thì `ShippingCostLedger` lần đóng ký quỹ sau ghi phí ship lần hai và số dư theo đơn sai. Test so số dư phải lấy theo `reference_id`, không chỉ `order_id`. `VENDOR_RECEIVABLE` là nợ thật của shop (khớp `vendor_debts.remaining`), không phải tài khoản trung gian. Thứ tự khóa: đơn → ký quỹ → yêu cầu hoàn → ví.
- C9: tạo lệnh rút chỉ **giữ** tiền (`pending_withdrawal += amount`, `balance` không đổi, không ghi `wallet_transactions`); `balance` chỉ trừ + ghi `DEBIT_WITHDRAWAL` khi lệnh `COMPLETED` (`WalletPoster.settleWithdrawal`). Mọi thay đổi ví qua `WalletPoster` — sửa `vendor_wallets` bằng SQL làm hash lệch → ví bị khóa (`409 GNE-WAL-4095`). Tối đa một lệnh mở / ví (chỉ mục `uk_withdrawal_requests_open_wallet`). Mã lệnh `PAYOUT-0012` / nội dung chuyển khoản `TRWD0012` suy từ id (không có cột). `SecurityIT` không còn dùng `/admin/withdrawals` làm đường dẫn "chưa có controller".
- Đổi giá trị trả về của API thì sửa cả `*.mock.ts` của nhóm đó: Playwright và chế độ xem không cần backend vẫn dùng.
- Thêm mã lỗi mới vào `ErrorCode.java` thì phải thêm cả `web/src/shared/api/error-codes.ts` + khóa `errors.GNE-*` ở vi/en.
- Đổi thời hạn, mức tiền, tỷ lệ trong code → sửa trang chính sách `web/src/features/policies/infrastructure/content/*.html` cùng PR; `policies.numbers.test.ts` so trang với hằng số backend.
- Thêm giá trị vào enum Java mà màn hình có hiện → thêm nhãn vi / en; `web/src/i18n/enum-labels.test.ts` in đúng khóa còn thiếu. Enum mới hoặc màn mới dùng enum cũ → thêm một dòng vào bảng `RULES`; giá trị không tới màn đó thì khai `skip` kèm lý do. Playwright `pages.spec.ts` đỏ khi trang hiện mã kiểu `CHU_HOA_GACH_DUOI`.
- Đường dẫn trang gắn vào thông báo hoặc email ở backend phải có trong `web/src/app/{admin,seller}/routes.tsx`; `backend-links.test.ts` đỏ khi trỏ tới trang không có. Chữ backend trả ra màn hình, email, CSV cũng theo `docs/tu-dien-giao-dien.md`; `check-wording.mjs` chưa quét mã Java.
- Trang công khai có nhớ đệm (sản phẩm, shop): quyền bán phải hỏi CSDL mỗi lần, đừng chỉ dựa vào bản nhớ đệm.
- Hạn shop bàn giao, nhắc, tự hủy: mọi mốc tính ở `HandoverPolicy` (policy 10.7), đừng tính lại ở web hay ở câu SQL. Chạy ngay một lượt trên máy dev: `POST /api/v1/dev/orders/handover`. Hãng gặp sự cố diện rộng thì đặt `ORDER_HANDOVER_ENABLED=false`.
- Máy 16 GB: đừng chạy `./mvnw verify` cùng lúc với Playwright, JVM sập vì hết bộ nhớ (`hs_err_pid*.log` ghi "insufficient memory") chứ không phải lỗi code.
- Nơi mới quyết định "sản phẩm này mua được không" → thêm vào `FlashSaleIT.everyEntryPointAgreesOnWhichShopsCanSell`.
- Dependabot mở PR nâng Astro / Tailwind 4 — không gộp lẫn với việc tính năng.
- Cấu hình: mọi giá trị theo môi trường đọc từ `.env` (gốc repo, backend tự nạp — `DotEnvEnvironmentPostProcessor`); không ghi mật khẩu vào `application*.yml`. Đổi CSDL máy dev (Docker / cài máy) = đổi khối trong `.env`; production RDS + S3 chỉ khai ở `deploy/.env` — `docs/cau-hinh-moi-truong.md`.
- Kho tệp: một cài đặt `S3ObjectStorage` cho cả Silo (dev) và AWS S3 (prod); mã nghiệp vụ dùng tên bucket **logic** (`UploadPurpose.bucket()`), tiền tố `STORAGE_BUCKET_PREFIX` chỉ ghép trong `S3ObjectStorage` — không tự ghép ở nơi khác. Không seed / không trỏ máy dev vào RDS production.
- Seed: thư mục `db/seed` (Flyway location thứ hai, `SeedDataFlywayCustomizer`) — SQL thuần, không placeholder, chạy lại được, tra quan hệ bằng khóa tự nhiên; đổi schema làm seed hỏng thì `SeedDataIT` đỏ → sửa seed cùng PR. `balance_hash` của seed dùng khóa máy dev `local-wallet-secret`. Bản cũ `scripts/seed-local.sh` đổ thẳng vào `psql` không thay placeholder nên không chèn được gì — đã sửa (gọi `scripts/seed/seed.sh`).
- Seed từ Excel (plan `plan/2026-11-21/db/plan_seed_tu_excel.md`, `scripts/seed/excel/README.md`): `R__seed_demo_95_excel_products.sql` do `scripts/seed/excel/excel_to_seed.py build` **sinh tự động — không sửa tay**, sửa `scripts/seed/excel/products.xlsx` rồi build lại. Commit cùng lúc file 95 + `scripts/seed/excel/assets/` (ảnh thu nhỏ + `manifest.json`); **không** commit `anh/` (ảnh gốc, `.gitignore`). SKU `XL-%` đánh dấu sản phẩm Excel: bỏ khỏi file → `HIDDEN`, biến thể bỏ → xóa mềm. Đổi schema `products` / `product_variants` / `product_images` → sửa `xlseed/sql_writer.py` + sinh lại file 95 cùng PR.
- `shop_id` trên API = `vendor_profiles.id`; các bảng nghiệp vụ (`shop_follows.vendor_id`, `products.vendor_id`…) lưu `users.id` của chủ shop — đổi qua cổng / `ShopFacade` ở module `vendor`, đừng trộn hai id.
- Cổng đảo ngược của `vendor` do module khác cài: `PayoutAccountGuard` (payment), `SellerBadgeContributor` (order, chat), `KycAdminNotifier` (notification), `ShopBootstrapContributor` (payment tạo ví, shipping tạo cài đặt). Kho GHN (UC-VND-05): `PUT /seller/pickup-address` lưu kho 2 cấp (quận = `NULL`), cổng `PickupShopRegistrar` chọn bằng `GHN_PICKUP_MODE=stub|http` (mặc định giả lập; GHN `shop/register` còn đòi mã quận cũ nên bản `http` chưa kiểm thật). Chạy backend thử máy dev: ghi đè `SMTP_HOST=localhost SMTP_PORT=1025` nếu `.env` trỏ Gmail. `ProductVariant` không có `@SQLRestriction` thật → truy vấn tự lọc `deleted_at IS NULL`; `Product.category`, `ProductVariant.product` là `@ManyToOne` EAGER → màn danh sách dùng projection, đừng nạp entity hàng loạt.
- Chuỗi C2: thời gian giữ hàng đọc `genie.checkout.reservation-ttl` (mặc định `PT15M`, chạy thử máy dev có thể truyền `--genie.checkout.reservation-ttl=PT2M`). `checkout_sessions.created_at` là `@CreationTimestamp` (giờ hệ thống) còn `expires_at` theo `Clock` — test có `MutableClock` đừng so hai cột này. `MutableClock.withZone` bỏ qua múi giờ → đổi múi giờ bằng `clock.instant().atZone(…)`. Ghi `product_variants.reserved_count / stock_count` chỉ qua `VariantFacade` (plan C2 mục 8.3).
- Hook husky chạy `lint-staged` qua binary trong `web/node_modules` (cần `npm ci` trong `web/` trước khi commit).
- `astro check` báo `Cannot find module 'node:…'` / `Buffer` → `web/node_modules` cũ thiếu `@types/node` (đã có trong lock) → `npm ci`.
- Extension Java của VS Code biên dịch chồng vào `server-spring/target/` → lỗi lạ kiểu `ClassNotFoundException: TestDataBuilder`, "Unresolved compilation problems" khi chạy Maven → chạy `./mvnw clean verify`.
- Catalog công khai: `catalog.search.application.ShopVoucherAvailability` do `promotion/voucher/application/PromotionSearchPorts` cài (plan 2026-11-24 D5–D6): cache 60 giây khóa `cache:promotion:shop_voucher_vendors` — tạo / sửa / tắt voucher shop phải `JsonCache.evict("promotion:shop_voucher_vendors")` sau commit. Bộ lọc thuộc tính ngành trên web lấy từ `summary.facets.attribute` (không có endpoint `attribute-filters`). Khi sửa / ẩn sản phẩm gọi `ProductDetailService.evict(id)`; khi sửa shop gọi `PublicShopService.evict(shopId)` (cache Redis 5 / 10 phút). SQL đọc của tìm kiếm / trang shop JOIN thẳng bảng `vendor_profiles`, `products` (read-model, plan 2026-11-17 D6) — không import class module khác.
- IT dùng chung CSDL test (không xóa giữa các test): test tìm kiếm phải lọc theo shop / từ lạ `TestDataBuilder.uniqueWord()`; tầng trigram có thể bắt nhầm dữ liệu test khác → khẳng định "có / không có", đừng khẳng định đúng cả danh sách.
