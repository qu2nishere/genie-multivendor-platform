# PROGRESS — Chuỗi C3 Thanh toán & ký quỹ (UC-PAY-01 · UC-PAY-03 · UC-PAY-05 · UC-PAY-06 · UC-PAY-07)

| | |
|---|---|
| **Plan** | [plan_thanh_toan_ky_quy_c3.md](./plan_thanh_toan_ky_quy_c3.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Khởi tạo thanh toán trực tuyến — VNPay / chuyển khoản VietQR qua SePay (UC-PAY-01) · Xử lý IPN VNPay & webhook SePay idempotent (UC-PAY-03) · Ghi nhận ký quỹ (Escrow) & Khấu trừ hoa hồng (UC-PAY-05) · Ghi sổ cái tài chính kép bất biến (UC-PAY-06) · Tự động giải phóng tiền ký quỹ về ví người bán (UC-PAY-07) |
| **Tổng** | 57 task + 11 commit, 11 giai đoạn |
| **Nhánh** | `feature/c3-ledger-escrow` (E00–E04) → `feature/c3-vnpay` (E05) → `feature/c3-sepay-vietqr` (E06) → `feature/c3-escrow-release` (E07–E10) |
| **Phụ trách** | **Thien211105** (`git config user.name`) |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-11-30 — xong 66 / 68 (2 task bỏ qua có lý do); chờ duyệt 4 PR |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Giao dịch gắn phiên hay đơn** — bảng có `order_id`, nhưng phiên nhiều shop thanh toán một lần | ☑ | Giao dịch gắn **phiên** — `payment_transactions.checkout_session_id` đã có từ V6 (không thêm cột); V28 chỉ thêm `return_url` + index phiên · 2026-11-29 |
| D2 | **Mã tham chiếu** `vnp_TxnRef` / nội dung chuyển khoản | ☑ | `TR{id}` suy từ `payment_transactions.id` (không thêm cột `payment_code`) — dùng cho `vnp_TxnRef` và nội dung chuyển khoản · 2026-11-29 |
| D3 | **Chế độ cổng** | ☑ | `PAYMENT_MODE=stub|http` (`genie.payment.mode`); trang giả lập cổng VNPay + giả lập SePay đặt ở **backend** (`/api/v1/dev/payments/**`, chỉ có khi stub) thay vì route web — đi qua đúng IPN / webhook thật · 2026-11-29 |
| D4 | **Cổng order nhận kết quả thanh toán** | ☑ | `OrderPaymentFacade` (order) — `markSessionPaid` / `markSessionPaymentFailed` / `moneyOf`; payment → order một chiều (ArchUnit) · 2026-11-29 |
| D5 | **Xử lý IPN** (thứ tự kiểm) | ☑ | Thứ tự 97 chữ ký → 01 mã → 04 số tiền → 02 đã xử lý → thành công khi `ResponseCode` = `TransactionStatus` = `00`; lỗi lạ → 99; khóa giao dịch `PESSIMISTIC_WRITE` · 2026-11-29 |
| D6 | **Thanh toán lại / đổi phương thức** (API 6.12) | ☑ | 6.12 trả lại cả phiên; giao dịch chờ cũ → `CANCELLED`, tạo giao dịch mới; COD → chốt tồn, phiên `COMPLETED`, phát lại `CheckoutCreatedEvent`; return URL khác origin → trang mặc định · 2026-11-29 |
| D7 | **Thanh toán thất bại có hoàn kho ngay?** | ☑ | Không — thất bại giữ chỗ tới hết 15 phút để thanh toán lại · 2026-11-29 |
| D8 | **Sổ giao dịch ngân hàng SePay** — tiền thiếu / thừa / không mã "ghi chờ Staff" nhưng không có bảng | ☑ | Bảng `bank_transactions` (V28) — ghi trước khi khớp, `sepay_id` UNIQUE, `MATCHED / UNMATCHED / IGNORED` · 2026-11-29 |
| D9 | **Khớp nội dung chuyển khoản** | ☑ | Chữ hoa, bỏ ký tự không phải chữ / số, thử `TRRF` → `TRWD` → `TR`; rồi trường `code` của SePay · 2026-11-29 |
| D10 | **Tiền về sau khi phiên đã hết hạn** | ☑ | Vẫn ghi `SUCCESS`; đơn đã tự hủy → Nợ kênh tiền / Có `CUSTOMER_REFUND_PAYABLE` + cảnh báo Staff (C8 hoàn) · 2026-11-29 |
| D11 | **Ký quỹ đơn COD** | ☑ | `EscrowOpenListener` mở ký quỹ `PENDING_FUNDING` `COD_CASH` trong transaction đặt hàng; nạp tiền COD để C4 · 2026-11-29 |
| D12 | **Công thức ký quỹ** | ☑ | Đổi so với plan: chi phí sàn (voucher sàn / freeship / Điểm) ghi Nợ `MARKETING_EXPENSE` **ngay lúc tiền vào** (`ESCROW_IN`); `gateway_funded_amount` = khách trả + sàn bù − phí ship = tiền hàng; giải ngân chỉ còn hoa hồng / ship shop hỗ trợ / thực nhận · 2026-11-29 |
| D13 | **Danh mục tài khoản kế toán** (`financial_ledger.account` là chuỗi) | ☑ | `LedgerAccount` 10 tài khoản như plan · 2026-11-29 |
| D14 | **Bất biến sổ cái** | ☑ | Trigger `trg_financial_ledger_append_only` + `LedgerPoster` kiểm cân + khóa tư vấn theo tài khoản · 2026-11-29 |
| D15 | **Giải ngân** (UC-PAY-07) | ☑ | `EscrowReleaseJob` 15 phút (`genie.payment.escrow-release-interval`), `SKIP LOCKED`, mỗi ký quỹ một transaction; `EscrowFacade.releaseNow` (khách xác nhận) bỏ chờ 7 ngày, khóa chờ · 2026-11-29 |
| D16 | **Ví chưa tồn tại** | ☑ | `WalletBootstrap` (cổng `ShopBootstrapContributor`) + `WalletPoster.ensureWallet`; seed 30 shop đã có ví (hash khóa máy dev) · 2026-11-29 |
| D17 | **Thông báo** | ☑ | `PAYMENT_SUCCESS` / `PAYMENT_FAILED` / `NEW_ORDER_FOR_VENDOR` / `WALLET_CREDITED` sau commit + `/user/queue/payments` · 2026-11-29 |
| D18 | **Đối soát hằng đêm** | ☑ | `LedgerReconciliationJob` 02:00 giờ VN — hash ví, cân sổ, ví = Σ sổ ví; lệch → `ESCROW_DISCREPANCY` · 2026-11-29 |
| D19 | **Phí cổng** | ☑ | `genie.payment.vnpay.fee-percent` (mặc định 0) · 2026-11-29 |
| D20 | **Cờ web** | ☑ | Cờ `payment` (cần `checkout` thật); thiếu cờ → bỏ khối payment như trước C3 · 2026-11-29 |
| D21 | **Ngoài phạm vi** | ☑ | Như plan · 2026-11-29 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| E00 | Chuẩn bị | 7 | 0 | 6 / 7 (1 bỏ qua) |
| E01 | Tài liệu trước | 4 | 1 | 5 / 5 |
| E02 | Migration & miền | 4 | 1 | 5 / 5 |
| E03 | Sổ cái kép (UC-PAY-06) | 4 | 1 | 5 / 5 |
| E04 | Ký quỹ & ví (UC-PAY-05, nền UC-PAY-07) | 5 | 1 | 6 / 6 |
| E05 | VNPay (UC-PAY-01 nhánh VNPay, UC-PAY-03) — nhánh `feature/c3-vnpay` | 8 | 2 | 10 / 10 |
| E06 | VietQR qua SePay (UC-PAY-01 nhánh VietQR, UC-PAY-03 nhánh SePay) — nhánh `feature/c3-sepay-vietqr` | 5 | 1 | 6 / 6 |
| E07 | Giải ngân ký quỹ (UC-PAY-07) — nhánh `feature/c3-escrow-release` | 3 | 1 | 4 / 4 |
| E08 | Nối web (cờ `payment`) | 5 | 1 | 5 / 6 (1 bỏ qua) |
| E09 | Dữ liệu demo, kiểm thử & chạy thật | 4 | 1 | 5 / 5 |
| E10 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 9 / 9 |
| **Tổng** | | **57** | **11** | **66 / 68** (2 bỏ qua) |

## E00 — Chuẩn bị

- [x] **E00.01** Chạy `git config user.name` / `user.email`
- [x] **E00.02** Chốt D1–D21 vào progress (cột *Chốt* + ngày).
- [x] **E00.03** Tạo nhánh `feature/c3-ledger-escrow` từ `develop`.
- [x] **E00.04** Đọc CHECK constraint thật của `payment_transactions.status`, `escrow_ledgers.status`, `wallet_transactions.type`, `admin_notifications.type` (có `ESCROW_DISCREPANCY`, chuyển khoản lệch chưa?) trong `V6`, `V10`; đọc `CheckoutPricer` để biết `shop_shipping_subsidy` / freeship shop được lưu ở cột nào (D12); đọc `R__seed_demo_30_shops.sql` (ví đã có?
- [x] **E00.05** Kiểm `CheckoutCreatedEvent` được publish **trong** transaction của `CheckoutService.place` (D11); kiểm `SecurityConfig` đường dẫn công khai hiện có cho `/payments/**`.
- [-] **E00.06** Đăng ký tài khoản sandbox VNPay (`sandbox.vnpayment.vn`) + tài khoản SePay thử (nếu có)
- [x] **E00.07** Đọc màn mock: trang Thanh toán (chọn phương thức), trang kết quả, màn VietQR (đếm ngược, QR, nội dung `TR…`), "Thanh toán lại" ở Đơn mua; `grep` mọi chỗ gọi `settleMockPayment`, `retryPayment`, `getCheckoutSession`.

## E01 — Tài liệu trước

- [x] **E01.01** ENTITY 6.1 (`checkout_session_id`, `payment_code`, `expires_at`, D1–D2), 6.7 (`LedgerAccount`, bảng bút toán mẫu mục 3.3, trigger chỉ ghi thêm D14), **6.9 mới `BankTransaction`** (D8), Phụ lục E; `GIAI_NGHIA_ENTITY.md`; `java-code/Diagram06_*.java`.
- [x] **E01.02** API_SPEC
- [x] **E01.03** Usecase.md
- [x] **E01.04** `docs/cau-hinh-moi-truong.md` + `.env.example` + `deploy/.env.example`
- [x] **E01.C1** 🔖 COMMIT `docs(payment): specify payment sessions, sepay bank log and ledger accounts` · hash: `a80309d`

## E02 — Migration & miền

- [x] **E02.01** `V28__c3_payment_escrow.sql`
- [x] **E02.02** Entity
- [x] **E02.03** `ErrorCode`
- [x] **E02.04** Test
- [x] **E02.C1** 🔖 COMMIT `feat(db): add payment session link, sepay bank log and append-only ledger` · hash: `5ea2b91`

## E03 — Sổ cái kép (UC-PAY-06)

- [x] **E03.01** `LedgerGroup` (builder: `debit(account, amount)`, `credit(...)`, `reference`, `orderId`, `vendorId`, `event`)
- [x] **E03.02** `LedgerPoster.post(group)`
- [x] **E03.03** `LedgerReconciliationJob` (D18)
- [x] **E03.04** Test
- [x] **E03.C1** 🔖 COMMIT `feat(payment): add append-only double-entry ledger poster and nightly reconciliation` · hash: `04c639b`

## E04 — Ký quỹ & ví (UC-PAY-05, nền UC-PAY-07)

- [x] **E04.01** `EscrowAmounts.of(order, items)` (D12)
- [x] **E04.02** `EscrowFacade`
- [x] **E04.03** `EscrowOpenListener` (D11)
- [x] **E04.04** `WalletHasher` (HMAC khóa `genie.wallet.hash-secret`
- [x] **E04.05** Test
- [x] **E04.C1** 🔖 COMMIT `feat(payment): open escrow for cod orders and add wallet poster` · hash: `13a2973` (+ `e04ca2b` `feat(order): expose order money to the payment module`)

## E05 — VNPay (UC-PAY-01 nhánh VNPay, UC-PAY-03) — nhánh `feature/c3-vnpay`

- [x] **E05.01** `VnpaySignature` (sắp tham số ASCII, URL-encode kiểu VNPay `+` cho khoảng trắng, HMAC-SHA512) + `VnpayUrlBuilder` (tham số API 2.1.0: `vnp_Version=2.1.0`, `vnp_Command=pay`, `vnp_Locale=vn`, `vnp_OrderType=other`, `vnp_IpAddr`, `vnp_CreateDate` / `vnp_ExpireDate` giờ VN `yyyyMMddHHmmss`).
- [x] **E05.02** `OrderPaymentFacade` trong order (D4) + `OrderPaidEvent` phát sau khi đổi; test đơn vị cho máy trạng thái (`markPaid` chỉ từ `PENDING_PAYMENT`).
- [x] **E05.03** `VnpayPaymentInitiator implements PaymentInitiator` (`@ConditionalOnProperty` theo D3
- [x] **E05.04** `VnpayIpnService` (D5) + `VnpayController` (`/payments/vnpay/ipn`, `/payments/vnpay/return`
- [x] **E05.05** `CheckoutPaymentService` (order)
- [x] **E05.06** Thông báo `AFTER_COMMIT` (D17)
- [x] **E05.07** `DevPaymentSimulatorController` `@Profile("local")` (D3)
- [x] **E05.08** Test
- [x] **E05.C1** 🔖 COMMIT `feat(order): add order payment facade and retry payment endpoint` · hash: `f387e9d`
- [x] **E05.C2** 🔖 COMMIT `feat(payment): initiate vnpay payments and confirm them through signed ipn` · hash: `d1fc18e`

## E06 — VietQR qua SePay (UC-PAY-01 nhánh VietQR, UC-PAY-03 nhánh SePay) — nhánh `feature/c3-sepay-vietqr`

- [x] **E06.01** `VietQrBuilder`
- [x] **E06.02** `SepayWebhookController` + `SepayWebhookService`
- [x] **E06.03** `BankTransferRouter` + `ContentCodeParser` (D9) + interface `BankTransferMatcher { boolean supports(code); void match(bankTx) }`.
- [x] **E06.04** `PaymentTransferMatcher`
- [x] **E06.05** Test
- [x] **E06.C1** 🔖 COMMIT `feat(payment): accept vietqr transfers through the sepay webhook with a bank transaction log` · hash: `a694125`

## E07 — Giải ngân ký quỹ (UC-PAY-07) — nhánh `feature/c3-escrow-release`

- [x] **E07.01** `EscrowFacade.releaseNow` + `EscrowReleaseJob` (D15)
- [x] **E07.02** Bỏ qua ký quỹ `FROZEN` / `DISPUTED` / `PENDING_FUNDING` (ràng buộc UC-ORD-12)
- [x] **E07.03** Test
- [x] **E07.C1** 🔖 COMMIT `feat(payment): release completed escrows to seller wallets every 15 minutes` · hash: `0581972`

## E08 — Nối web (cờ `payment`)

- [x] **E08.01** `checkout.api.ts`
- [x] **E08.02** Màn VietQR
- [x] **E08.03** VNPay
- [-] **E08.04** Trang giả lập cổng dev `/checkout/mock-gateway` (chỉ build có `payment` + biến `PUBLIC_DEV_TOOLS=true`)
- [x] **E08.05** `error-codes.ts` + vi / en (5 mã PAY + khóa mới); test mapper; `npm run verify`.
- [x] **E08.C1** 🔖 COMMIT `feat(web): connect vnpay and vietqr payment screens to the real api` · hash: `9d327f4`

## E09 — Dữ liệu demo, kiểm thử & chạy thật

- [x] **E09.01** Seed
- [x] **E09.02** `docs/api-tests/payments.http`
- [x] **E09.03** `docs/kiem-thu/kich-ban-2026-11-28-c3.md`
- [x] **E09.04** Chạy thật
- [x] **E09.C1** 🔖 COMMIT `docs(payment): add payment api tests and real-run scenarios` · hash: `c8adbe1`

## E10 — Hoàn thiện use case & tick tiến độ

- [x] **E10.01** OpenAPI
- [x] **E10.02** `docs/web-backend-handoff.md`
- [x] **E10.03** Usecase.md
- [x] **E10.04** `CHECKLIST_TIEN_DO_UC.md`
- [x] **E10.05** `BAO_CAO_UC_DOC_LAP.md`
- [x] **E10.06** `Quản Lý UseCase.xlsx`
- [x] **E10.07** README ngày (mục 7)
- [x] **E10.C1** 🔖 COMMIT `docs(payment): record payment, escrow, ledger and payout release as implemented` · hash: commit cuối của nhánh `feature/c3-escrow-release` (chính commit chứa dòng này)
- [x] **E10.08** Mở 4 PR xếp chồng vào `develop` (`c3-ledger-escrow` → `c3-vnpay` → `c3-sepay-vietqr` → `c3-escrow-release`); mỗi PR ghi nhánh nền ở dòng đầu; PR đầu nhờ người làm C2 duyệt `OrderPaymentFacade` + `CheckoutSessionController`.

## Ghi chú

| Task | Ghi chú |
|---|---|
| E00.06 | Bỏ qua — chưa có tài khoản sandbox VNPay / SePay (`.env` không có `VNPAY_*`, `SEPAY_*`). Toàn bộ chạy ở `PAYMENT_MODE=stub`; kiểm với hãng thật để lượt sau (kịch bản mục *Cấu hình* ghi cách bật `http` + cloudflared) |
| E02.01 | `payment_transactions.checkout_session_id` đã có từ V6 → V28 chỉ thêm `return_url`, index, bảng `bank_transactions`, trigger sổ cái, 2 index sổ cái (D1) |
| E04 | Thêm commit `e04ca2b` ở order (`OrderMoney`, `OrderItemRepository.sumGrossAndCommission`) để payment đọc tiền đơn qua facade |
| E05.07 | Thành `DevVnpayGatewayController` (`@ConditionalOnProperty genie.payment.mode=stub`, không theo profile) — trang HTML có nút `#pay-success` / `#pay-cancel`, POST `/complete` tự gọi IPN đã ký rồi 302 về Return URL |
| E06.05 | `LateTransferIT` gộp vào `SepayWebhookIT` (8 ca: sai Apikey; đủ tiền + gửi lại + chuyển lần 2; thiếu tiền; không mã / tiền ra / TRRF / mã lạ; mã của giao dịch VNPay; tiền trễ sau tự hủy; 6 lượt song song; giả lập dev) |
| E07 | `EscrowReleaser` dùng chung cho cron và `releaseNow`; `releaseNow` bỏ chờ 7 ngày (khách đã xác nhận); ví sai hash → không giải ngân, ký quỹ giữ `HELD` |
| E08.04 | Bỏ qua — trang giả lập cổng đặt ở backend (D3) nên web không cần route `/checkout/mock-gateway`; web chỉ thêm nút "Giả lập đã chuyển khoản" ở hộp VietQR khi `npm run dev` + cờ `payment` |
| Cổng kiểm tra | 2026-11-30 trên `feature/c3-escrow-release`: `./mvnw clean verify` **354 unit + 539 IT xanh** (1 bỏ qua có sẵn), ArchUnit `ModuleBoundaryTest` qua; web `npm run verify` qua (lint, astro check + tsc, 407 test vitest, build, i18n 3.532 khóa) |
| CI PR #125–#128 | 2026-11-30: CI `backend` đỏ ở `WalletPosterIT.twentyConcurrentCreditsAllLand` (`ObjectOptimisticLockingFailureException`; máy dev chạy qua do may thời điểm). Nguyên nhân: `ensureWallet` nạp ví bằng `findByVendorId` trước `lockByVendorId` → truy vấn khóa trả lại bản đã nạp (số dư / `version` cũ). Sửa `existsByVendorId` — commit `d05a03a` ở `feature/c3-ledger-escrow`, merge lên 3 nhánh trên |
| E09.04 | Chạy thật 2026-11-30: Chromium (Playwright) + web dev + backend local stub, CSDL riêng `genie_c3` (CSDL `genie` máy dev lệch checksum V26 cũ). 14 ca Đạt (TC-C3-01/02/03/05/07/08/10/11/12/13/16/17/18/21/22), 0 lỗi; ca còn lại phủ bằng IT. Chưa kiểm với VNPay / SePay thật. Chi tiết: `docs/kiem-thu/kich-ban-2026-11-28-c3.md` mục 6 |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (57 task, 11 commit, 21 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-11-29 | E00–E05: chốt D1–D21; tài liệu; V28; sổ cái kép + đối soát đêm; ký quỹ COD + ví; VNPay (khởi tạo, IPN, Return, thanh toán lại, giả lập cổng) | a80309d, 5ea2b91, 04c639b, e04ca2b, 13a2973, f387e9d, d1fc18e |
| 2026-11-29 | E06 webhook SePay + sổ ngân hàng; E07 giải ngân 15 phút + `releaseNow` | a694125, 0581972 |
| 2026-11-30 | E08 nối web (cờ `payment`, ảnh QR, realtime, màn thất bại); E09 `payments.http`, kịch bản, chạy thật Chromium 14 ca Đạt; E10 tick tài liệu, mở 4 PR | 9d327f4, c8adbe1, E10.C1 (commit cuối nhánh) |
| 2026-11-30 | Sửa lỗi CI: cộng ví song song lên ví mới tạo bị optimistic lock (bản ví nạp trước khi khóa) | d05a03a |
