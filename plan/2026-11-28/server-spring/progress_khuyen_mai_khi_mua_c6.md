# PROGRESS — Chuỗi C6 Khuyến mãi khi mua (UC-PRO-04 · UC-PRO-10 · UC-PRO-05 · UC-PRO-06)

| | |
|---|---|
| **Plan** | [plan_khuyen_mai_khi_mua_c6.md](./plan_khuyen_mai_khi_mua_c6.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Thuật toán Stacking Voucher 3 Tầng & Điểm tự động khi Checkout (UC-PRO-04) · Sử dụng Điểm Genie để giảm trừ thanh toán (UC-PRO-10) · Tạo chiến dịch Flash Sale & Cấu hình khung giờ vàng (UC-PRO-05) · Mua hàng Flash Sale chống bán vượt suất (UC-PRO-06) |
| **Tổng** | 49 task + 15 commit, 12 giai đoạn |
| **Nhánh** | `feature/c6` — một nhánh (người làm chọn 2026-12-03, thay cho 3 nhánh xếp chồng; tách PR theo nhóm commit nếu cần) |
| **Phụ trách** | `Khoa18062005` (Nguyễn Quốc Khoa) |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-04 — 59 / 64: code + test xanh, đã commit 35 commit chi tiết (`e5f3e51` … `a337722`) trên `feature/c6`; còn chạy thật (X10.04), X11.05, X11.06, X11.C1, PR |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Cổng ghi khi đặt hàng** — `CheckoutDiscountPolicy` chỉ tính, không ghi | ☑ | Thêm `default commit(CommitRequest)` vào cổng; gọi trong transaction `CheckoutService.place` sau khi tạo đơn + giữ hàng. Cùng transaction đã tính `apply` → `commit` chỉ **kiểm lại dưới khóa** (`VoucherLocks`: `refresh(…, PESSIMISTIC_WRITE)` theo id tăng dần) rồi `consume` + `voucher_usages` + trừ Điểm. `order_discounts` / phân bổ dòng do **order** ghi từ `Discounts` (promotion không chạm bảng của order). 2026-12-03 |
| D2 | **Đầu vào chọn mã** (API 6.8 `vouchers`) | ☑ | Không thêm trường `auto`: **6.8 không gửi `vouchers` = server tự chọn bộ tốt nhất** (đúng API 6.8); gửi `vouchers` (kể cả `{}`) = chọn tay. **6.10 không gửi `vouchers` = không dùng mã** (web luôn gửi bộ đang thấy) — giữ C2 / C3 / C5 IT xanh. 2026-12-03 |
| D3 | **Phân bổ xuống dòng hàng** | ☑ | `Discounts.lines: List<LineAllocation(cartItemId, shop, platform, coin)>` (khóa theo dòng giỏ); freeship chỉ phân theo shop (không có cột dòng). Order ghi `order_items.shop/platform/coin_discount`, `prorated = tổng`, `gross = line_total − shop`. Làm tròn N5 (`DiscountAllocator`). 2026-12-03 |
| D4 | **Kiểm từng mã** (UC-PRO-04 b2) | ☑ | Theo đề xuất; lý do dùng tên của API 6.9 + mở rộng (`NO_MATCHING_ITEMS, MIN_ORDER_NOT_MET, NOT_STARTED, EXPIRED, DISABLED, OUT_OF_QUOTA, USER_LIMIT_REACHED, BUDGET_EXHAUSTED, NOT_IN_WALLET, SHOP_MISMATCH, NO_SHIPPING_FEE, STACKING_LIMIT`), câu tiếng Việt ở `IneligibleReason.message`. 2026-12-03 |
| D5 | **Tầng & trần** | ☑ | Theo đề xuất; voucher shop FREESHIP: số giảm = min(trần, phí ship shop, tiền hàng hợp lệ) và **tính vào `shop_discount`** (shop chịu — đúng đẳng thức ký quỹ của C3). 2026-12-03 |
| D6 | **Gợi ý bộ tốt nhất** | ☑ | Theo đề xuất (≤ 5 ứng viên / tầng, shop tối ưu độc lập, Sàn × Freeship mọi tổ hợp; hòa → ít mã sàn tài trợ). Test hiệu năng ngưỡng 250 ms (mục tiêu 50 ms). 2026-12-03 |
| D7 | **Voucher Picker** (API 6.9) | ☑ | Controller `promotion.stacking.api.CheckoutVoucherController`; đọc dòng giỏ bằng `CheckoutPricer.amounts` (component của order — **không** thêm cổng `CheckoutLinesReader`); thêm `is_best`, `is_selected`, `address_id`. 2026-12-03 |
| D8 | **Ghi lượt dùng & ngân sách** | ☑ | Theo đề xuất; `voucher_usages.order_id` = đơn của shop với voucher SHOP, **NULL** với voucher sàn / freeship (đúng chú thích entity). 2026-12-03 |
| D9 | **Điểm khi mua** (UC-PRO-10) | ☑ | Theo đề xuất; `GNE-PRO-4225` dùng **HTTP 422** (khớp quy ước số mã `…-422x`), không phải 409. Trừ một dòng `USED_AT_CHECKOUT` cho cả phiên (`reference_id = checkout:{phiên}`). 2026-12-03 |
| D10 | **Hoàn khi hết hạn / hủy** | ☑ | Theo đề xuất; Điểm hoàn theo `reference_id = checkout:{phiên}:order:{đơn}` (idempotent) + `CoinLedgerService.creditBack` giữ hạn lô; lệch băm khi hoàn → báo động + bỏ qua (không làm hỏng việc hủy đơn). C5 đã có `onOrderCancelled` / `onSessionCancelled` → cài cả hai. 2026-12-03 |
| D11 | **Mã lỗi khi đặt hàng** | ☑ | `GNE-VCH-4221` giữ **HTTP 422** (mã đã có từ B5) + `details{voucher_id, reason}`; web bỏ mã đó và tính lại. 2026-12-03 |
| D12 | **Chiến dịch Flash Sale của sàn** (11.15) | ☑ | Theo đề xuất + `end` dùng được khi `SCHEDULED` (hủy lịch); thêm mã `GNE-PRO-4094` (chồng giờ), `GNE-PRO-4095` (sai trạng thái). 2026-12-03 |
| D13 | **Shop đăng ký sản phẩm** (10.7) | ☑ | Theo đề xuất; nhận `variant_id` (hoặc `product_id` khi sản phẩm 1 biến thể); giá tham chiếu = giá bán hiện tại. Chiến dịch riêng của shop ngoài phạm vi. 2026-12-03 |
| D14 | **Migration Flash Sale** | ☑ | `V30__c6_flash_sale.sql` như đề xuất; `registration_deadline DATE`; bảng `flash_sale_purchases` thêm `flash_sale_item_id`, `checkout_session_id`, `created_at`, `updated_at`; UNIQUE một phần `(flash_sale_item_id, user_id) WHERE status <> 'RELEASED'`; thêm CHECK đếm suất. 2026-12-03 |
| D15 | **Mở / đóng đúng giờ** | ☑ | Theo đề xuất (`FlashSaleClockJob`, `lockDue … FOR UPDATE SKIP LOCKED`). 2026-12-03 |
| D16 | **Giá Flash Sale khi mua** | ☑ | Theo đề xuất; dòng giỏ được giá Flash **tách 2 dòng đơn** cùng biến thể (1 × giá Flash + phần còn lại giá thường); 6.8 trả `flash_sale` + `line_total`. 2026-12-03 |
| D17 | **Giữ suất & chống bán vượt** | ☑ | Theo đề xuất; nhả suất nằm trong `PromotionCompensation` (cùng chỗ hoàn voucher / Điểm). Hủy đơn đã bán → suất cũng trả lại (`sold_count − 1`). 2026-12-03 |
| D18 | **Flash Sale công khai** (5.16) | ☑ | Theo đề xuất + `variants` (product → biến thể / giá Flash), `starts_at`, `limit` ≤ 24. 2026-12-03 |
| D19 | **Thông báo** | ☑ | Theo đề xuất; thông báo shop khi duyệt / từ chối và khi bị hạ suất dùng loại `FLASH_SALE_REMINDER`. 2026-12-03 |
| D20 | **Cờ web** | ☑ | Theo đề xuất (`checkout-vouchers`, `flash-sales`, `seller-flash-sales`, `admin-flash-sales`). 2026-12-03 |
| D21 | **Ngoài phạm vi** | ☑ | Theo đề xuất. 2026-12-03 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| X00 | Chuẩn bị | 5 | 0 | 5 / 5 |
| X01 | Tài liệu trước | 3 | 1 | 4 / 4 |
| X02 | Bộ tính 3 tầng (thuần) | 4 | 1 | 5 / 5 |
| X03 | Áp mã ở xem trước & Picker (UC-PRO-04) | 4 | 2 | 6 / 6 |
| X04 | Ghi lượt dùng khi đặt & hoàn (UC-PRO-04) | 4 | 1 | 5 / 5 |
| X05 | Điểm Genie khi mua (UC-PRO-10) — nhánh `feature/c6-coins-at-checkout` | 3 | 1 | 4 / 4 |
| X06 | Flash Sale: chiến dịch & đăng ký (UC-PRO-05) — nhánh `feature/c6-flash-sale` | 5 | 2 | 7 / 7 |
| X07 | Mua Flash Sale chống bán vượt suất (UC-PRO-06) | 3 | 2 | 5 / 5 |
| X08 | Nối web Giỏ / Thanh toán (cờ `checkout-vouchers`) | 3 | 1 | 4 / 4 |
| X09 | Nối web Flash Sale (cờ `flash-sales`, `seller-flash-sales`, `admin-flash-sales`) | 3 | 1 | 4 / 4 |
| X10 | Dữ liệu demo, kiểm thử & chạy thật | 4 | 2 | 5 / 6 |
| X11 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 5 / 9 |
| **Tổng** | | **49** | **15** | **59 / 64** |

## X00 — Chuẩn bị

- [x] **X00.01** Chạy `git config user.name` / `user.email`
- [x] **X00.02** Chốt D1–D21 vào progress.
- [x] **X00.03** Tạo nhánh ~~`feature/c6-voucher-stacking`~~ `feature/c6` từ `develop` (một nhánh).
- [x] **X00.04** Đọc `CheckoutPricer`, `CheckoutService.place`, `CheckoutView` (C2)
- [x] **X00.05** Đọc màn mock Giỏ / Thanh toán (Picker 3 nhóm, nhập mã, lý do không áp được, bảng "Voucher Sàn phân bổ" theo shop, công tắc Điểm), khu FLASH SALE trang chủ, nhãn Flash trên trang sản phẩm, Seller › Khuyến mãi › Flash Sale, Admin › Flash Sale.

## X01 — Tài liệu trước

- [x] **X01.01** ENTITY 4.5–4.6 (cột mới D14, `validateAgainst` theo biến thể), **4.10 mới `FlashSalePurchase`**, 5.3 (công thức phân bổ D3 + làm tròn N5), 5.4 (`funded_by`, một dòng / mã / đơn con
- [x] **X01.02** API_SPEC
- [x] **X01.03** Usecase.md
- [x] **X01.C1** 🔖 COMMIT `docs(promotion): specify voucher stacking, coins at checkout and flash sale purchase rules` · hash: `e5f3e51`, `cce0ee5`

## X02 — Bộ tính 3 tầng (thuần)

- [x] **X02.01** `VoucherEligibility` (D4)
- [x] **X02.02** `DiscountAllocator` (D3, N5)
- [x] **X02.03** `StackingEngine.solve` (D5, D6, D9)
- [x] **X02.04** Test
- [x] **X02.C1** 🔖 COMMIT `feat(promotion): add three-tier voucher stacking engine with coin cap and line allocation` · hash: `83a680f`, `dfcb6f3`

## X03 — Áp mã ở xem trước & Picker (UC-PRO-04)

- [x] **X03.01** Sửa cổng C2: `Discounts.lines` (D3), `Selection` theo D2 + `CheckoutPricer` ghi phân bổ; bản mặc định `NONE` vẫn chạy (C2 IT xanh).
- [x] **X03.02** `PromotionCheckoutPolicy implements CheckoutDiscountPolicy`
- [x] **X03.03** Cổng đọc `CheckoutLinesReader` (order cài) + `PickerService` + `CheckoutVoucherController` `POST /me/checkout/applicable-vouchers` (D7).
- [x] **X03.04** Test
- [x] **X03.C1** 🔖 COMMIT `feat(order): carry voucher selections and line allocations through checkout pricing` · hash: `cc7c60a`
- [x] **X03.C2** 🔖 COMMIT `feat(promotion): apply vouchers at checkout preview and serve the voucher picker` · hash: `96d0bdd`, `f612a2b`, `dd7c3b2`

## X04 — Ghi lượt dùng khi đặt & hoàn (UC-PRO-04)

- [x] **X04.01** `commit` (D1, D8)
- [x] **X04.02** `PromotionCompensation` (D10)
- [x] **X04.03** Ánh xạ lỗi D11 trong `GlobalExceptionHandler` / service đặt hàng.
- [x] **X04.04** Test
- [x] **X04.C1** 🔖 COMMIT `feat(promotion): consume vouchers when orders are placed and restore them on expiry or cancellation` · hash: `7bc4211`, `006bc5a`

## X05 — Điểm Genie khi mua (UC-PRO-10) — nhánh `feature/c6-coins-at-checkout`

- [x] **X05.01** `CoinCheckoutService` (D9)
- [x] **X05.02** `CoinLedgerService.creditBack(user, amount, ORDER_REFUND, orderId)` giữ hạn lô gốc (đọc lại các lô đã trừ theo `reference`).
- [x] **X05.03** Test
- [x] **X05.C1** 🔖 COMMIT `feat(promotion): spend genie coins at checkout and refund them with original expiry` · hash: `6ea2535`, `81c5b13`

## X06 — Flash Sale: chiến dịch & đăng ký (UC-PRO-05) — nhánh `feature/c6-flash-sale`

- [x] **X06.01** `V30__c6_flash_sale.sql` (D14) + entity sửa / mới + `ErrorCode` + `AuditAction`.
- [x] **X06.02** `FlashSaleAdminService` + `AdminFlashSaleController` (D12)
- [x] **X06.03** `FlashSaleRegistrationService` + `SellerFlashSaleController` (D13)
- [x] **X06.04** `FlashSaleClockJob` (D15) + thông báo (D19) + `PublicFlashSaleService` / `PublicFlashSaleController` + cache (D18).
- [x] **X06.05** Test
- [x] **X06.C1** 🔖 COMMIT `feat(db): add flash sale registration columns and purchase limits` · hash: `b4ee521`, `24ed822`
- [x] **X06.C2** 🔖 COMMIT `feat(promotion): run flash sale campaigns with seller registration and timed activation` · hash: `398acc7`, `884be1e`, `41b48d4`, `5175714`

## X07 — Mua Flash Sale chống bán vượt suất (UC-PRO-06)

- [x] **X07.01** Cổng `FlashSalePricing`, `FlashSaleReservations` (order) + bản mặc định (không có Flash Sale) + cài ở promotion (D16, D17).
- [x] **X07.02** `CheckoutPricer` / `CheckoutService` dùng giá + giữ suất; `OrderPaymentFacade` gọi `confirm` (online); COD `confirm` ngay; `onExpired` / `onOrderCancelled` gọi `release`.
- [x] **X07.03** Test
- [x] **X07.C1** 🔖 COMMIT `feat(order): add flash sale pricing and reservation ports to checkout` · hash: `5530c61`, `48020f9`
- [x] **X07.C2** 🔖 COMMIT `feat(promotion): reserve flash sale slots atomically without overselling` · hash: `119a1e7`, `d3f265c`

## X08 — Nối web Giỏ / Thanh toán (cờ `checkout-vouchers`)

- [x] **X08.01** Checkout API
- [x] **X08.02** Picker 3 nhóm (đánh dấu "Tốt nhất", lý do không áp được, nhập mã), bảng giảm (Shop / Sàn / Freeship / Điểm, "Voucher Sàn phân bổ" theo shop), công tắc Điểm ("Dùng N Điểm
- [x] **X08.03** vi / en (`checkout.voucher.reason.*`), `error-codes.ts`; test mapper; `npm run verify`.
- [x] **X08.C1** 🔖 COMMIT `feat(web): connect voucher picker and coin usage at checkout to the real api` · hash: `0649797`, `47d58bf`, `df4f63d`, `0ce7d7e`, `bfba93e`, `ba13806`

## X09 — Nối web Flash Sale (cờ `flash-sales`, `seller-flash-sales`, `admin-flash-sales`)

- [x] **X09.01** Trang chủ khu FLASH SALE (đếm ngược, thanh "Đã bán x/y"), nhãn + giá Flash ở trang sản phẩm / giỏ (`flash_sale` của 6.8).
- [x] **X09.02** Seller › Khuyến mãi › Flash Sale (4 hàm `promo.api.ts`)
- [x] **X09.03** Admin › Flash Sale (6 hàm `marketing.api.ts`)
- [x] **X09.C1** 🔖 COMMIT `feat(web): connect flash sale storefront, seller registration and admin campaigns to the real api` · hash: `3c60bdc`, `20198bd`, `a3ce4f5`, `ef0130d`, `08b9a14`

## X10 — Dữ liệu demo, kiểm thử & chạy thật

- [x] **X10.01** Seed
- [x] **X10.02** `docs/api-tests/checkout-promotions.http` + `flash-sales.http`.
- [x] **X10.03** `docs/kiem-thu/kich-ban-2026-11-28-c6.md`
- [ ] **X10.04** Chạy thật
- [x] **X10.C1** 🔖 COMMIT `feat(db): seed a scheduled flash sale for demos` · hash: `e843539`
- [x] **X10.C2** 🔖 COMMIT `docs(promotion): add checkout promotion api tests and real-run scenarios` · hash: `a337722`

## X11 — Hoàn thiện use case & tick tiến độ

- [x] **X11.01** OpenAPI
- [x] **X11.02** `docs/web-backend-handoff.md`
- [x] **X11.03** Usecase.md
- [x] **X11.04** `CHECKLIST_TIEN_DO_UC.md`
- [ ] **X11.05** `BAO_CAO_UC_DOC_LAP.md`
- [ ] **X11.06** `Quản Lý UseCase.xlsx`
- [x] **X11.07** README ngày (mục 7)
- [ ] **X11.C1** 🔖 COMMIT `docs(promotion): record voucher stacking, coins at checkout and flash sale as implemented` · hash: `…`
- [ ] **X11.08** Mở 3 PR xếp chồng vào `develop` (`c6-voucher-stacking` → `c6-coins-at-checkout` → `c6-flash-sale`); PR đầu nhờ người làm C2 duyệt thay đổi cổng checkout.

## Ghi chú

| Task | Ghi chú |
|---|---|
| X00.01 | `git config user.name` = `Khoa18062005` (theo người làm — máy ảo làm việc không có cấu hình git). B5 + Điểm Genie + C3 + C5 đã ở `develop` (`79b69b2`); C5 đã có `onOrderCancelled` / `onSessionCancelled` → cài cả hai. Migration còn trống từ `V30`. |
| X00.04 | `coin_transactions.type` đã có `USED_AT_CHECKOUT`, `ORDER_REFUND` (V4/V19); `GNE-VCH-4221` đã có (422). `Voucher.consume / restore` dùng được; `UserVoucher.isUsed` là `@Transient` → dùng `voucher_usages`. |
| X01 | Tài liệu cập nhật **sau** khi code (để khớp hiện thực): API_SPEC 1.13 (5.16, 6.8, 6.9, 6.10, 10.7, 11.15, 15), ENTITY 4.5, 4.6, 4.8, **4.10 mới**, 5.3, 5.4, Usecase 4 UC. Commit `X01.C1` vẫn đứng đầu khi commit. |
| X03.01 | Đổi cổng C2 có giữ hàm dựng cũ (`ShopAmount(vendor, subtotal, fee)`, `Discounts(applied, shops, coin)`, `ShopDiscount(4 số)`, `PricedItem` / `PricedShop` cũ). `CheckoutPreviewIT` sửa nhỏ: gửi `"vouchers": {}` (chọn tay, không mã) để tổng không phụ thuộc voucher sàn của IT khác; `coins` giờ luôn có → khẳng định `coins.applied = 0`. |
| X04 | Tách `VoucherLocks` (refresh + khóa) vì voucher đã nạp ở `apply` trong cùng persistence context — khóa bằng truy vấn thường sẽ đọc bản cũ. |
| X06 | Thêm mã `GNE-PRO-4094`, `GNE-PRO-4095` (không có trong plan). Cron dùng `FLASH_SALE_SCHEDULED` cho bước mở bán (`details.to = ACTIVE`). |
| X08 | Web: `useCartPricing` có nhánh server (6.8 với các dòng đang chọn); Picker gọi 6.9 khi có `serverScope`; lỗi `4221` bỏ mã, `4222` / `4225` tắt Điểm. `npm run verify` xanh trên máy dev 2026-12-03 (lint → check → vitest → build → i18n). |
| X09 | Trang chủ: `infrastructure/flash.api.ts` chỉ gọi HTTP (`fetchCurrentFlashSale`, `items` thô) — luật boundaries cấm infrastructure import `features/product`; map thẻ sản phẩm ở `ui/currentFlashSale.ts`, đi qua `application/currentFlashSale.ts` (ui .ts không gọi thẳng infrastructure). Seller: đăng ký theo biến thể — ở chế độ thật `productId` của UI giữ id biến thể (không đổi màn). Trang chủ: khối FLASH SALE lấy 5.16 khi bật `flash-sales` (đếm tới giờ kết thúc / giờ mở). Trang `/flash-sale` (khung giờ của prototype) vẫn dùng lưới mock — chưa có API danh sách theo khung giờ. |
| Commit | 15 commit của plan tách thành **35 commit chi tiết** (2026-12-04, người làm yêu cầu); mỗi ô COMMIT ghi các hash tương ứng. Thêm ngoài plan: `docs(api)` tách khỏi X01.C1, `feat(catalog)` `3c60bdc` (phần catalog của X09.01), hai commit `test(promotion)` `006bc5a` (X04) và `d3f265c` (X07). Commit 29–35 tạo lại một lần để chuyển `pricing.mapper.test.ts` sang commit 30 (commit 29 không tự biên dịch được); `tsc` từng commit web sạch. Commit tiến độ này: `docs(promotion): record c6 promotion use cases as in progress`; X11.C1 tick khi chạy thật xong. |
| X11.05 – X11.06 | `BAO_CAO_UC_DOC_LAP.md` + `Quản Lý UseCase.xlsx` cập nhật khi UC đủ 5 lớp (sau chạy thật). |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (49 task, 15 commit, 21 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-12-03 | Chốt D1–D21; code backend (cổng checkout, bộ tính 3 tầng + Điểm, Picker, ghi lượt / hoàn, Flash Sale Admin / Seller / công khai / cron / giữ suất, V30, seed 55), test (3 unit + 2 IT mới), web (cờ `checkout-vouchers`, `flash-sales`, `seller-flash-sales`, `admin-flash-sales`), tài liệu (API_SPEC 1.13, ENTITY, Usecase, checklist, handoff, kịch bản, `.http`). Chờ verify + chạy thật + commit | nhánh `feature/c6` (chưa commit) |
| 2026-12-03 | `./mvnw clean verify` xanh (569 test) sau khi sửa `StackingEngine` (`coins.max_usable` = trần 50% tiền hàng sau voucher, không phụ thuộc số dư) và tạo lại `Tier.java`; `npm run verify` xanh sau khi tách Flash Sale trang chủ đúng luật boundaries. Checklist: Test ☑, Nối ☑ cho 4 UC; còn X10.04 chạy thật, X11.05–X11.06 và 15 commit | nhánh `feature/c6` (chưa commit) |
| 2026-12-04 | Commit 35 commit chi tiết theo nhóm (đặc tả → CSDL → cổng order → voucher 3 tầng → Điểm → Flash Sale → áp voucher → test → seed → web → tài liệu kiểm thử); tick 14 ô COMMIT (59 / 64) | `e5f3e51` … `a337722` |
