# PROGRESS — Chuỗi C10 Báo cáo (UC-VND-08 · UC-ADM-06 · UC-VND-19)

| | |
|---|---|
| **Plan** | [plan_bao_cao_c10.md](./plan_bao_cao_c10.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Xem báo cáo doanh thu & Phân tích bán hàng (UC-VND-08) · Dashboard doanh thu & ký quỹ toàn sàn (UC-ADM-06) · Bật chế độ tạm nghỉ bán hàng của shop (UC-VND-19) |
| **Tổng** | 34 task + 8 commit, 8 giai đoạn |
| **Nhánh** | `feature/c10-vacation` (Q00–Q02) → `feature/c10-seller-analytics` (Q03) → `feature/c10-admin-dashboard` (Q04–Q07) |
| **Phụ trách** | **Thien211105** (`git config user.name`; email `huyalex009@gmail.com`) — ghi 2026-12-05 ở Q00.01 |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-06 — xong Q07: 3 UC ✅, tài liệu đồng bộ, PR #145 → #146 → #147 (42 / 42) |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Bật tạm nghỉ** (API 10.11) | ☑ | `PUT /seller/vacation {ends_at, message}` → `200 {ends_at, message}`. `ends_at` ∈ (now, now + 30 ngày] (web gửi 00:00 giờ VN của ngày mở lại) — sai → `422 GNE-VND-4224` (**theo API 10.11**, không dùng `GNE-VAL-4220` như plan); `message` ≤ 300 ký tự (rỗng → `null`). Bắt đầu ngay. Đơn chặn: COD `PENDING_PAYMENT`, `PAID` chưa giao, `CONFIRMED`, `PREPARING` (= tab *Chờ xác nhận* + *Chờ đóng gói* của C4) → `409 GNE-VND-4092 details.pending_order_codes` (**mảng** mã đơn ≤ 20 — tên khóa theo API). Đang nghỉ mà gọi lại → chỉ đổi `ends_at` / lời nhắn, không kiểm đơn. **Mở cho mọi shop** (cổng KYC đã mở `/seller/vacation` — giữ như code hiện có, API không ghi 403) · 2026-12-05 |
| D2 | **Cổng kiểm đơn mở** | ☑ | `VacationOrderGuard { List<String> pendingOrderCodes(long vendorUserId) }` ở `vendor/settings/application`; `VacationService` nhận `List<VacationOrderGuard>` (rỗng = không chặn — tiền lệ `PayoutAccountGuard`); order cài `VacationOrderGuardImpl` dùng `OpenOrders.awaitingHandoverOf` · 2026-12-05 |
| D3 | **Khi đang nghỉ** (UC-VND-19 b3) | ☑ | (a) Đã có: `CheckoutService` ném `409 GNE-ORD-4093 {shop_ids}` (Q00.04) — chỉ thêm test. (b) Voucher shop đang nghỉ ẩn khỏi `GET /public/vouchers?shop_id=` và bộ lọc `has_shop_voucher` (điều kiện SQL theo `now`); xóa cache bằng sự kiện `ShopVacationChangedEvent` (`vendor.shop.event`) mà promotion nghe `AFTER_COMMIT` — **cạnh mới `promotion ──► vendor`** (không vòng: vendor không tới được promotion; ghi README mục 3). (c) Seller Center vẫn dùng bình thường · 2026-12-05 |
| D4 | **Kết thúc** | ☑ | `DELETE /seller/vacation` → `204` (gọi lại vẫn `204`). `VacationEndJob` cron `0 0 * * * *` giờ VN: `vacation_ends_at <= now` → `endVacation()` (`FOR UPDATE SKIP LOCKED`, lô 200). Sau commit: `PublicShopService.evict(shopId)`, `ProductDetailService.evictVendor(vendorUserId)` (thêm — vendor → catalog đã có), sự kiện cho promotion · 2026-12-05 |
| D5 | **Tổng quan Seller** (API 10.2) | ☑ | Theo **API 10.2**: `GET /seller/dashboard` (`as_of`, `work_queue` — chờ xác nhận / chờ đóng gói / giao thất bại / yêu cầu trả hàng chờ shop + hạn gần nhất / chat chưa đọc; `money` — `available = balance − pending_withdrawal`, `held` = Σ `net_amount` ký quỹ `HELD/DISPUTED/FROZEN`, `pending_withdrawal`, `cod_pending` = Σ `net_amount` `PENDING_FUNDING` — cùng công thức C9 D1; `orders_30d` + `outcomes`; `products` theo trạng thái). 5 đơn gần đây dùng `GET /seller/orders?size=5` (C4). `GET /seller/analytics/revenue?range=7d|30d|12m` (`12m` = 12 tháng, `previous_total = null`) · 2026-12-05 |
| D6 | **Phân tích Seller** (API 10.9) | ☑ | Theo **API 10.9**. `overview`: `period` + `comparison_label` (`PREVIOUS_DAY` / `PREVIOUS_7_DAYS` / `PREVIOUS_30_DAYS` / `PREVIOUS_PERIOD`), `revenue.gross` (GMV shop — D9), `orders.count`, `visits` (Σ `view_count`), `chart` (`HOUR` khi `today`, còn lại `DAY`), `net_revenue` (`commission` = Σ `order_items.commission_amount`, `shop_voucher_cost` = Σ `order_items.shop_discount`, `commission_rate` = hoa hồng / gross), `outcomes` của đơn trong kỳ, `health_30d` (`lost_disputes` = phán quyết `REFUND_NOW` / `RETURN_THEN_REFUND` 30 ngày — `CARRIER_FAULT` không tính lỗi shop; `auto_confirmed_orders`). `traffic-sources`: 5 nguồn CSDL gộp về 4 nguồn web (`HOME_FEED` + `SHOP_PAGE` → `HOME`, `EXTERNAL_LINK` → `EXTERNAL`); `conversion_rate` = **`null`** (lượt xem không gắn với đơn — không có dữ liệu quy đơn về nguồn; web ẩn dòng tỉ lệ). `top-products` (theo doanh thu dòng hàng, `revenue_share_percent`, `conversion_rate` = số đơn có sản phẩm / khách xem duy nhất), `summary.total_revenue` · 2026-12-05 |
| D7 | **Tổng quan Admin** (API 11.2) | ☑ | Theo **API 11.2** (khác plan ở hình dạng): `finance?month` (`gmv` = Σ `grand_total` đơn đã giao — `DELIVERED/COMPLETED/PAID(COD)/PARTIALLY_REFUNDED` theo `delivered_at`; `commission` = Σ `commission_fee` ký quỹ `RELEASED` theo `released_at`; `voucher_cost` / `coin_cost` / `gateway_fee` đọc **sổ cái** (Nợ − Có tài khoản `MARKETING_EXPENSE` sự kiện `PLATFORM_VOUCHER`+`FREESHIP_COST` / `COIN_COST`, `GATEWAY_FEE_EXPENSE`) theo `created_at`; `net_profit`; `holdings` hiện tại; `pending_money`; `top_shops_by_gmv` ≤ 8), `gmv-chart?range=7d|weekly|6m&month`, `operations` (đơn đang chạy hiện tại + đơn kết thúc 30 ngày + top 8 sản phẩm 30 ngày), `growing-shops` (30 ngày so 30 ngày trước), `export?month` (CSV các khối API + phần *Chi tiết đơn* cho đối soát — UC b4). **Thêm `GET /admin/queues`** (API 11.1) cho khối *Việc cần xử lý* (UC b5 việc tồn) — chưa có backend · 2026-12-05 |
| D8 | **Sổ cái** (API 11.9) | ☑ | `GET /admin/ledger-entries?event_type&q&from&to&cursor&limit` (1–100, mặc định 50; `q` khớp `reference_id` / tài khoản), sắp `seq` giảm, cursor theo `seq`, `summary {debit_total, credit_total}`; `GET …/export` CSV UTF-8 BOM stream (≤ 100.000 dòng, quá → `X-Truncated`), 5 lần / phút. Controller ở `payment/ledger/api`. **`account` theo 11 tài khoản thật của C3** (`LedgerAccount`) — API 11.9 / web đang ghi 5 tài khoản cũ → sửa API + web · 2026-12-05 |
| D9 | **Định nghĩa "trong kỳ"** | ☑ | Shop: đơn tính vào kỳ theo `payment_confirmed_at` (VNPay / VietQR) hoặc `confirmed_at` (COD). Sàn: GMV theo `delivered_at`; hoa hồng theo `released_at`; chi phí sàn theo thời điểm ghi sổ; hủy theo `cancelled_at`; khiếu nại theo `resolved_at`. Bảng định nghĩa ghi vào API 10.9 / 11.2 · 2026-12-05 |
| D10 | **Hiệu năng** | ☑ | Script `scripts/dev/seed-orders-bulk.sql` (10.000 đơn, chỉ máy dev); đo `EXPLAIN ANALYZE`; cần index thì migration số lớn nhất trên `develop` + 1 và đăng ký README mục 5 · 2026-12-05 |
| D11 | **Cache** | ☑ | `analytics:vendor:{id}:{endpoint}:{params}` và `dashboard:admin:{endpoint}:{params}` 5 phút (`JsonCache`, Redis lỗi → CSDL). Không cache: `work_queue` / `money` của dashboard shop, `/admin/queues`, sổ cái, CSV · 2026-12-05 |
| D12 | **Quyền** | ☑ | `finance`, `gmv-chart`, `export`, `ledger-entries*` → `VIEW_FINANCE`; `operations`, `growing-shops` → `VIEW_DASHBOARD` (`gmv` của growing-shops chỉ khi có `VIEW_FINANCE`); `/admin/queues` mọi nhân viên, khóa theo quyền. Seller → cổng KYC sẵn có (`/seller/dashboard`, `/seller/analytics/**` không nằm trong danh sách mở) · 2026-12-05 |
| D13 | **Khi chưa có dữ liệu** | ☑ | Số `0`, mảng rỗng, chuỗi đủ điểm (điền 0); `previous` của kỳ không có dữ liệu = `0` (riêng `12m` = `null` theo API) · 2026-12-05 |
| D14 | **Khối Cảm xúc** | ☑ | Không làm lại — `GET /seller/analytics/sentiment` của C7, chỉ chung màn · 2026-12-05 |
| D15 | **Cờ web** | ☑ | `vacation`, `seller-dashboard`, `seller-analytics`, `admin-dashboard` (gồm `/admin/queues`), `ledger` · 2026-12-05 |
| D16 | **Ngoài phạm vi** | ☑ | Như plan: khung giờ, PDF, so sánh nhiều shop, BI ngoài; đẩy `/user/queue/admin-queues` qua WebSocket (web tự làm mới 60 giây) · 2026-12-05 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| Q00 | Chuẩn bị | 5 | 0 | 5 / 5 |
| Q01 | Tài liệu trước | 2 | 1 | 3 / 3 |
| Q02 | Chế độ tạm nghỉ (UC-VND-19) | 5 | 1 | 6 / 6 |
| Q03 | Tổng quan & phân tích Seller (UC-VND-08) — nhánh `feature/c10-seller-analytics` | 4 | 1 | 5 / 5 |
| Q04 | Dashboard & Sổ cái Admin (UC-ADM-06) — nhánh `feature/c10-admin-dashboard` | 3 | 2 | 5 / 5 |
| Q05 | Nối web (cờ `vacation`, `seller-dashboard`, `seller-analytics`, `admin-dashboard`, `ledger`) | 4 | 1 | 5 / 5 |
| Q06 | Kiểm thử & chạy thật | 3 | 1 | 4 / 4 |
| Q07 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 9 / 9 |
| **Tổng** | | **34** | **8** | **42 / 42** |

## Q00 — Chuẩn bị

- [x] **Q00.01** Chạy `git config user.name` / `user.email`
- [x] **Q00.02** Chốt D1–D16 vào progress.
- [x] **Q00.03** Tạo nhánh `feature/c10-vacation` từ `develop`.
- [x] **Q00.04** Đọc `PurchaseRules` / `CheckoutPricer` (đặt hàng đã chặn shop nghỉ chưa
- [x] **Q00.05** Đọc màn mock Seller › Tổng quan, Seller › Phân tích (khoảng thời gian, KPI, biểu đồ, nguồn truy cập, top 5, kết quả đơn, sức khỏe), Admin › Tổng quan (2 tab), Admin › Sổ cái, Seller › Cài đặt › Chế độ nghỉ.

## Q01 — Tài liệu trước

- [x] **Q01.01** API_SPEC
- [x] **Q01.02** Usecase.md
- [x] **Q01.C1** 🔖 COMMIT `docs(vendor): specify vacation mode rules and report metric definitions` · hash: `ded9a12`

## Q02 — Chế độ tạm nghỉ (UC-VND-19)

- [x] **Q02.01** Cổng `VacationOrderGuard` + bản mặc định + `VacationOrderGuardImpl` (order) (D2).
- [x] **Q02.02** `VacationService` + `SellerVacationController` (D1, D4) + evict sau commit (N6).
- [x] **Q02.03** Chặn đặt hàng (D3a) nếu chưa có; ẩn voucher shop nghỉ (D3b).
- [x] **Q02.04** `VacationEndJob` (D4).
- [x] **Q02.05** Test
- [x] **Q02.C1** 🔖 COMMIT `feat(vendor): let sellers start and end vacation mode with open order checks` · hash: `9ba2bf6`

## Q03 — Tổng quan & phân tích Seller (UC-VND-08) — nhánh `feature/c10-seller-analytics`

- [x] **Q03.01** `ReportRange` (preset / custom, giờ VN, kỳ so sánh) + `ReportFixtures` (test).
- [x] **Q03.02** `SellerReportQueries`
- [x] **Q03.03** `SellerDashboardService` + `SellerAnalyticsService` + 2 controller (5 endpoint) + cache (D11).
- [x] **Q03.04** Test
- [x] **Q03.C1** 🔖 COMMIT `feat(vendor): serve seller dashboard and sales analytics from order read models` · hash: `6dce32a`

## Q04 — Dashboard & Sổ cái Admin (UC-ADM-06) — nhánh `feature/c10-admin-dashboard`

- [x] **Q04.01** `AdminDashboardQueries` + `AdminDashboardService` + `AdminDashboardController` (5 endpoint D7, quyền D12, cache D11) + `DashboardCsv`.
- [x] **Q04.02** `LedgerEntryQuery` + `AdminLedgerController` (payment) + `LedgerCsv` (stream) (D8).
- [x] **Q04.03** Test
- [x] **Q04.C1** 🔖 COMMIT `feat(admin): serve platform finance and operations dashboards` · hash: `fb7b3d8`
- [x] **Q04.C2** 🔖 COMMIT `feat(payment): list and export financial ledger entries for staff` · hash: `2e88625`

## Q05 — Nối web (cờ `vacation`, `seller-dashboard`, `seller-analytics`, `admin-dashboard`, `ledger`)

- [x] **Q05.01** `seller-settings/settings.api.ts` (`startVacation`, `endVacation`)
- [x] **Q05.02** `seller-dashboard` + `seller-analytics` (4 hàm; `getSentiment` đã nối ở C7)
- [x] **Q05.03** `admin-dashboard` (4 hàm + CSV) + `admin-finance` Sổ cái (`listLedger`, `listAllLedger` → cursor, lọc, xuất).
- [x] **Q05.04** vi / en + `error-codes.ts`; test mapper; kiểm 9 theme (biểu đồ đọc được ở theme tối), 360 px; `npm run verify`.
- [x] **Q05.C1** 🔖 COMMIT `feat(web): connect vacation mode, seller analytics, admin dashboard and ledger to the real api` · hash: `897abdb`

## Q06 — Kiểm thử & chạy thật

- [x] **Q06.01** `docs/api-tests/reports.http`
- [x] **Q06.02** `docs/kiem-thu/kich-ban-2026-11-28-c10.md`
- [x] **Q06.03** Chạy thật
- [x] **Q06.C1** 🔖 COMMIT `docs(vendor): add report api tests and real-run scenarios` · hash: `d7916f0`

## Q07 — Hoàn thiện use case & tick tiến độ

- [x] **Q07.01** OpenAPI
- [x] **Q07.02** `docs/web-backend-handoff.md`
- [x] **Q07.03** Usecase.md
- [x] **Q07.04** `CHECKLIST_TIEN_DO_UC.md`
- [x] **Q07.05** `BAO_CAO_UC_DOC_LAP.md`
- [x] **Q07.06** `Quản Lý UseCase.xlsx`
- [x] **Q07.07** README ngày (mục 7)
- [x] **Q07.C1** 🔖 COMMIT `docs(vendor): record vacation mode, seller analytics and platform dashboard as implemented` · hash: `de98158`
- [x] **Q07.08** Mở 3 PR xếp chồng vào `develop` (`c10-vacation` → `c10-seller-analytics` → `c10-admin-dashboard`). → PR #145, #146, #147 (merge commit, CI xanh)

## Ghi chú

| Task | Ghi chú |
|---|---|
| Q00.01 | `develop` @ `bc44059` (2026-12-05). Đã merge: C1, C2, C3 (PAY-01/03 chờ thử cổng thật), C4, C5, C6, C7 + AI Worker [6], C8. **C9 chưa có trên `develop`** (người khác làm) → `withdrawal_requests` / `vendor_wallets` chỉ đọc bằng SQL, không đụng mã ví / rút tiền. C11 chưa có. Migration lớn nhất `V33` (C7) |
| Q00.04 | Lệch so với plan (khảo sát @ `1b66eae`): (1) chặn đặt hàng shop nghỉ **đã có** (`CheckoutService.rejectUnavailable` → `GNE-ORD-4093`) — D3a chỉ còn test; (2) API 10.11 chốt `details.pending_order_codes` + `422 GNE-VND-4224` (plan ghi `details.orders` / `GNE-VAL-4220`) → theo API; (3) `ModuleBoundaryTest` chỉ kiểm *không vòng* + *chỉ gọi application / event* — không có luật riêng cho vendor / admin; (4) `admin-dashboard/queues.api.ts` **chưa có backend** `/admin/queues`; (5) `product_view_stats.add_to_cart_count` luôn 0, nguồn có 5 giá trị; (6) sổ cái C3 có 11 tài khoản (`GATEWAY_CLEARING`, `BANK`, …) khác 5 tài khoản ở API 11.9 / web — web đang **lọc bỏ** dòng có tài khoản lạ; (7) web seller-dashboard / seller-analytics / admin-dashboard dùng `USE_MOCK` chung, chưa có cờ riêng; (8) web modal nghỉ cho chọn ngày mở lại = hôm nay (thành quá khứ lúc 00:00) → sửa `min` = ngày mai; (9) câu *Hiện trạng* của UC-VND-08 và UC-VND-19 trong Usecase.md đang bị dán nhầm nội dung C8 → sửa ở Q07.03 |
| Q00.05 | Màn mock: Seller › Tổng quan (`OverviewPage` — việc cần làm, tiền, doanh thu 7d/30d/12m, đơn 30 ngày, sản phẩm), Seller › Phân tích (`StatsPage` — today/7d/30d/custom, 4 ô KPI, biểu đồ, tiền thực về, kết quả đơn + sức khỏe, nguồn truy cập 30 ngày, top 5 30 ngày, cảm xúc C7), Admin › Tổng quan (`DashboardPage`), Admin › Sổ cái (`LedgerPage` — cursor, lọc sự kiện, tìm, xuất CSV), Seller › Cài đặt › Chế độ nghỉ (`VacationModal`) — hình dạng DTO khớp API 10.2 / 10.9 / 11.2 / 11.9 |
| Q02.05 | `VacationIT` 6 ca (chặn đơn COD chờ xác nhận / `PREPARING` → 4092 + mã đơn; bàn giao xong bật được; trang shop hiện băng nghỉ ngay sau commit; đặt hàng → 4093; ngày mở lại 31 ngày / hôm nay → 4224, lời nhắn 301 ký tự → 4220; voucher shop biến khỏi `/public/vouchers?shop_id=` và bộ lọc rồi hiện lại khi mở sớm; đang nghỉ đổi ngày không kiểm đơn; job hằng giờ mở lại + xóa cache). `./mvnw clean verify` xanh: 474 unit + 651 IT |
| Q03.04 | `ReportRangeTest` (3 ca — biên 00:00 VN, tháng 2 có 28 ngày, custom ≤ 365), `SellerAnalyticsIT` (6 ca, bảng số tính tay trong `ReportFixtures`: GMV 670.000 / kỳ trước 200.000, hoa hồng 33.500, thuần 631.500, 5,0 %, đơn biên 00:00, 4 nguồn, top 2 sản phẩm 55,2 % / 44,8 %, shop khác không lẫn, shop rỗng toàn 0), `SellerDashboardIT` (3 ca). Verify xanh 660 IT. Đo hiệu năng D10 làm chung ở Q04 (cùng script 10.000 đơn) |
| Q04.01 | `AdminDashboardQueries` (SQL read-model, không import order / payment) + `AdminDashboardService` (finance / gmv-chart / operations / growing-shops / queues, cache `dashboard:admin:*` 5 phút) + `AdminDashboardController` (`/admin/dashboard/*` theo D12 + `GET /admin/queues` lọc khóa theo quyền). `DashboardCsv` gộp vào `AdminDashboardService.exportCsv`, dùng chung `common/csv/SafeCsv` (BOM, RFC 4180, chống chèn công thức) — đỡ một lớp chỉ có một hàm |
| Q04.02 | `LedgerEntryQueryService` (payment/ledger — chỉ đọc, keyset `seq` giảm dần, `summary` Nợ / Có cả bộ lọc, CSV ghi dần ≤ 100.000 dòng; `LedgerCsv` gộp vào service) + `AdminLedgerController` (`VIEW_FINANCE`, 5 lần xuất / phút) |
| Q04.03 | `AdminDashboardIT` 6 ca (đặt đồng hồ 2021-03-20 để tháng báo cáo chỉ có dữ liệu test — CSDL test dùng chung; sổ cái chỉ ghi thêm nên bút toán mẫu ghi một lần, `balance_after` lũy kế đúng để không làm đỏ `LedgerPosterIT`): thẻ tiền tính tay (GMV 1.950.000 / 500.000, lợi nhuận ròng 8.000), biểu đồ 6m / weekly / 7d, shop tăng trưởng lọc ngành cha + tìm bỏ dấu, `gmv` ẩn khi thiếu `VIEW_FINANCE`, `VIEW_DASHBOARD` gọi finance → 403, queues theo quyền, CSV. `AdminLedgerIT` 4 ca (cursor không trùng / sót khi chèn dòng giữa hai trang, lọc, summary, 422, 403, CSV). Verify: 477 unit + 670 IT xanh |
| D10 | Đo 2026-12-06 trên Postgres máy dev (V33) với `scripts/dev/seed-orders-bulk.sql` (10.000 đơn / 365 ngày, ký quỹ, trả hàng, lượt xem): mọi câu báo cáo 0,8–4,9 ms (GMV tháng 2,1 · top shop 2,0 · chuỗi 6 tháng 4,3 · đơn đang chạy 2,6 · shop tăng trưởng 4,6 · doanh thu shop 0,8 · top sản phẩm shop 2,2 · lượt xem 4,9 · sổ cái trang đầu 0,1 ms) — xa mục tiêu 300 ms, **không cần index / migration mới** |
| Q05.01 | Cờ `vacation` (đã có sẵn); `pendingOrderCodes()` nhận `details.pending_order_codes` dạng mảng (API) lẫn chuỗi cũ; `vacationRange.min` = ngày mai (nghỉ đến 00:00 ngày chọn — chọn hôm nay sẽ 422 GNE-VND-4224); mock trả mảng ≤ 20 mã |
| Q05.02 | Cờ riêng `seller-dashboard`, `seller-analytics` (thay `USE_MOCK` chung); nguồn truy cập `conversion_rate` có thể `null` → ẩn dòng tỉ lệ. Nguồn / top sản phẩm vẫn cố định 30 ngày như bản mẫu (API nhận `range`) |
| Q05.03 | Cờ `admin-dashboard` (gồm `/admin/queues`) + `ledger`; nút Xuất CSV của dashboard và sổ cái gọi file server (`/admin/dashboard/export`, `/admin/ledger-entries/export` + toast khi `X-Truncated`), mock giữ CSV dựng phía trình duyệt; `LEDGER_ACCOUNTS` → 11 tài khoản thật (mock đổi 4 tên cũ), khóa i18n vi / en mới |
| Q05.04 | Mã lỗi `GNE-VND-4092 / 4224` đã có trong `error-codes.ts` + vi / en. Test mới: `analytics.mapper.test.ts`, `finance.mapper.test.ts`, ca `pendingOrderCodes`. `npm run verify` xanh (i18n 3603 khóa; cần `NODE_OPTIONS=--max-old-space-size=4096` khi máy đang chạy Maven song song). Kiểm theme / 360 px làm trong lượt chạy thật Q06.03 |
| Q06.01 | `docs/api-tests/reports.http` — 22 bước: nghỉ (409 / 422 / 200 / 204), 6 endpoint báo cáo shop, queues / finance / 403 / gmv-chart / operations / growing-shops / export, sổ cái (cursor, 422, export) |
| Q06.02 | `docs/kiem-thu/kich-ban-2026-11-28-c10.md` — 21 ca TC-C10-01…21 + bảng kết quả chạy 2026-12-06 |
| Q06.03 | Chạy thật 2026-12-06 bằng Playwright Chromium (backend local V33 + `seed-orders-bulk.sql` + 1 đơn VNPay giả lập → 3 bút toán): chủ shop TechZone (Tổng quan, Phân tích, nghỉ bị chặn 20 mã → dọn đơn → bật → nhãn "Shop đang tạm nghỉ" trên trang sản phẩm / shop ngay → tắt 204), Admin (dashboard, đổi tháng, CSV 217 dòng / 167 đơn, sổ cái tìm + xuất), Finance Officer (queues chỉ rút tiền / COD, khối tiền), Moderator (không khối tiền, sổ cái 403); 360 px không tràn ngang; 9 theme đọc được. **Hai lỗi web tìm thấy và sửa** (commit `63e4b7e` `fix(web): use the real clock for vacation dates and staff permissions on the dashboard`): ô ngày nghỉ dùng đồng hồ mock cố định khi nối thật; Tổng quan sàn đọc quyền nhân viên từ phiên chung (rỗng với STAFF) → lấy `GET /admin/me`. Script bulk: yêu cầu trả hàng chỉ sinh cho đơn giao trong 7 ngày (tránh yêu cầu "chờ shop" quá hạn một năm). Ảnh sản phẩm vỡ do `PUBLIC_S3_URL` máy dev trỏ `host.docker.internal` — ngoài C10 |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (34 task, 8 commit, 16 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-12-05 | Q00: khảo sát lại `develop` @ `bc44059`, chốt D1–D16 theo API_SPEC (ghi chỗ lệch ở *Ghi chú*), tạo nhánh `feature/c10-vacation` | — |
| 2026-12-06 | Q01 tài liệu + Q02 chế độ nghỉ (cổng `VacationOrderGuard`, `VacationEndJob`, ẩn voucher, xóa cache sau commit) | `ded9a12`, `9ba2bf6` |
| 2026-12-06 | Q03 báo cáo shop: `ReportRange`, `SellerReportQueries`, 5 endpoint 10.2 / 10.9 + cache 5 phút | nhánh `feature/c10-seller-analytics` |
| 2026-12-06 | Q04 — dashboard sàn (finance, gmv-chart, operations, growing-shops, export, /admin/queues) + API sổ cái + IT; đo D10 10.000 đơn < 5 ms/câu | (commit Q04.C1, Q04.C2) |
| 2026-12-06 | Q05 — nối web 5 cờ (vacation, seller-dashboard, seller-analytics, admin-dashboard, ledger), CSV server, 11 tài khoản sổ cái | (commit Q05.C1) |
| 2026-12-06 | Q06 — reports.http, kịch bản C10, chạy thật Playwright 3 vai + 360 px + 9 theme; sửa 2 lỗi web (63e4b7e) | d7916f0 |
| 2026-12-06 | Q07 — OpenAPI (`@Operation` UC-…) đủ; handoff (5 cờ đã nối), Usecase.md (Hiện trạng 3 UC; trả 2 câu C8 lỗi chỗ về UC-SUP-03 / 04), CHECKLIST (47 ✅), BAO_CAO_UC_DOC_LAP, xlsx (S / U / AA + Thành viên), README ngày, `huong-dan-chay-local.md` (cờ C10) | de98158 |
| 2026-12-06 | Q07.08 — đẩy 3 nhánh, mở PR xếp chồng #145 (`c10-vacation` → `develop`), #146, #147 | PR #145–#147 |
