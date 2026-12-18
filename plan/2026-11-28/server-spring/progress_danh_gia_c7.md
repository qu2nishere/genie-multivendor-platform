# PROGRESS — Chuỗi C7 Đánh giá (UC-SOC-03 · UC-SOC-04 · UC-SOC-05 · UC-AI-07 phía backend)

| | |
|---|---|
| **Plan** | [plan_danh_gia_c7.md](./plan_danh_gia_c7.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Đánh giá sản phẩm đã mua & Tải ảnh thực tế (UC-SOC-03) · Người bán phản hồi đánh giá (UC-SOC-04) · Báo cáo đánh giá vi phạm / spam & Kiểm duyệt đánh giá (UC-SOC-05) · Phân tích cảm xúc đánh giá bằng PhoBERT (UC-AI-07 — phần backend; phần AI Worker ở [plan_phan_tich_cam_xuc.md](../server-python/plan_phan_tich_cam_xuc.md)) |
| **Tổng** | 45 task + 11 commit, 10 giai đoạn |
| **Nhánh** | `feature/c7-reviews` (R00–R04) → `feature/c7-review-moderation` (R05) → `feature/c7-sentiment-backend` (R06–R09) |
| **Phụ trách** | **Thien211105** (`git config user.name`) |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-05 — **xong 56 / 56**; 3 PR #138, #139, #140 đã merge vào `develop` · UC-AI-07 ✅ khi plan [6] xong (PR #142, #143) — **chuỗi C7 xong 4 / 4** |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Đầu vào đánh giá** (API 7.9) | ☑ | `POST /me/reviews` theo **API 7.9**: `{order_item_id, rating 1–5, content ≤ 1.000 ký tự (bỏ thẻ HTML → chữ thuần), image_object_keys ≤ 5, video_object_key ≤ 1, is_anonymous}` → `201 {id, coins_awarded}` (tên trường theo API, không theo `comment` / `image_keys` của plan) — 2026-12-03 |
| D2 | **Điều kiện được đánh giá** | ☑ | Như đề xuất: cổng `ReviewEligibility.of(orderItemId, userId)` (order cài) → `404 GNE-ORD-4041` không phải dòng của mình / `409 GNE-SOC-4092` đơn chưa `COMPLETED` / `409 GNE-SOC-4091` đã đánh giá (kiểm trước + bắt UNIQUE `order_item_id` khi hai request đua) — 2026-12-03 |
| D3 | **Thời hạn đánh giá** | ☑ | Như đề xuất: không giới hạn thời gian sau khi hoàn tất; không sửa / xóa — 2026-12-03 |
| D4 | **Ảnh / video** | ☑ | Theo **API 4.1** (thay đề xuất webp / 50 MB): `REVIEW_IMAGE` jpeg / png ≤ 5 MB, `REVIEW_VIDEO` mp4 ≤ 30 MB, bucket công khai `review-media`, ai đăng nhập cũng xin link (quyền thật kiểm lúc gửi đánh giá — chỉ nhận `tmp/` của chính người gọi); khóa chính thức `review/{reviewId}/{uuid}.{ext}` (LUU_TRU); cột lưu khóa, API trả URL công khai — 2026-12-03 |
| D5 | **Ẩn tên** | ☑ | Như đề xuất: ẩn tên → ký tự đầu + `***` + ký tự cuối, ảnh đại diện `null`; áp ở trang sản phẩm, Seller, hàng chờ Admin (`reviewer_masked` theo API 11.5) — 2026-12-03 |
| D6 | **Điểm sản phẩm & shop** | ☑ | Tính lại bằng SQL trong cùng transaction: khóa `products` rồi `vendor_profiles` (`FOR UPDATE`, luôn theo thứ tự này — tránh deadlock, và câu tính sau khi khóa thấy đánh giá vừa commit của transaction song song) → `products.rating = AVG` đánh giá hiện (không còn → `NULL`), `vendor_profiles.rating_avg / rating_count`; xóa cache chi tiết sản phẩm / trang shop **sau commit**. `products` không có cột `review_count` (đếm lúc đọc) — 2026-12-03 |
| D7 | **Thưởng 50 Điểm** | ☑ | Như đề xuất: ≥ 1 ảnh **hoặc** video → +50 Điểm `REVIEW_BONUS`, `reference_id = review:{id}`, chống cộng trùng theo tham chiếu; trong transaction lưu đánh giá; ẩn sau đó không thu hồi — 2026-12-03 |
| D8 | **Đánh dấu đơn đã đánh giá** | ☑ | Như đề xuất: `orders.is_reviewed = TRUE` khi mọi dòng của đơn đã có đánh giá (UPDATE có điều kiện `NOT EXISTS`) — tắt `REVIEW` trong `allowed_actions` (C5) — 2026-12-03 |
| D9 | **Trạng thái báo cáo** | ☑ | Migration **`V33__c7_review_moderation.sql`** (số tạm V31; lúc làm lấy V30 vì V29 do C5 chiếm, khi mở PR 2026-12-05 V30 / V31 / V32 đã do C6 / C4 / C8 merge → đổi sang V33, chép lại CHECK của V32): `review_reports.status` (`PENDING`, `RESOLVED_HIDDEN`, `RESOLVED_KEPT`), `resolved_by_staff_id`, `resolved_at`, UNIQUE `(review_id, reporter_id)`, index `(status, review_id)`; index `product_reviews (product_id, is_visible, helpful_count DESC)` (`(vendor_id, created_at DESC)` đã có ở V9) + index một phần cho quét lại cảm xúc — 2026-12-03 |
| D10 | **Báo cáo** (API 7.10) | ☑ | Lý do theo **UC / API 7.10**: `SPAM`, `OFFENSIVE`, `FAKE_PURCHASE` (bỏ `OTHER` của plan — CHECK V9 giữ nguyên), `note ≤ 300`. Người đăng nhập (khách / shop — VENDOR ⊃ CUSTOMER) báo cáo được đánh giá đang hiện bất kỳ trừ của chính mình (`422 GNE-VAL-4220` trường `review_id`); STAFF / ADMIN → `403 GNE-SEC-4030` (họ kiểm duyệt trực tiếp); đánh giá ẩn / không có → `404 GNE-SYS-4040`; trùng → `409 GNE-SOC-4093` — 2026-12-03 |
| D11 | **Phản hồi của shop** (API 10.8) | ☑ | Theo **API 10.8**: `PUT /seller/reviews/{id}/reply {content ≤ 500}` → `{content, replied_at}`; không thuộc shop → `404 GNE-SYS-4040`; đã phản hồi → `409 GNE-SOC-4094`; SĐT → `422 GNE-SOC-4221` (cụm chữ số có thể ngăn bởi khoảng trắng / `.` / `-`, không dính chữ / số khác, chuẩn hóa ra `0[35789]xxxxxxxx` / `84…` / `+84…`; mã đơn `TR-…`, giá tiền không bị chặn); thông báo `REVIEW_REPLIED` (nhóm `ORDER`, link `PRODUCT`) — 2026-12-03 |
| D12 | **Danh sách** | ☑ | Công khai `GET /public/products/{id}/reviews?rating&has_media&sort=HELPFUL|NEWEST&page&size` — **phân trang số trang** (thay cursor của API 5.8: trang sản phẩm SSR có link `?review_page=n` cho SEO), phần tử + `summary {rating_avg, rating_count, counts{ALL,5..1,WITH_MEDIA}}` theo API 5.8, `is_helpful_by_me` chỉ khi có token. Shop `GET /seller/reviews?filter=ALL|UNREPLIED|LOW_RATING&page&size` theo API 10.8 (+ `sentiment`, không có ở trang công khai) — 2026-12-03 |
| D13 | **Hữu ích** (API 7.10) | ☑ | Như đề xuất: `PUT / DELETE /reviews/{id}/helpful-vote` idempotent → `{helpful_count, is_helpful_by_me}`; `helpful_count` chỉ đổi khi dòng thật sự chèn (`ON CONFLICT DO NOTHING`) / xóa; tự bấm → `422 GNE-VAL-4220` trường `review_id` — 2026-12-03 |
| D14 | **Hàng chờ kiểm duyệt** (API 11.5) | ☑ | Theo **API 11.5** + thứ tự của **UC-SOC-05 b2 / UC-AI-07 b6** (UC thắng API khi lệch): nhóm theo đánh giá, `state` ∈ `PENDING` (còn báo cáo chờ) / `HIDDEN` (đã ẩn) / `RESOLVED` (giữ hiển thị); `PENDING` sắp (1) ≥ 3 báo cáo, (2) `NEGATIVE` & `score ≥ 0,85`, (3) báo cáo mới nhất; thêm `reports[]` (lý do, ghi chú, người báo che tên, có phải shop) + `media` + `summary.counts`. `PATCH /admin/reviews/{id} {is_visible, reason?, note?}`: ẩn → `REVIEW_HIDDEN`, báo cáo chờ → `RESOLVED_HIDDEN`; hiện lại đánh giá đã ẩn → `REVIEW_RESTORED`; giữ → `RESOLVED_KEPT`; ẩn / hiện tính lại điểm (D6). Quyền `MODERATE_REVIEW` — 2026-12-03 |
| D15 | **Hợp đồng AI Worker** | ☑ | Như đề xuất + `callback_url` như KYC: `POST {AI_WORKER_URL}/sentiment {review_id, text, callback_url}` (`X-Internal-Token`) → `202`; worker gọi `PATCH /api/v1/internal/reviews/{id}/sentiment {label, score, model}` → `200 {review_id, overall}`; lưu `{overall, score, model, analyzedAt}`. `AI_WORKER_MODE=stub` → `StubSentimentClient` chấm theo từ khóa rồi gọi cùng `SentimentResultService` — chép sang progress plan [6] (Z00.03) — 2026-12-03 |
| D16 | **Thử lại & quét lại** | ☑ | Như đề xuất: thử lại 2 / 8 / 30 giây trong luồng async (không giữ transaction, cấu hình `genie.sentiment.retry-delays`); `SentimentRescanJob` 15 phút: có chữ, chưa có kết quả, tạo trong 24 giờ và cũ hơn 2 phút (không đua với lần gửi đầu), lô 50 — 2026-12-03 |
| D17 | **Thống kê cảm xúc của shop** (API 10.9 `sentiment`) | ☑ | `GET /seller/analytics/sentiment?range=today|7d|30d|90d|custom&from&to` (range theo màn Phân tích của web): trường của API 10.9 + `weekly[]` (tuần bắt đầu thứ Hai giờ VN) + `top_negative_products[]` (≤ 5); chỉ đánh giá đang hiện, `score ≥ 0,6`; cache `sentiment:vendor:{id}:…` 10 phút, xóa theo tiền tố khi có kết quả mới của shop — 2026-12-03 |
| D18 | **Chạy lại khi đổi mô hình** | ☑ | **Bỏ** (`[-]` — tùy chọn trong plan): đổi mô hình thì chạy `SentimentRescanJob` mở rộng sau; TLCN chỉ một mô hình — 2026-12-03 |
| D19 | **Cờ web** | ☑ | Như đề xuất: `reviews`, `seller-reviews`, `review-moderation`, `sentiment` — 2026-12-03 |
| D20 | **Ngoài phạm vi** | ☑ | Như đề xuất — 2026-12-03 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| R00 | Chuẩn bị | 6 | 0 | 6 / 6 |
| R01 | Tài liệu trước | 3 | 1 | 4 / 4 |
| R02 | Migration & cổng | 4 | 2 | 6 / 6 |
| R03 | Đánh giá đã mua (UC-SOC-03) | 4 | 1 | 5 / 5 |
| R04 | Phản hồi của shop (UC-SOC-04) | 3 | 1 | 4 / 4 |
| R05 | Báo cáo & kiểm duyệt (UC-SOC-05) — nhánh `feature/c7-review-moderation` | 3 | 1 | 4 / 4 |
| R06 | Cảm xúc đánh giá phía backend (UC-AI-07) — nhánh `feature/c7-sentiment-backend` | 5 | 2 | 7 / 7 |
| R07 | Nối web (cờ `reviews`, `seller-reviews`, `review-moderation`, `sentiment`) | 5 | 1 | 6 / 6 |
| R08 | Kiểm thử & chạy thật | 4 | 1 | 5 / 5 |
| R09 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 9 / 9 |
| **Tổng** | | **45** | **11** | **56 / 56** |

## R00 — Chuẩn bị

- [x] **R00.01** Chạy `git config user.name` / `user.email`
- [x] **R00.02** Chốt D1–D20 vào progress.
- [x] **R00.03** Tạo nhánh `feature/c7-reviews` từ `develop`.
- [x] **R00.04** Đọc `Product` (`rating`, `review_count`?), `VendorProfile.applyRating`, `CoinLedgerService.credit`, `UploadService.promoteTo`, `InternalTokenFilter` (đường dẫn nội bộ đang cho phép), CHECK `ck_notifications_type`, `ck_system_logs_action_type` mới nhất.
- [x] **R00.05** Chốt hợp đồng HTTP với plan [6] (Z00.03): request / callback / token / mã lỗi / thời gian chờ
- [x] **R00.06** Đọc màn mock: modal đánh giá (sao, chữ, ảnh / video, ẩn tên), danh sách đánh giá trang sản phẩm (lọc, Hữu ích, Báo cáo), Seller › Đánh giá (3 lọc, phản hồi), Admin › Kiểm duyệt đánh giá (hàng chờ, nhãn AI), khối Cảm xúc ở Seller › Phân tích.

## R01 — Tài liệu trước

- [x] **R01.01** ENTITY 9.1 (ẩn tên D5, không sửa / xóa D3, Điểm thưởng không thu hồi D7), 9.3 (D9), 10.1 (`REVIEW_REPLIED`), Phụ lục A (`REVIEW_RESTORED`, `ReviewReportStatus`), Phụ lục E; LUU_TRU bucket `review-media`.
- [x] **R01.02** API_SPEC
- [x] **R01.03** Usecase.md
- [x] **R01.C1** 🔖 COMMIT `docs(social): specify verified reviews, seller replies, review moderation and sentiment callbacks` · hash: `2fcffd4`

## R02 — Migration & cổng

- [x] **R02.01** `V31__c7_review_moderation.sql` (D9, D11 `REVIEW_REPLIED`, `REVIEW_RESTORED`)
- [x] **R02.02** Cổng trong social + bản mặc định (`ReviewPorts`) + 4 bản cài ở order / catalog / vendor / promotion (D2, D6, D7, D8).
- [x] **R02.03** `UploadPurpose.REVIEW_IMAGE / REVIEW_VIDEO` (D4), `ErrorCode`, `AuditAction`, `NotificationType`.
- [x] **R02.04** Test
- [x] **R02.C1** 🔖 COMMIT `feat(db): add review report states and review indexes` · hash: `3c8ec99`
- [x] **R02.C2** 🔖 COMMIT `feat(social): add review ports implemented by order, catalog, vendor and promotion` · hash: `eb6b84b`

## R03 — Đánh giá đã mua (UC-SOC-03)

- [x] **R03.01** `ReviewService.create` (D1, D2, D6–D8) + `ReviewNames` (D5).
- [x] **R03.02** `ReviewQueryService`
- [x] **R03.03** `HelpfulVoteService` + `ReviewInteractionController` (`PUT / DELETE /reviews/{id}/helpful-vote`) (D13).
- [x] **R03.04** Test
- [x] **R03.C1** 🔖 COMMIT `feat(social): let verified buyers review purchased items with photos and helpful votes` · hash: `b5d9b95`

## R04 — Phản hồi của shop (UC-SOC-04)

- [x] **R04.01** `PhoneNumberGuard` (D11) + `SellerReviewService` + `SellerReviewController` (`GET /seller/reviews`, `PUT /seller/reviews/{id}/reply`).
- [x] **R04.02** Thông báo `REVIEW_REPLIED` (AFTER_COMMIT)
- [x] **R04.03** Test
- [x] **R04.C1** 🔖 COMMIT `feat(social): let sellers reply once to reviews with a phone number guard` · hash: `1a80df0`

## R05 — Báo cáo & kiểm duyệt (UC-SOC-05) — nhánh `feature/c7-review-moderation`

- [x] **R05.01** `ReviewReportService` + `POST /reviews/{id}/reports` (D10).
- [x] **R05.02** `ReviewModerationService` + `AdminReviewModerationController` (D14)
- [x] **R05.03** Test
- [x] **R05.C1** 🔖 COMMIT `feat(social): add review reports and a prioritized moderation queue` · hash: `cc257ae`

## R06 — Cảm xúc đánh giá phía backend (UC-AI-07) — nhánh `feature/c7-sentiment-backend`

- [x] **R06.01** `SentimentDispatcher` (AFTER_COMMIT + `@Async`, bỏ qua đánh giá chỉ có sao) + `SentimentClient` (`HttpSentimentClient` / `StubSentimentClient`, D15) + thử lại (D16).
- [x] **R06.02** `InternalSentimentController` `PATCH /internal/reviews/{id}/sentiment` + `SentimentResultService` (`attachSentiment`, nhãn hợp lệ, `score` 0–1, xóa cache).
- [x] **R06.03** `SentimentRescanJob` (D16).
- [x] **R06.04** `SellerSentimentStats` + `SellerSentimentController` `GET /seller/analytics/sentiment` (D17) + cache.
- [x] **R06.05** Test
- [x] **R06.C1** 🔖 COMMIT `feat(social): send reviews to the sentiment worker and store callback results` · hash: `7f536b3`
- [x] **R06.C2** 🔖 COMMIT `feat(social): serve seller sentiment statistics with a rescan job` · hash: `7645546`

## R07 — Nối web (cờ `reviews`, `seller-reviews`, `review-moderation`, `sentiment`)

- [x] **R07.01** `reviews/review.api.ts` (4 hàm)
- [x] **R07.02** `seller-reviews/review.api.ts`
- [x] **R07.03** `admin-moderation/review.api.ts`
- [x] **R07.04** `seller-analytics` `getSentiment`
- [x] **R07.05** vi / en + `error-codes.ts`; test mapper; kiểm 9 theme, 360 px; `npm run verify`.
- [x] **R07.C1** 🔖 COMMIT `feat(web): connect reviews, seller replies, review moderation and sentiment stats to the real api` · hash: `f0c969c`

## R08 — Kiểm thử & chạy thật

- [x] **R08.01** Seed
- [x] **R08.02** `docs/api-tests/reviews.http`
- [x] **R08.03** `docs/kiem-thu/kich-ban-2026-11-28-c7.md`
- [x] **R08.04** Chạy thật
- [x] **R08.C1** 🔖 COMMIT `docs(social): add review api tests and real-run scenarios` · hash: `acdb106`

## R09 — Hoàn thiện use case & tick tiến độ

- [x] **R09.01** OpenAPI
- [x] **R09.02** `docs/web-backend-handoff.md`
- [x] **R09.03** Usecase.md
- [x] **R09.04** `CHECKLIST_TIEN_DO_UC.md`
- [x] **R09.05** `BAO_CAO_UC_DOC_LAP.md`
- [x] **R09.06** `Quản Lý UseCase.xlsx`
- [x] **R09.07** README ngày (mục 7)
- [x] **R09.C1** 🔖 COMMIT `docs(social): record reviews, replies, moderation and sentiment as implemented` · hash: `aa3f7d2`
- [x] **R09.08** Mở 3 PR xếp chồng vào `develop` (`c7-reviews` → `c7-review-moderation` → `c7-sentiment-backend`).

## Ghi chú

| Task | Ghi chú |
|---|---|
| D9 / R02.01 | Migration lấy **`V30`** (không phải `V31` tạm): `V29` đã do C5 chiếm; C6 đổi sang số kế tiếp khi mở PR (README mục 5 đã ghi) |
| R03.04 – R06.05 | IT dựng đơn `COMPLETED` bằng SQL (`ReviewTestSupport.order`) — luồng đặt / giao / hoàn tất đã có test ở C2 – C5. PhoBERT trong IT là `FakeSentimentClient` (`@Primary`, như `FakeKycVerificationClient`); thử lại 10 ms trong profile test |
| R06 | Cổng `./mvnw verify` toàn bộ 2026-12-03: 373 unit + 590 IT xanh (gồm `ModuleBoundaryTest` với cạnh mới `promotion → social`, `SchemaValidationIT`, `SeedDataIT`) |
| R07 | `npm run verify` xanh. Thêm khối "Xu hướng theo tuần" + "5 sản phẩm nhiều đánh giá tiêu cực" ở Phân tích; nhãn "AI: …" + "Đã bị ẩn" ở Seller › Đánh giá; mã lý do báo cáo web `FAKE_BUYER` → `FAKE_PURCHASE` (theo API); luật chặn SĐT của web chép đúng backend |
| R08.01 | **Không** seed đánh giá (N2) — dữ liệu chạy thật tạo bằng luồng thật |
| R08.04 | Chạy thật 2026-12-03 (Playwright + hệ thống thật, CSDL riêng `genie_c7`): 21 / 22 ca Đạt, chi tiết `docs/kiem-thu/kich-ban-2026-11-28-c7.md` mục 6. TC-C7-20 (AI Worker PhoBERT thật) chờ plan [6] → UC-AI-07 ô *Chạy* `◐` → **2026-12-05 đạt** cùng AI Worker thật (plan [6], `AI_WORKER_MODE=http`) → ☑ |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (45 task, 11 commit, 20 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-12-03 | R00–R02: chốt D1–D20 (theo API_SPEC khi lệch plan; migration lấy `V30`, khi merge `develop` đổi sang `V33`), tài liệu ENTITY / API_SPEC 1.13 / Usecase / LUU_TRU; `V30`, 4 cổng social do order / catalog / vendor / promotion cài | `2fcffd4`, `3c8ec99`, `eb6b84b` (`feature/c7-reviews`) |
| 2026-12-03 | R03–R04: đánh giá đã mua + Hữu ích, Seller › Đánh giá + phản hồi chặn SĐT + thông báo | `b5d9b95`, `1a80df0` (`feature/c7-reviews`) |
| 2026-12-03 | R05: báo cáo + hàng chờ kiểm duyệt ưu tiên | `cc257ae` (`feature/c7-review-moderation`) |
| 2026-12-03 | R06: gửi PhoBERT + callback + quét lại + thống kê; cổng `./mvnw verify` 373 unit + 590 IT xanh | `7f536b3`, `7645546` (`feature/c7-sentiment-backend`) |
| 2026-12-03 | R07: nối web 4 cờ; `npm run verify` xanh | `f0c969c` |
| 2026-12-03 | R08: reviews.http, kịch bản C7, chạy thật Playwright 21 / 22 ca đạt; sửa số đếm tab "Cần chú ý" | `139f51c`, `acdb106` |
| 2026-12-05 | R09: tick 4 UC ở CHECKLIST (40 → 43 ✅), BAO_CAO, Excel (cột S / U / AA + sheet Thành viên), Usecase.md, handoff, README ngày | commit R09.C1 (`feature/c7-sentiment-backend`) |
| 2026-12-05 | R09.08: merge `develop` (C4 / C6 / C8) vào 3 nhánh — migration đổi `V30` → `V33`, chép lại CHECK của `V32`; `./mvnw clean verify` 474 unit + 645 IT xanh, `npm run verify` xanh; mở và merge 3 PR xếp chồng vào `develop` (CI xanh) | PR #138, #139, #140 |
| 2026-12-05 | Plan [6] AI Worker cảm xúc xong (PR #142, #143): TC-C7-20 đạt với AI Worker thật → UC-AI-07 ✅, chuỗi C7 xong 4 / 4 | PR #142, #143 |
