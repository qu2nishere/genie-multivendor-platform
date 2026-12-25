# Bàn giao web → backend: danh sách hàm mock cần nối `/api/v1`

> **Tài liệu lưu trữ, không cập nhật nữa (từ 2026-12-24).** Mọi nhóm trong file này đã nối backend thật. Muốn biết nhóm nào đang gọi thật: `PUBLIC_REAL_API`
> trong `web/.env.example`, phép kiểm `scripts/check-api-flags.mjs`. Hợp đồng API hiện hành: [API_SPEC.md](Document/document/API_SPEC.md).

> Plan chuyển giao diện G13.20 · cập nhật 2026-11-14 · nguồn: mọi `web/src/features/*/infrastructure/*.api.ts`
> và `web/src/shared/api/upload.ts` (bảng ở mục 6 sinh tự động từ mã, rồi đối chiếu `API_SPEC.md`).

Giao diện chạy trên lớp mock (ADR 0003). Mỗi hàm `*.api.ts` đã có **chữ ký cuối cùng** và **nhánh gọi
thật**; khi có backend chỉ cần bỏ nhánh `if (USE_MOCK) { … }`.

## 1. Các bước nối

1. Đặt `PUBLIC_USE_MOCK=false`, `PUBLIC_API_URL` / `INTERNAL_API_URL` trỏ backend (`web/.env`).
2. Với từng hàm ở mục 6: xóa nhánh `if (USE_MOCK)`; giữ DTO (`*.dto.ts`) và mapper (`*.mapper.ts`).
   Sửa đường dẫn theo mục 2 trước khi xóa nhánh mock.
3. Xóa dữ liệu mock: `features/*/infrastructure/*.mock.ts`, `shared/api/mock/` (`seed`, `seller`,
   `admin`, `banners`, `activity`, `placed`), `mockState` / `mockDelay` / `mockFail` trong
   `shared/api/mock.ts`, ảnh `public/img/mock/`, nhân vật nhân viên mock trong `shared/auth/session.ts`
   (`MOCK_USER`, `MOCK_STAFF`, `genie.mock.staff_title`).
4. Xóa 3 hàm chỉ phục vụ mock (mục 5) và chỗ gọi ở tầng `application`.
5. E2E (`web/tests/e2e`) đang dựa trên dữ liệu mock (mã đơn, tài khoản mẫu) — chuyển sang dữ liệu seed
   `R__seed_demo.sql` hoặc chạy với mock bật ở CI.

**Tổng:** 237 hàm có nhánh mock trong 33 nhóm; 238 endpoint khác nhau ở nhánh thật; **21 endpoint
chưa khớp `API_SPEC.md`** (mục 2).

## 2. Endpoint mã đang gọi nhưng API_SPEC chưa có / đặt khác tên

| Mã đang gọi | Theo API_SPEC | Việc cần làm |
|---|---|---|
| ~~`GET /me/wishlist/ids`~~ | `GET /me/wishlist/product-ids` | **Đã sửa** (plan 2026-11-16 wishlist W04.01) |
| ~~`GET /me/shop-follows` · `POST /me/shop-follows` · `DELETE /me/shop-follows/{id}`~~ | `GET /me/following` · `PUT/DELETE /me/following/{shop_id}` · `GET /me/following/shop-ids` | **Đã sửa** (plan 2026-11-16 theo dõi gian hàng F04.01) |
| `GET /public/search/suggest` | `GET /public/search/suggestions` | ✅ Đã sửa (plan 2026-11-17, `d8e824d`) |
| `GET /public/feed` | `GET /public/recommendations?page&size` | ✅ Đã sửa (plan 2026-11-17, `d8e824d`) |
| `GET /public/products/{id}/related` | `GET /public/products/{id}/similar?limit=6` | ✅ Đã sửa (plan 2026-11-17, `d8e824d`) |
| `GET /public/products/facets` | `GET /public/products?…&include_facets=true` (trả cùng danh sách) | ✅ Đã sửa (plan 2026-11-17, `d8e824d`) |
| ~~`POST /me/notifications/{id}/read` · `POST /me/notifications/read-all`~~ | `PATCH /me/notifications/{id}` · `POST /me/notifications/mark-all-read` | ✅ Đã sửa (plan 2026-11-26 thông báo N05.04, `10f2e2e`) |
| `POST /reviews/{reviewId}/helpful` | `PUT` / `DELETE /reviews/{id}/helpful-vote` | Sửa mã (bỏ hữu ích = `DELETE`) |
| ~~`POST /public/banners/{id}/events`~~ | `POST /public/banner-events` (id trong body) | **Đã sửa** (plan 2026-11-16 banner B06.03) |
| ~~`GET /public/shops/{shopId}/vouchers`~~ | `GET /public/vouchers?shop_id=` | ✅ Đã sửa (plan 2026-11-26 voucher V08.01, `d24ed35`) |
| `POST` / `DELETE /me/identities/GOOGLE` | `POST /me/identities/{provider}` (`google` chữ thường) | Sửa mã |
| `GET /public/campaigns/{slug}` · `GET /public/campaigns/slugs` | Chưa có — spec dựng trang chiến dịch bằng `GET /public/products?discount_min=` + `GET /public/vouchers?code=` | **Bổ sung spec** (trang `/campaign/[slug]` cần tiêu đề, banner, mốc thời gian, mã voucher; sitemap cần danh sách slug) |
| ~~`GET /public/categories/{categoryId}/attribute-filters`~~ | Không làm endpoint riêng — dùng `summary.facets.attribute` của `GET /public/products?category_id=&include_facets=true` (API 5.3) | **Đã xử lý** 2026-11-24 (plan `2026-11-24/server-spring/plan_hoan_thien_b1_b2_b3.md` D9, H11) |
| `GET /public/brands/verified` | Chưa có | **Bổ sung spec** hoặc trả cờ `verified` trong facet thương hiệu (dấu tích ở bộ lọc Thương hiệu) |
| `GET /public/variants?ids=` | Chưa có | **Bổ sung spec** — giỏ khách lưu SKU, cần tra dòng hiển thị (G10.02) |
| ~~`GET /public/shops/shipping-policies?ids=`~~ | **Đã bỏ** (plan C2 O06.02, 2026-11-26) — phí ship trang Giỏ / Thanh toán lấy từ `POST /me/checkout/preview` (6.8: `base_shipping_fee`, `free_ship_threshold`, `is_estimated_fee`) | — |

## 3. Trường dữ liệu client cần mà API_SPEC chưa có

| Trường | Ở đâu | Lý do |
|---|---|---|
| `product_slug` | dòng giỏ (6.1), `$OrderItem` (7.x) | Liên kết sản phẩm chuẩn `/p/{slug}-{id}` (R16) — không có thì phải gọi thêm chi tiết sản phẩm |
| `order_id` | thông báo loại đơn hàng (`target`) | Route theo dõi đơn dùng id; hiện tách số từ mã `TR-…` (G10.60) |
| `category_name` | dòng giỏ | Chỉ mock dùng để áp voucher theo ngành phía client — **bỏ** khi server tính giá |

`createCheckout` ở mock nhận thêm bảng giá client tính (`CheckoutQuote`) vì mock không có engine giá —
khi nối, server tính lại và client **không** gửi kèm.

## 4. Chức năng đang thay tạm, chờ hạ tầng thật

| Chức năng | Hiện tại (mock) | Khi có backend |
|---|---|---|
| ~~Chat thời gian thực (8.x)~~ | ✅ **Đã nối** (plan 2026-11-26 chat M06, cờ `chat`, `0018b21`) — `/user/queue/chat` qua hub WebSocket, gửi `/app/chat.send` (REST dự phòng cùng `client_message_id`); hỏi lại 30 giây chỉ khi mất kết nối | — |
| Xuất CSV (sổ cái 11.9, báo cáo Tổng quan Admin / Seller) — nhật ký 11.10 đã gọi `…/export` thật | Tạo CSV ở trình duyệt từ dòng đang lọc | Gọi endpoint `…/export` của spec (tệp lớn, đúng toàn bộ dữ liệu) |
| Phiếu gửi hàng | `window.print()` trang HTML | PDF A6 của hãng vận chuyển |
| Chọn shop đích cho banner (Admin) | `shop.listShops` công khai | `GET /admin/shops` |
| Đề xuất danh mục Seller ↔ Admin | Hai kho mock riêng | Cùng bảng `category_proposals` |
| Banner trang chủ | Admin sửa trong phiên tab; storefront SSR đọc bộ gốc | Cùng bảng banner |
| Tải tệp (ảnh, video, giấy tờ KYC) | Bỏ qua bước PUT MinIO, trả `object_key` giả | `POST /uploads/presigned-urls` → PUT MinIO (đã có ở nhánh thật `shared/api/upload.ts`) |
| Đăng nhập Google / Zalo | Hộp "Tiếp tục với Google" đăng nhập ngay | `GET /auth/oauth/{provider}/authorize` (đã có ở nhánh thật) |
| Thanh toán VNPAY | Cổng mô phỏng trong trang | Chuyển tới `payment_url` — **nối ở plan C3** (`PUBLIC_REAL_API=…,checkout,payment`); backend `PAYMENT_MODE=stub` trả trang giả lập cổng của backend |
| Thanh toán VietQR | Mock tự báo đã nhận tiền sau ~12 giây | Ảnh `qr_image_url` (SePay) + hỏi 6.11 mỗi 3 giây + nghe `/user/queue/payments`; backend để `SEPAY_MODE=stub` thì không có mã QR, thay bằng nút "Giả lập đã chuyển khoản" (`POST /dev/payments/sepay/transfers`) — **nối ở plan C3** |

## 5. Hàm chỉ có ở mock — xóa khi nối

| Hàm | Tệp | Dùng ở |
|---|---|---|
| ~~`mockTyping`~~ | `chat/infrastructure/chat.api.ts` | Chỉ còn ở nhánh mock — chạy thật dùng gói `TYPING` (`/app/chat.typing`, plan chat M06) |
| `settleMockPayment` | `checkout/infrastructure/checkout.api.ts` | cổng VNPAY mô phỏng (`useCheckout`) — chỉ còn ở nhánh mock (plan C3: nhánh thật không gọi) |
| `markReported` | `seller-reviews/infrastructure/review.api.ts` | đánh dấu đã báo cáo trong kho mock (`useShopReviews`) — server trả `is_reported_by_me` |

## 6. Toàn bộ hàm có nhánh mock (sinh từ mã)

Cột "Endpoint" là đường dẫn ở nhánh gọi thật hiện tại (tiền tố `/api/v1`); `{x}` là tham số đường dẫn.

### `shared/api`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `uploadFile` | upload.ts | `POST /uploads/presigned-urls` |

### `account`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getProfile` | account.api.ts | `GET /me/profile` |
| `updateProfile` | account.api.ts | `PATCH /me/profile` |
| `requestEmailChange` | account.api.ts | `POST /me/email-change-requests` |
| `getLoginMethods` | account.api.ts | `GET /me/login-methods` |
| `linkGoogle` | account.api.ts | `POST /me/identities/GOOGLE` |
| `unlinkGoogle` | account.api.ts | `DELETE /me/identities/GOOGLE` |
| `verifyPassword` | account.api.ts | `POST /me/password/verify` |
| `requestStepUp` | account.api.ts | `POST /me/otp-challenges` |
| `resendStepUp` | account.api.ts | `POST /me/otp-challenges/{challengeId}/resend` |
| `changePassword` | account.api.ts | `PUT /me/password` |
| `listDevices` | account.api.ts | `GET /me/sessions` |
| `logoutDevices` | account.api.ts | `DELETE /me/sessions`<br>`DELETE /me/sessions/{id}` |
| `requestDeletion` | account.api.ts | `PUT /me/deletion-request` |
| `cancelDeletion` | account.api.ts | `DELETE /me/deletion-request` |
| `listAddresses` | address.api.ts | `GET /me/addresses` |
| `createAddress` | address.api.ts | `POST /me/addresses` |
| `updateAddress` | address.api.ts | `PUT /me/addresses/{id}` |
| `setDefaultAddress` | address.api.ts | `PATCH /me/addresses/{id}` |
| `deleteAddress` | address.api.ts | `DELETE /me/addresses/{id}` |
| `listProvinces` | address.api.ts | `GET /public/regions/provinces` |
| `listDistricts` | address.api.ts | `GET /public/regions/provinces/{provinceId}/districts` |
| `listWards` | address.api.ts | `GET /public/regions/districts/{districtId}/wards` |
| `reverseGeocode` | address.api.ts | `GET /public/regions/reverse-geocode` |

### `admin-catalog`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getCategoryTree` | catalog.api.ts | `GET /admin/categories`  — **đã nối** (`PUBLIC_REAL_API=admin-catalog`, plan B2) |
| `createCategory` | catalog.api.ts | `POST /admin/categories`  — **đã nối** (`PUBLIC_REAL_API=admin-catalog`, plan B2) |
| `updateCategory` | catalog.api.ts | `PATCH /admin/categories/{id}`  — **đã nối** (`PUBLIC_REAL_API=admin-catalog`, plan B2) |
| `deleteCategory` | catalog.api.ts | `DELETE /admin/categories/{id}`  — **đã nối** (`PUBLIC_REAL_API=admin-catalog`, plan B2) |
| `listAttributes` | catalog.api.ts | `GET /admin/categories/{categoryId}/attributes`  — **đã nối** (`PUBLIC_REAL_API=admin-catalog`, plan B2) |
| `setAttributeActive` | catalog.api.ts | `PATCH /admin/categories/{categoryId}/attributes/{code}`  — **đã nối** (`PUBLIC_REAL_API=admin-catalog`, plan B2) |
| `listProposals` | catalog.api.ts | `GET /admin/category-proposals` |
| `approveProposal` | catalog.api.ts | `POST /admin/category-proposals/{id}/approve` |
| `rejectProposal` | catalog.api.ts | `POST /admin/category-proposals/{id}/reject` |
| `listCatalogProducts` | catalog.api.ts | `GET /admin/products` |
| `runProductCommand` | catalog.api.ts | `POST /admin/products/{id}/approve`<br>`POST /admin/products/{id}/reject`<br>`POST /admin/products/{id}/lock`<br>`POST /admin/products/{id}/unlock` |

### `admin-dashboard`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getDashboardFinance` | dashboard.api.ts | `GET /admin/dashboard/finance` — **đã nối** (`PUBLIC_REAL_API=admin-dashboard`, plan C10) |
| `getGmvChart` | dashboard.api.ts | `GET /admin/dashboard/gmv-chart` — **đã nối** (`PUBLIC_REAL_API=admin-dashboard`, plan C10) |
| `getOperations` | dashboard.api.ts | `GET /admin/dashboard/operations` — **đã nối** (`PUBLIC_REAL_API=admin-dashboard`, plan C10) |
| `listGrowingShops` | dashboard.api.ts | `GET /admin/dashboard/growing-shops` — **đã nối** (`PUBLIC_REAL_API=admin-dashboard`, plan C10); `gmv` chỉ có khi có `VIEW_FINANCE` |
| `exportDashboardCsv` | dashboard.api.ts | `GET /admin/dashboard/export?month` — **đã nối** (`PUBLIC_REAL_API=admin-dashboard`, plan C10); CSV do server sinh (mock: màn tự dựng) |
| `getAdminQueues` | queues.api.ts | `GET /admin/queues` — **đã nối** (`PUBLIC_REAL_API=admin-dashboard`, plan C10); chỉ khóa thuộc quyền người gọi |

### `admin-disputes`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listDisputes` | dispute.api.ts | `GET /admin/disputes` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `resolveDispute` | dispute.api.ts | `POST /admin/disputes/{id}/resolve` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `confirmReturnReceived` | dispute.api.ts | `POST /admin/disputes/{id}/confirm-return-received` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `reopenDispute` | dispute.api.ts | `POST /admin/disputes/{id}/reopen` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `freezeEscrow` | dispute.api.ts | `POST /admin/escrows/{escrowId}/freeze` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `unfreezeEscrow` | dispute.api.ts | `POST /admin/escrows/{escrowId}/unfreeze` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `syncRefund` | dispute.api.ts | `POST /admin/refunds/{refundId}/sync` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `retryRefund` | dispute.api.ts | `POST /admin/refunds/{refundId}/retry` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |
| `markRefundTransferred` | dispute.api.ts | `POST /admin/refunds/{refundId}/mark-transferred` — **đã nối** (`PUBLIC_REAL_API=admin-disputes`, plan C8) |

### `admin-finance`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listWithdrawals` | finance.api.ts | `GET /admin/withdrawals` — **đã nối** (`PUBLIC_REAL_API=admin-withdrawals`, plan C9) |
| `approveWithdrawal` | finance.api.ts | `POST /admin/withdrawals/{id}/approve` — **đã nối** (`PUBLIC_REAL_API=admin-withdrawals`, plan C9) |
| `getWithdrawalTransfer` | finance.api.ts | `GET /admin/withdrawals/{id}/transfer` — **đã nối** (`PUBLIC_REAL_API=admin-withdrawals`, plan C9) |
| `rejectWithdrawal` | finance.api.ts | `POST /admin/withdrawals/{id}/reject` — **đã nối** (`PUBLIC_REAL_API=admin-withdrawals`, plan C9) |
| `completeWithdrawal` | finance.api.ts | `POST /admin/withdrawals/{id}/complete` — **đã nối** (`PUBLIC_REAL_API=admin-withdrawals`, plan C9) |
| `getCommission` | finance.api.ts | `GET /admin/commission-settings`  — **đã nối** (`PUBLIC_REAL_API=commission`, plan B2) |
| `saveDefaultRate` | finance.api.ts | `PATCH /admin/commission-settings`  — **đã nối** (`PUBLIC_REAL_API=commission`, plan B2) |
| `saveCategoryRates` | finance.api.ts | `PATCH /admin/commission-settings`  — **đã nối** (`PUBLIC_REAL_API=commission`, plan B2) |
| `listLedger` | finance.api.ts | `GET /admin/ledger-entries` — **đã nối** (`PUBLIC_REAL_API=ledger`, plan C10); 11 tài khoản kế toán thật, `summary.debit_total / credit_total` |
| `exportLedger` | finance.api.ts | `GET /admin/ledger-entries/export` — **đã nối** (`PUBLIC_REAL_API=ledger`, plan C10); `X-Truncated` khi > 100.000 dòng |
| `listCodRemittances` | finance.api.ts | `GET /admin/cod-remittances` |
| `getCodRemittance` | finance.api.ts | `GET /admin/cod-remittances/{id}` |
| `previewReconciliation` | finance.api.ts | `POST /admin/cod-remittances/{id}/reconciliation-preview` |
| `confirmReconciliation` | finance.api.ts | `POST /admin/cod-remittances/{id}/confirm` |

### `admin-kyc`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listKycSubmissions` | kyc.api.ts | `GET /admin/kyc-submissions`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `getKycSubmission` | kyc.api.ts | `GET /admin/kyc-submissions/{id}`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `approveKyc` | kyc.api.ts | `POST /admin/kyc-submissions/{id}/approve`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `rejectKyc` | kyc.api.ts | `POST /admin/kyc-submissions/{id}/reject`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `requestKycSupplement` | kyc.api.ts | `POST /admin/kyc-submissions/{id}/request-supplement`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `requeueKyc` | kyc.api.ts | `POST /admin/kyc-submissions/{id}/requeue`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |

### `admin-marketing`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listPlatformVouchers` | marketing.api.ts | `GET /admin/vouchers` — **đã nối** (`PUBLIC_REAL_API=admin-vouchers`, plan 2026-11-26 voucher) |
| `getPlatformVoucher` | marketing.api.ts | `GET /admin/vouchers/{id}` — **đã nối** |
| `savePlatformVoucher` | marketing.api.ts | `PUT /admin/vouchers/{id}`<br>`POST /admin/vouchers` — **đã nối** |
| `disablePlatformVoucher` | marketing.api.ts | `PATCH /admin/vouchers/{id}` — **đã nối** |
| `deletePlatformVoucher` | marketing.api.ts | `DELETE /admin/vouchers/{id}` — **đã nối** |
| `listCampaigns` | marketing.api.ts | `GET /admin/flash-sales` — **đã nối** (`PUBLIC_REAL_API=admin-flash-sales`, plan C6) |
| `getCampaign` | marketing.api.ts | `GET /admin/flash-sales/{id}` — **đã nối** (`PUBLIC_REAL_API=admin-flash-sales`, plan C6) |
| `createCampaign` | marketing.api.ts | `POST /admin/flash-sales` — **đã nối** (`PUBLIC_REAL_API=admin-flash-sales`, plan C6) |
| `scheduleCampaign` | marketing.api.ts | `POST /admin/flash-sales/{id}/schedule` — **đã nối** (`PUBLIC_REAL_API=admin-flash-sales`, plan C6) |
| `endCampaign` | marketing.api.ts | `POST /admin/flash-sales/{id}/end` — **đã nối** (`PUBLIC_REAL_API=admin-flash-sales`, plan C6) |
| `reviewFlashItem` | marketing.api.ts | `PATCH /admin/flash-sales/{campaignId}/items/{itemId}` — **đã nối** (`PUBLIC_REAL_API=admin-flash-sales`, plan C6) |
| `listBanners` | marketing.api.ts | `GET /admin/banners` — **đã nối** (`PUBLIC_REAL_API=banner`) |
| `saveBanner` | marketing.api.ts | `PUT /admin/banners/{id}`<br>`POST /admin/banners` — **đã nối** (`PUBLIC_REAL_API=banner`) |
| `setBannerActive` | marketing.api.ts | `PATCH /admin/banners/{id}` — **đã nối** (`PUBLIC_REAL_API=banner`) |
| `deleteBanner` | marketing.api.ts | `DELETE /admin/banners/{id}` — **đã nối** (`PUBLIC_REAL_API=banner`) |
| `listPlatformNotifications` | marketing.api.ts | `GET /admin/platform-notifications` — **đã nối** (`PUBLIC_REAL_API=platform-notifications`, plan 2026-11-26 thông báo) |
| `getPlatformNotification` | marketing.api.ts | `GET /admin/platform-notifications/{id}` — **đã nối** (`PUBLIC_REAL_API=platform-notifications`, plan 2026-11-26 thông báo) |
| `savePlatformNotification` | marketing.api.ts | `PUT /admin/platform-notifications/{id}`<br>`POST /admin/platform-notifications` — **đã nối** (`PUBLIC_REAL_API=platform-notifications`) |
| `deletePlatformNotification` | marketing.api.ts | `DELETE /admin/platform-notifications/{id}` — **đã nối** (`PUBLIC_REAL_API=platform-notifications`, plan 2026-11-26 thông báo) |

### `admin-moderation`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listModeration` | moderation.api.ts | `GET /admin/product-moderation` |
| `getModeration` | moderation.api.ts | `GET /admin/product-moderation/{id}` |
| `approveProduct` | moderation.api.ts | `POST /admin/products/{id}/approve` |
| `rejectProduct` | moderation.api.ts | `POST /admin/products/{id}/reject` |
| `requeueProduct` | moderation.api.ts | `POST /admin/products/{id}/requeue` |
| `assignModerator` | moderation.api.ts | `PUT /admin/products/{id}/assignee` |
| `listModerators` | moderation.api.ts | `GET /admin/moderators` |
| `saveModeratorAvailability` | moderation.api.ts | `PUT /admin/moderators/availability` |
| `redistributeQueue` | moderation.api.ts | `POST /admin/moderators/redistribute` |
| `listReviewReports` | review.api.ts | `GET /admin/review-reports` — **đã nối** (cờ `review-moderation`, plan C7) |
| `setReviewVisibility` | review.api.ts | `PATCH /admin/reviews/{reviewId}` — **đã nối** (cờ `review-moderation`) |

### `admin-system`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getAdminMe` | me.api.ts | `GET /admin/me` — **đã nối** (theo nhóm `auth`, plan B1) |
| `listStaff` | system.api.ts | `GET /admin/staff` — **đã nối** (`PUBLIC_REAL_API=rbac`; trạng thái `INVITATION_EXPIRED` + `invitation_expires_at`) |
| `inviteStaff` | system.api.ts | `POST /admin/staff/invitations` — **đã nối** (`rbac`) |
| `resendInvitation` | system.api.ts | `POST /admin/staff/{id}/invitations/resend` — **đã nối** (`rbac`) |
| `updateStaffPermissions` | system.api.ts | `PUT /admin/staff/{id}/permissions` — **đã nối** (`rbac`) |
| `lockStaff` | system.api.ts | `POST /admin/staff/{id}/lock` — **đã nối** (`rbac`) |
| `unlockStaff` | system.api.ts | `POST /admin/staff/{id}/unlock` — **đã nối** (`rbac`) |
| `deleteStaff` | system.api.ts | `DELETE /admin/staff/{id}` — **đã nối** (`rbac`) |
| `listUsers` | system.api.ts | `GET /admin/users` — **đã nối** (`PUBLIC_REAL_API=users`, plan B1 R05; số đơn / cảnh báo tạm 0 tới khi module order / support cài cổng) |
| `suspendUser` | system.api.ts | `POST /admin/users/{id}/suspend` — **đã nối** (`users`) |
| `reactivateUser` | system.api.ts | `POST /admin/users/{id}/reactivate` — **đã nối** (`users`) |
| `auditNow` | system.api.ts | `GET /admin/audit-logs` — **đã nối** (`PUBLIC_REAL_API=audit`) |
| `listAuditLogs` | system.api.ts | `GET /admin/audit-logs` — **đã nối** (`PUBLIC_REAL_API=audit`); xuất: `exportAuditLogs` → `GET /admin/audit-logs/export` |
| `updateAdminMe` | system.api.ts | `PATCH /admin/me` — **đã nối** (theo nhóm `auth`, plan B1) |

### `auth`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `login` | auth.api.ts | `POST /auth/sessions` |
| `requestOtp` | auth.api.ts | `POST /auth/otp-challenges` |
| `resendOtp` | auth.api.ts | `POST /auth/otp-challenges/{challengeId}/resend` |
| `verifyOtp` | auth.api.ts | `POST /auth/otp-challenges/{challengeId}/verify` |
| `register` | auth.api.ts | `POST /auth/registrations` |
| `resetPassword` | auth.api.ts | `POST /auth/password-resets` |
| `logout` | auth.api.ts | `DELETE /auth/sessions/current` |

### `cart`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `fetchCart` | cart.api.ts | `GET /me/cart` — **nối ở plan C2** (`PUBLIC_REAL_API=cart`) |
| `addCartItem` | cart.api.ts | `POST /me/cart/items` — **nối ở plan C2** |
| `updateCartItem` | cart.api.ts | `PATCH /me/cart/items/{id}` — **nối ở plan C2** |
| `removeCartItems` | cart.api.ts | `DELETE /me/cart/items` — **nối ở plan C2** |
| `addCartItemsBatch` | cart.api.ts | `POST /me/cart/items/batch` — **nối ở plan C2** |
| `mergeCart` | cart.api.ts | `POST /me/cart/merge` — **nối ở plan C2** (trả thêm `skipped`, `adjusted` — API 6.7) |
| `resolveGuestItems` | cart.api.ts | `GET /public/variants?ids=` — **nối ở plan C2** (chỉ gửi id, số lượng ghép ở client) |
| `getVariantChoice` | cart.api.ts | `GET /public/products/{productId}/variants` |

### `catalog`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listCategories` | catalog.api.ts | `GET /public/categories`  — **đã nối** (`PUBLIC_REAL_API=catalog`, plan B2) |
| `getCategoryBySlug` | catalog.api.ts | `GET /public/categories/{slug}`  — **đã nối** (`PUBLIC_REAL_API=catalog`, plan B2) |
| ~~`listAttributeFilters`~~ | catalog.api.ts | **Đã bỏ** 2026-11-24 — thuộc tính lọc lấy từ `summary.facets.attribute` (API 5.3, D9) |
| `listVerifiedBrands` | catalog.api.ts | `GET /public/brands/verified` — **đã nối** (`PUBLIC_REAL_API=brands`) |

### `chat`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listConversations` | chat.api.ts | `GET /me/conversations` — **đã nối** (`PUBLIC_REAL_API=chat`, plan 2026-11-26 chat) |
| `openConversation` | chat.api.ts | `POST /me/conversations` — **đã nối** |
| `listMessagesPage` | chat.api.ts | `GET /me/conversations/{conversationId}/messages?before=` — **đã nối** (cursor) |
| `mockTyping` | chat.api.ts | — (mock; thật = gói `TYPING`) |
| `sendMessage` | chat.api.ts | `POST /me/conversations/{conversationId}/messages` — **đã nối** (dự phòng của `/app/chat.send`) |
| `markRead` | chat.api.ts | `POST /me/conversations/{conversationId}/read` — **đã nối** (dự phòng của `/app/chat.read`) |
| `listConversationOrders` | chat.api.ts | `GET /me|seller/conversations/{id}/orders` (8.6) — **đã nối** |
| `listSellerConversations` | seller-chat.api.ts | `GET /seller/conversations` — **đã nối** |
| `listSellerMessagesPage` | seller-chat.api.ts | `GET /seller/conversations/{id}/messages?before=` — **đã nối** |
| `sendSellerMessage` | seller-chat.api.ts | `POST /seller/conversations/{id}/messages` — **đã nối** |
| `markSellerRead` | seller-chat.api.ts | `POST /seller/conversations/{id}/read` — **đã nối** |

### `checkout`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `createCheckout` | checkout.api.ts | `POST /me/checkout-sessions` — khối `payment` (`status`, `payment_url`, `vietqr.qr_image_url`) chỉ giữ khi có cờ `payment` (plan C3) |
| `getCheckoutSession` | checkout.api.ts | `GET /me/checkout-sessions/{id}` |
| `retryPayment` | checkout.api.ts | `POST /me/checkout-sessions/{id}/payments` — **nối ở plan C3** (trả lại cả phiên) |
| `simulateBankTransfer` | checkout.api.ts | `POST /dev/payments/sepay/transfers` — chỉ khi backend để `SEPAY_MODE=stub` |
| `settleMockPayment` | checkout.api.ts | — (chỉ mock) |
| `getShipPolicies` | shipping.api.ts | `POST /me/checkout/preview` — **nối ở plan C2** (`PUBLIC_REAL_API=checkout`; thay cho `shipping-policies`) |
| `previewPricing` | shipping.api.ts | `POST /me/checkout/preview` (`vouchers`, `use_coins`) — **đã nối** (`PUBLIC_REAL_API=checkout,checkout-vouchers`, plan C6 X08): Giỏ / Thanh toán lấy số giảm, phân bổ, bộ tốt nhất, Điểm, giá Flash từ server; đặt hàng gửi id voucher số. Từ policy 2.2 trả thêm `carriers` (hãng để khách chọn), `payment_methods` (phương thức bị khóa và mức tối thiểu), `coin_limit` |

### `coins`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getCoins` | coins.api.ts | `GET /me/coins` — **đã nối** (`PUBLIC_REAL_API=coins`) |
| `listCoinTxns` | coins.api.ts | `GET /me/coins/transactions` — **đã nối** (`PUBLIC_REAL_API=coins`) |
| `listCoinRewards` | coins.api.ts | `GET /public/coin-rewards` — **đã nối** (`PUBLIC_REAL_API=coins`) |
| `checkIn` | coins.api.ts | `POST /me/coins/check-ins` — **đã nối** |
| `redeemReward` | coins.api.ts | `POST /me/coins/redemptions` — **đã nối** |

### `notifications`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listNotifications` | notifications.api.ts | `GET /me/notifications?category&cursor&limit` — **đã nối** (`PUBLIC_REAL_API=notifications`, plan 2026-11-26 thông báo) |
| `markAllNotificationsRead` | notifications.api.ts | `POST /me/notifications/mark-all-read` — **đã nối** |
| `markNotificationRead` | notifications.api.ts | `PATCH /me/notifications/{id}` — **đã nối** |
| (realtime) | `notificationStream.ts` qua `shared/realtime/realtimeHub.ts` | WS `/user/queue/notifications` + `/topic/platform` (API 13) — một kết nối dùng chung cả ứng dụng |

### `orders`

Cờ `orders` trong `PUBLIC_REAL_API` (plan `plan/2026-11-30/c5.md`). Nút trên thẻ / chi tiết chỉ đọc `allowed_actions` server trả; `allowedActions()` chỉ còn cho nhánh mock.

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listOrders` | order.api.ts | `GET /me/orders?status_group&cursor&limit` — **nối ở plan C5** (phong bì `pagination` + `summary.counts`, "Xem thêm") |
| `getOrder` | order.api.ts | `GET /me/orders/{id}` — **nối ở plan C5** (`milestones`, `shipment.events[].source`) |
| `cancelOrder` | order.api.ts | `POST /me/orders/{id}/cancel` — **nối ở plan C5** (`409 GNE-ORD-4092` đọc `details.hint`) |
| `cancelSession` | order.api.ts | `POST /me/checkout-sessions/{id}/cancel` (6.13) — **nối ở plan C5** (nhóm đơn chờ thanh toán) |
| `confirmReceipt` | order.api.ts | `POST /me/orders/{id}/confirm-receipt` — **nối ở plan C5** (COD chưa đối soát → `message = COD_AWAITING_REMITTANCE`) |

### `product`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listProducts` | product.api.ts | `GET /public/products` |
| `getFacets` | product.api.ts | `GET /public/products/facets` |
| `getProduct` | product.api.ts | `GET /public/products/{id}` |
| `listRelated` | product.api.ts | `GET /public/products/{id}/related` |
| `listProductsByIds` | product.api.ts | `GET /public/products` |
| `listFeed` | product.api.ts | `GET /public/feed` |
| `fetchWishlistIds` | wishlist.api.ts | `GET /me/wishlist/product-ids` — **đã nối** (`PUBLIC_REAL_API=wishlist`) |
| `setWishlisted` | wishlist.api.ts | `PUT /me/wishlist/{productId}`<br>`DELETE /me/wishlist/{productId}` — **đã nối** |
| `listWishlist` | wishlist.api.ts | `GET /me/wishlist` (+ `summary.total`, `product_slug`) — **đã nối** |

### `promotions`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listLiveBanners` | banner.api.ts | `GET /public/banners?positions=&category_id=` — **đã nối** (`PUBLIC_REAL_API=banner`) |
| `trackBanner` | banner.api.ts | `POST /public/banner-events` (gom lô 5 giây + `sendBeacon`) — **đã nối** |
| `getCampaign` | campaign.api.ts | `GET /public/campaigns/{slug}` — **đã nối** (`PUBLIC_REAL_API=campaigns`) |
| `listCampaignSlugs` | campaign.api.ts | `GET /public/campaigns/slugs` — **đã nối** (`PUBLIC_REAL_API=campaigns`) |
| `listMyVouchers` | voucher.api.ts | `GET /me/vouchers?state=` — **đã nối** (`PUBLIC_REAL_API=vouchers`, plan 2026-11-26 voucher) |
| `getVouchersByCodes` | voucher.api.ts | `GET /public/vouchers?codes=` — **đã nối** |
| `listFeaturedVouchers` | voucher.api.ts | `GET /public/vouchers?featured=true` — **đã nối** (trang chủ, SSR) |
| `saveVoucher` | voucher.api.ts | `POST /me/vouchers` — **đã nối** |
| `listShopVouchers` | voucher.api.ts | `GET /public/vouchers?shop_id=` — **đã nối** (SSR) |
| `findVoucherByCode` | voucher.api.ts | `POST /me/checkout/applicable-vouchers` (`code`) — **đã nối** (plan C6); Voucher Picker dùng `listApplicableVouchers` khi bật `checkout-vouchers` |
| `listApplicableVouchers` | voucher.api.ts | `POST /me/checkout/applicable-vouchers` — **đã nối** (`PUBLIC_REAL_API=checkout-vouchers`, plan C6 D7) |
| `getCurrentFlashSale` | flash.api.ts | `GET /public/flash-sales/current` — **đã nối** (`PUBLIC_REAL_API=flash-sales`, plan C6 D18; khối FLASH SALE trang chủ) |
| `removeVoucher` | voucher.api.ts | `DELETE /me/vouchers/{id}` — **đã nối** |

### `refunds`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listBanks` | refund.api.ts | `GET /public/banks`  — **đã nối** (`PUBLIC_REAL_API=refunds`; dùng chung danh mục của `vendor`) |
| `createRefund` | refund.api.ts | `POST /me/refund-requests` — **đã nối** (`PUBLIC_REAL_API=refunds`, plan C8) |
| `addEvidence` | refund.api.ts | `POST /me/refund-requests/{id}/evidence` — **đã nối** (`PUBLIC_REAL_API=refunds`, plan C8) |
| `escalateRefund` | refund.api.ts | `POST /me/refund-requests/{id}/escalate` — **đã nối** (`PUBLIC_REAL_API=refunds`, plan C8) |
| `acceptRejection` | refund.api.ts | `POST /me/refund-requests/{id}/accept-rejection` — **đã nối** (`PUBLIC_REAL_API=refunds`, plan C8) |

### `reviews`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
Cờ `reviews` trong `PUBLIC_REAL_API` (plan C7 `plan/2026-11-28/server-spring/plan_danh_gia_c7.md`). SSR gọi không token; trình duyệt tải lại ngay có token để có `is_helpful_by_me`.

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listReviews` | review.api.ts | `GET /public/products/{productId}/reviews?rating&has_media&page&size` — **đã nối** (chip lọc → `rating` / `has_media`; `summary` → số trên chip) |
| `setHelpful` (thay `toggleHelpful`) | review.api.ts | `PUT` / `DELETE /reviews/{reviewId}/helpful-vote` — **đã nối** (đường cũ `POST …/helpful` không có trong API_SPEC 7.10) |
| `reportReview` | review.api.ts | `POST /reviews/{reviewId}/reports` — **đã nối** (lý do `FAKE_BUYER` → `FAKE_PURCHASE`; `409 GNE-SOC-4093` coi như đã báo cáo) |
| `createReview` | review.api.ts | `POST /me/reviews` — **đã nối** (`409 GNE-SOC-4091` → modal chuyển sản phẩm kế) |

### `search`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `fetchTrending` | suggest.api.ts | `GET /public/search/trending` |
| `fetchSuggestions` | suggest.api.ts | `GET /public/search/suggest` |

### `seller-analytics`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getRevenue` | analytics.api.ts | `GET /seller/analytics/revenue` — **đã nối** (`PUBLIC_REAL_API=seller-analytics`, plan C10) |
| `getAnalyticsOverview` | analytics.api.ts | `GET /seller/analytics/overview` — **đã nối** (`PUBLIC_REAL_API=seller-analytics`, plan C10) |
| `getTrafficSources` | analytics.api.ts | `GET /seller/analytics/traffic-sources` — **đã nối** (`PUBLIC_REAL_API=seller-analytics`, plan C10); `conversion_rate` = `null` → ẩn |
| `getTopProducts` | analytics.api.ts | `GET /seller/analytics/top-products` — **đã nối** (`PUBLIC_REAL_API=seller-analytics`, plan C10); `summary.total_revenue` |
| `getSentiment` | analytics.api.ts | `GET /seller/analytics/sentiment` — **đã nối** (cờ riêng `sentiment`, plan C7; thêm `weekly`, `top_negative_products`) |

### `seller-dashboard`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getDashboard` | dashboard.api.ts | `GET /seller/dashboard` — **đã nối** (`PUBLIC_REAL_API=seller-dashboard`, plan C10) |

### `seller-onboarding`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getKyc` | kyc.api.ts | `GET /seller/kyc`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `saveKycDraft` | kyc.api.ts | `PUT /seller/kyc/draft`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `submitKyc` | kyc.api.ts | `POST /seller/kyc/submissions`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `requestManualReview` | kyc.api.ts | `POST /seller/kyc/manual-review-requests`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `registerShop` | registration.api.ts | `POST /me/shop-registrations`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |

### `seller-orders`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getSellerOrder` | fulfillment.api.ts | `GET /seller/orders/{id}` |
| `confirmOrder` | fulfillment.api.ts | `POST /seller/orders/{id}/confirm` |
| `rejectOrder` | fulfillment.api.ts | `POST /seller/orders/{id}/reject` |
| `prepareOrder` | fulfillment.api.ts | `POST /seller/orders/{id}/prepare` |
| `getShippingQuotes` | fulfillment.api.ts | `GET /seller/orders/{id}/shipping-quotes` |
| `getShippingLabel` | fulfillment.api.ts | `GET /seller/orders/{id}/shipping-label` |
| `listSellerOrders` | order.api.ts | `GET /seller/orders` |
| `listSellerRefunds` | refund.api.ts | `GET /seller/refund-requests` — **đã nối** (`PUBLIC_REAL_API=seller-refunds`, plan C8) |
| `actOnRefund` | refund.api.ts | `POST /seller/refund-requests/{id}/{action}` — **đã nối** (`PUBLIC_REAL_API=seller-refunds`, plan C8) |

### `seller-products`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listSellerProducts` | product.api.ts | `GET /seller/products` |
| `getSellerProduct` | product.api.ts | `GET /seller/products/{id}` |
| `saveProduct` | product.api.ts | `PUT /seller/products/{id}`<br>`POST /seller/products` |
| `setProductHidden` | product.api.ts | `PATCH /seller/products/{id}` |
| `deleteProduct` | product.api.ts | `DELETE /seller/products/{id}` |
| `getCategoryTree` | product.api.ts | `GET /public/categories`  — **đã nối** (`PUBLIC_REAL_API=catalog`, plan B2) |
| `getListingRules` | product.api.ts | `GET /seller/categories/{categoryId}/listing-rules` |
| `searchBrands` | product.api.ts | `GET /seller/brands` |
| `createBrand` | product.api.ts | `POST /seller/brands` |
| `listCatalog` | product.api.ts | `GET /seller/categories` |
| `listProposals` | product.api.ts | `GET /seller/category-proposals` |
| `createProposal` | product.api.ts | `POST /seller/category-proposals` |

### `seller-promotions`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getVoucher` | promo.api.ts | `GET /seller/vouchers/{id}` — **đã nối** (`PUBLIC_REAL_API=seller-vouchers`) |
| `saveVoucher` | promo.api.ts | `PUT /seller/vouchers/{id}`<br>`POST /seller/vouchers` — **đã nối** |
| `disableVoucher` | promo.api.ts | `PATCH /seller/vouchers/{id}` — **đã nối** (Flash Sale cùng file vẫn mock — C6) |
| `listFlashCampaigns` | promo.api.ts | `GET /seller/flash-sales` — **đã nối** (`PUBLIC_REAL_API=seller-flash-sales`, plan C6 — đăng ký theo `variant_id`) |
| `listEligible` | promo.api.ts | `GET /seller/flash-sales/{campaignId}/eligible-products` — **đã nối** (`PUBLIC_REAL_API=seller-flash-sales`, plan C6 — đăng ký theo `variant_id`) |
| `listFlashItems` | promo.api.ts | `GET /seller/flash-sales/{campaignId}/items` — **đã nối** (`PUBLIC_REAL_API=seller-flash-sales`, plan C6 — đăng ký theo `variant_id`) |
| `registerFlashItem` | promo.api.ts | `POST /seller/flash-sales/{campaignId}/items` — **đã nối** (`PUBLIC_REAL_API=seller-flash-sales`, plan C6 — đăng ký theo `variant_id`) |

### `seller-reviews`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `listShopReviews` | review.api.ts | `GET /seller/reviews?filter&size` — **đã nối** (cờ `seller-reviews`, plan C7; `media[].type`, `is_visible`, `sentiment`) |
| `replyReview` | review.api.ts | `PUT /seller/reviews/{id}/reply` — **đã nối** (cờ `seller-reviews`) |
| `markReported` | review.api.ts | — |

### `seller-settings`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getSettings` | settings.api.ts | `GET /seller/settings`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `patchSettings` | settings.api.ts | `PATCH /seller/settings`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `savePickupAddress` | settings.api.ts | `PUT /seller/pickup-address` — **đã nối** theo cờ `vendor` (2026-11-25, plan B4 K07; 2 cấp Tỉnh → Phường) |
| `listBanks` | settings.api.ts | `GET /public/banks` |
| `savePayoutAccount` | settings.api.ts | `PUT /seller/payout-account`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `deletePayoutAccount` | settings.api.ts | `DELETE /seller/payout-account`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `startVacation` | settings.api.ts | `PUT /seller/vacation` — **đã nối** (`PUBLIC_REAL_API=vacation`, plan C10); `409 GNE-VND-4092 details.pending_order_codes` (mảng), `422 GNE-VND-4224` |
| `endVacation` | settings.api.ts | `DELETE /seller/vacation` — **đã nối** (`PUBLIC_REAL_API=vacation`, plan C10) |
| `getSellerMe` | shop.api.ts | `GET /seller/me`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |
| `searchSeller` | shop.api.ts | `GET /seller/search` — **đã nối** (`PUBLIC_REAL_API=seller-search`) |
| `getPayoutAccount` | shop.api.ts | `GET /seller/payout-account`  — **đã nối** (`PUBLIC_REAL_API=vendor`) |

### `seller-wallet`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getWallet` | wallet.api.ts | `GET /seller/wallet` — **đã nối** (`PUBLIC_REAL_API=seller-wallet`, plan C9) |
| `listTransactions` | wallet.api.ts | `GET /seller/wallet/transactions` — **đã nối** (`PUBLIC_REAL_API=seller-wallet`, plan C9); `summary.available_months` cho ô chọn tháng |
| `exportTransactions` | wallet.api.ts | `GET /seller/wallet/transactions/export` — **đã nối** (`PUBLIC_REAL_API=seller-wallet`, plan C9); CSV do server sinh (mock: màn tự dựng) |
| `createWithdrawal` | wallet.api.ts | `POST /seller/withdrawals` — **đã nối** (`PUBLIC_REAL_API=seller-wallet`, plan C9) |

### `shop`

| Hàm | Tệp | Endpoint (nhánh thật) |
|---|---|---|
| `getShop` | shop.api.ts | `GET /public/shops/{id}` |
| `listShops` | shop.api.ts | `GET /public/shops` |
| `listFollowedShops` | shop.api.ts | `GET /me/following` (+ `summary.total`) — **đã nối** (`PUBLIC_REAL_API=follow`) |
| `fetchFollowedShopIds` | shop.api.ts | `GET /me/following/shop-ids` — **đã nối** |
| `setFollow` | shop.api.ts | `PUT /me/following/{shop_id}`<br>`DELETE /me/following/{shop_id}` — **đã nối** |

### C4 · 2026-11-30
`seller-orders` nối danh sách, chi tiết, xử lý đơn, báo giá, bàn giao và phiếu PDF. `cod-remittances` nối danh sách, chi tiết, tải CSV và xác nhận đối soát. Chênh lệch phí thật ở `shipment_trackings.shipping_fee_actual` cần được tính khi C3/C10 giải ngân và lập báo cáo.

### C10 · 2026-12-06
Báo cáo nối thật bằng 5 cờ riêng: `vacation` (chế độ nghỉ UC-VND-19), `seller-dashboard` + `seller-analytics` (UC-VND-08; khối Cảm xúc vẫn cờ `sentiment` của C7), `admin-dashboard` (UC-ADM-06, gồm `/admin/queues` và CSV tháng do server sinh), `ledger` (Sổ cái — 11 tài khoản kế toán thật thay 5 tài khoản cũ của bản mẫu). Admin › Tổng quan đọc quyền nhân viên từ `GET /admin/me` (phiên chung chỉ có quyền của ADMIN). Báo cáo đọc thẳng bảng (read-model SQL) và cache Redis 5 phút. Kịch bản: `docs/kiem-thu/kich-ban-2026-11-28-c10.md`.
