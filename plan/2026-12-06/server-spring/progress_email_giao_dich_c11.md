# PROGRESS — Chuỗi C11 Email giao dịch (UC-NOT-03)

| | |
|---|---|
| **Plan** | [plan_email_giao_dich_c11.md](./plan_email_giao_dich_c11.md) — chi tiết từng task tra theo mã (thay bản 2026-11-28) |
| **Ngày lập** | 2026-12-06 |
| **Use case** | Gửi email giao dịch tự động (UC-NOT-03) |
| **Tổng** | 42 task + 14 commit = 56 mục, 12 giai đoạn |
| **Nhánh** | `feature/c11-email-outbox` (tạo từ `develop` @ `bb15706`; làm cả J00–J11 trên một nhánh — tách PR khi commit nếu cần) |
| **Phụ trách** | `qu2nishere` (Nghiêm Phú Đăng Quân) — `git config user.email` = email cá nhân đã cấu hình trên máy |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-06 — thực hiện + commit + mở PR; còn J08 (chờ C9) và J10.02 (chạy thật): **52 / 56** |

**Cách dùng:** xong task đổi `[ ]` → `[x]`; bỏ qua có lý do → `[-]` + ghi *Ghi chú*. Task `COMMIT` chỉ tick sau *Cổng kiểm tra* (plan mục 6), điền mã commit 7 ký tự; thông điệp tiếng Anh, chữ thường, đúng commitlint. Sau mỗi buổi: cập nhật bảng *Tổng quan*, dòng *Cập nhật gần nhất*, một dòng *Nhật ký*. Cột *Chạy* của UC chỉ tick khi đã chạy thật (Chromium + hệ thống thật) và đạt hết ca.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | Nơi lưu outbox (đề xuất: `notifications` kênh EMAIL) | ☑ | `notifications` kênh `EMAIL` (không thêm bảng) — 2026-12-06 |
| D2 | Migration (số theo `max+1`) | ☑ | `V34__c11_email_outbox.sql`: `template_key`, `recipient_email`, `locale`, `next_attempt_at`, `last_error`, `dedupe_key` + index một phần + CHECK dòng EMAIL — 2026-12-06 (A2) |
| D3 | Hộp thư không thấy dòng EMAIL (5 chỗ) | ☑ | Lọc `channel = 'IN_APP'` ở 5 câu lệnh (`InboxQueryService`, `InboxReadModel`, `InboxReadService` × 2, `NotificationFacade.markChatRead`) — 2026-12-06 |
| D4 | API outbox + tách gửi (`MailDeliverer`) | ☑ | `TransactionalMailer.queue(MailCommand)` + `EmailSender.sendOnce` (A1, A3, A4) — 2026-12-06 |
| D5 | Backoff 1/5/25 phút + claim thuê 2 phút | ☑ | Như đề xuất (`genie.mail.retry-delays` / `retry-interval` / `lease`) — 2026-12-06 |
| D6 | 7 nơi gọi cũ: gửi ngay + log / queue; OTP chưa có user | ☑ | Gửi ngay + nhật ký: OTP (khi có tài khoản), thiết bị lạ, đổi mật khẩu, **lời mời nhân viên** (link có token); outbox: KYC, duyệt SP, xóa / mở lại tài khoản, TK nhận tiền (A5) — 2026-12-06 |
| D7 | 11 mẫu mới (đối chiếu API 12.2) | ☑ | 11 mẫu — khớp bảng API 12.2 (đã đối chiếu J00.04) — 2026-12-06 |
| D8 | Listener nguồn dùng `@EventListener` đồng bộ | ☑ | `@EventListener` đồng bộ ở `order`, `payment`, `support` (A7) — 2026-12-06 |
| D9 | Người nhận & ngôn ngữ (mặc định `vi`) | ☑ | `customer_profiles.preferred_language`, mặc định `vi` (A8) — 2026-12-06 |
| D10 | Chống gửi trùng (UNIQUE một phần) | ☑ | `dedupe_key` cho mẫu `once` + chặn 10 phút cho mẫu lặp (A2) — 2026-12-06 |
| D11 | Xem trước mẫu (profile local) | ☑ | `GET /api/v1/dev/mail-preview[/{MẪU}?lang=&format=]`, profile `local`, whitelist `SecurityConfig` — 2026-12-06 |
| D12 | Theo dõi / nhật ký | ☑ | Như đề xuất (không màn Admin) — 2026-12-06 |
| D13 | Ngoài phạm vi | ☑ | Như đề xuất — 2026-12-06 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| J00 | Chuẩn bị & rà soát còn lại | 4 | 0 | 4 / 4 |
| J01 | Tài liệu trước | 1 | 1 | 2 / 2 |
| J02 | Migration & hộp thư | 3 | 2 | 5 / 5 |
| J03 | Outbox, gửi bất đồng bộ & thử lại | 4 | 1 | 5 / 5 |
| J04 | Layout & mẫu HTML | 6 | 2 | 8 / 8 |
| J05 | Đặt hàng & thanh toán (C2, C3) | 4 | 2 | 6 / 6 |
| J06 | Hủy / từ chối đơn (C2, C4, C5) | 3 | 1 | 4 / 4 |
| J07 | Trả hàng & hoàn tiền (C8) | 3 | 1 | 4 / 4 |
| J08 | Rút tiền (C9) — làm ở C9 (2026-12-06) | 2 | 1 | 2 / 3 |
| J09 | Chuyển 7 nơi gọi cũ (D6) | 3 | 1 | 4 / 4 |
| J10 | Kiểm thử & chạy thật | 2 | 1 | 2 / 3 |
| J11 | Hoàn thiện use case & tick tiến độ | 7 | 1 | 8 / 8 |
| **Tổng** | | **42** | **14** | **52 / 56** |

## J00 — Chuẩn bị & rà soát còn lại
- [x] **J00.01** `git config user.name` / `user.email` → ghi *Phụ trách*; ghi chuỗi đã merge (C9 chưa có)
- [x] **J00.02** Chốt D1–D13 (D1, D6, D9 cần người quyết)
- [x] **J00.03** Nhánh `feature/c11-email-outbox` từ `develop`; kiểm số migration kế (G9)
- [x] **J00.04** Rà: API 12.2 ↔ D7 · cột locale của `users` · `ExpiredSessionSweeper` (G10) · facade đọc dòng hàng (G6) · `StaffInvitationStore` · 5 truy vấn hộp thư (G4) · `MailBranding`

## J01 — Tài liệu trước
- [x] **J01.01** ENTITY 10.1 + Phụ lục E, API_SPEC 12.2, Usecase.md UC-NOT-03
- [x] **J01.C1** 🔖 COMMIT `docs(notification): specify the transactional email outbox and retry policy` · hash: `00b8261`

## J02 — Migration & hộp thư (trước mọi dòng EMAIL)
- [x] **J02.01** `V34__c11_email_outbox.sql` (cột, index một phần, UNIQUE D10) + `SchemaValidationIT`
- [x] **J02.02** `Notification`: cột mới, `markSent`, `markFailed` an toàn null (G3)
- [x] **J02.03** Lọc `channel='IN_APP'` ở 5 chỗ + `InboxExcludesEmailIT`
- [x] **J02.C1** 🔖 COMMIT `fix(notification): keep email rows out of the in-app inbox` · hash: `9748a26`
- [x] **J02.C2** 🔖 COMMIT `feat(db): add email outbox scheduling columns to notifications` · hash: `b47c5b1`

## J03 — Outbox, gửi bất đồng bộ & thử lại
- [x] **J03.01** `MailExecutorConfig`, `MailCommand`, `MailQueuedEvent`, `TransactionalMailer.queue/logSent/logFailed`
- [x] **J03.02** `MailOutboxRepository` (claim), `MailBackoff`, `MailDispatcher`
- [x] **J03.03** `MailDeliverer` + `SmtpEmailSender` (G5) + `EmailRetryJob`
- [x] **J03.04** Test: `MailBackoffTest`, `TransactionalMailerIT`, `MailDispatcherIT`, `EmailRetryJobIT`, `MailClaimConcurrencyIT`
- [x] **J03.C1** 🔖 COMMIT `feat(notification): queue transactional emails in an outbox and retry failures` · hash: `650bd7e`

## J04 — Layout & mẫu HTML
- [x] **J04.00** `MailFormat`, `PlainText`, gửi `multipart/alternative` kèm ảnh inline (+ test)
- [-] **J04.01** `layout/base.html` + fragments; chuyển 13 mẫu cũ (so ảnh Mailpit trước / sau)
- [x] **J04.02** Viết lại `order-confirmed`, `refund`; 9 mẫu mới + `MailTemplate`
- [x] **J04.03** 3 mẫu rút tiền (chưa nối sự kiện)
- [x] **J04.04** `MailSamples` + `DevMailPreviewController` + whitelist theo profile
- [x] **J04.05** `MailTemplateRenderTest` (24 mẫu × vi/en)
- [-] **J04.C1** 🔖 COMMIT `refactor(notification): move email templates onto a shared responsive layout` · hash: — (không có — A6)
- [x] **J04.C2** 🔖 COMMIT `feat(notification): add transactional email templates and a local preview` · hash: `47da54b`

## J05 — Đặt hàng & thanh toán (C2, C3) — nhánh `feature/c11-transaction-emails`
- [x] **J05.00** Facade / read-model đọc dòng hàng (G6)
- [x] **J05.01** `OrderMailListener` (COD): `ORDER_PLACED` + `NEW_ORDER_FOR_VENDOR`
- [x] **J05.02** `PaymentMailListener`: thành công / thất bại
- [x] **J05.03** `PaymentMailIT`, `OrderMailIT` (COD)
- [x] **J05.C1** 🔖 COMMIT `feat(order): email buyers and sellers when an order is placed` · hash: `90b8d0d`
- [x] **J05.C2** 🔖 COMMIT `feat(payment): email buyers when online payments succeed or fail` · hash: `abd0ba4`

## J06 — Hủy / từ chối đơn (C2, C4, C5)
- [x] **J06.00** `CheckoutSessionExpiredEvent` nếu G10 xác nhận thiếu
- [x] **J06.01** `ORDER_CANCELLED` 3 nguồn (từ chối / khách hủy / hết hạn)
- [x] **J06.02** `OrderMailIT` 3 nguồn hủy
- [x] **J06.C1** 🔖 COMMIT `feat(order): email buyers when orders are rejected, cancelled or expire` · hash: `90b8d0d`

## J07 — Trả hàng & hoàn tiền (C8)
- [x] **J07.00** `RefundCompletedEvent.transactionRef` (G7)
- [x] **J07.01** `RefundMailListener` (4 mẫu)
- [x] **J07.02** `RefundMailIT`
- [x] **J07.C1** 🔖 COMMIT `feat(support): email return requests, dispute results and completed refunds` · hash: `40428ea`

## J08 — Rút tiền (C9) — chặn bởi C9 (G8)
- [x] **J08.01** `WithdrawalMailListener` (số TK che) — làm ở C9 dưới tên `payment/wallet/application/WithdrawalNotifier` (gọi trực tiếp trong transaction, không qua sự kiện), 2026-12-06
- [x] **J08.02** `WithdrawalMailIT` — gộp vào `AdminWithdrawalIT` của C9 (chờ thư `WITHDRAWAL_APPROVED / REJECTED / COMPLETED`, số TK che)
- [ ] **J08.C1** 🔖 COMMIT `feat(payment): email sellers about withdrawal approval, rejection and completion` · hash: `…`

## J09 — Chuyển 7 nơi gọi cũ (D6)
- [x] **J09.00** Chốt `STAFF_INVITATION` (token) và OTP có / không `user_id`
- [x] **J09.01** Nhóm gửi ngay + log; nhóm queue
- [x] **J09.02** Hồi quy IT cũ + test "OTP đến ngay"
- [x] **J09.C1** 🔖 COMMIT `refactor(notification): route existing emails through the outbox log` · hash: `06f43c6`

## J10 — Kiểm thử & chạy thật
- [x] **J10.01** `docs/kiem-thu/kich-ban-2026-12-06-c11.md`
- [ ] **J10.02** Chạy thật (Mailpit + Playwright + Gmail một lần)
- [x] **J10.C1** 🔖 COMMIT `docs(notification): add transactional email real-run scenarios` · hash: gộp vào commit `docs(notification): record transactional emails as implemented`

## J11 — Hoàn thiện use case & tick tiến độ
- [x] **J11.01** Usecase.md
- [x] **J11.02** `CHECKLIST_TIEN_DO_UC.md`
- [x] **J11.03** `BAO_CAO_UC_DOC_LAP.md`
- [x] **J11.04** `Quản Lý UseCase.xlsx`
- [x] **J11.05** README ngày 2026-11-28 mục 7
- [x] **J11.06** CLAUDE.md (dòng C11 + bẫy kênh EMAIL)
- [x] **J11.07** Mở PR vào `develop` (2 PR xếp chồng)
- [x] **J11.C1** 🔖 COMMIT `docs(notification): record transactional emails as implemented` · hash: gộp vào commit `docs(notification): record transactional emails as implemented`

## Ghi chú

| Task | Ghi chú |
|---|---|
| J00.01 | `git config user.name` = `qu2nishere`. Chuỗi đã merge vào `develop`: C3, C4, C5, C6, C7, C8, C10 (một phần); **C9 chưa có code** |
| J00.04 | API 12.2 khớp D7. `users` không có cột ngôn ngữ — dùng `customer_profiles.preferred_language`. `ExpiredSessionSweeper` không phát sự kiện theo đơn → J06.00. Truy vấn hộp thư: 5 chỗ (D3). Mẫu cũ đã cùng bố cục, song ngữ bằng `th:with="en=…"` |
| J02.01 | Số migration `V34` (máy `develop` @ `bb15706` có tới `V33`). Kiểm lại `git log origin/develop -- db/migration` trước khi mở PR |
| J04.01 | `[-]` — giữ nguyên 13 mẫu cũ (plan mục 10 A6) |
| J05.00 | Không thêm facade: dòng hàng / tên shop đọc bằng SQL trong `order` (`OrderMailListener`), đơn đọc qua JPA để thấy thay đổi chưa flush (A7) |
| J06.00 | Thêm `order/reservation/event/CheckoutSessionExpiredEvent`, phát trong `ExpiredSessionSweeper.expire` |
| J07.00 | `RefundCompletedEvent` thêm `transactionRef` (mã hoàn VNPay / mã CK ngân hàng) + `at`; `RefundNotifier.refunded` nhận thêm 2 tham số |
| J08 | **Chặn bởi C9** — 3 mẫu `withdrawal-*.html` + `MailTemplate.WITHDRAWAL_*` + mẫu xem trước đã có (J04.03). Khi C9 phát sự kiện duyệt / từ chối / hoàn tất: listener ở `payment/wallet/application` gọi `TransactionalMailer.queue` (số TK qua `MailFormat.maskAccount`) |
| J09.02 | Test cũ phải sửa vì đếm cả dòng EMAIL: 15 lớp IT thêm `channel = 'IN_APP'` vào truy vấn `notifications` (thông báo trong app); `AccountDeletionIT` so `graceDays` theo số (biến đi qua JSON). Không đổi hành vi nghiệp vụ |
| J10.02 | Chưa làm — theo CLAUDE.md cột *Chạy* chỉ tick khi người dùng tự chạy thật; kịch bản 21 ca ở `docs/kiem-thu/kich-ban-2026-12-06-c11.md` |
| J11.04 | Excel: `S81` = Đang triển khai, `AA81` = `qu2nishere`, `U81` ghi hiện trạng (sửa bằng openpyxl — mở Excel để tính lại công thức) |
| J05.C1 / J06.C1 | Gộp một commit `90b8d0d` (cùng `OrderMailListener`) |
| J04.C1 | `[-]` — không chuyển mẫu cũ sang layout (A6) nên không có commit này |
| J11.07 | Một PR vào `develop` (thay 2 PR xếp chồng — mọi phần nằm trên một nhánh) |
| Cổng | `./mvnw verify` (offline) xanh 2026-12-06: 514 unit + 679 IT, 0 lỗi (1 bỏ qua có sẵn) — gồm `ModuleBoundaryTest`, `SchemaValidationIT`, `SeedDataIT`; chạy lại `OrderMailIT` + `BuyerCancelOrderIT` sau sửa cuối (chỉ báo shop khi shop đã biết đơn) — xanh |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan đầu (35 task, 12 commit) | nhánh `feature/plan-c3-c11` |
| 2026-12-06 | Rà code, lập lại plan: thêm G1–G11 (user_id NOT NULL, CHECK type, NPE `markFailed`, 5 truy vấn hộp thư, `@Retryable`, dòng hàng, thiếu `transactionRef`, C9 chưa có…), claim chống gửi trùng, bản chữ thuần, `MailFormat`; 42 task + 14 commit | chưa commit |
| 2026-12-06 | Thực hiện J00–J07, J09, J10.01, J11.01–06 (trừ commit / PR / chạy thật; J08 chờ C9): `V34`, outbox + gửi 4 luồng + `EmailRetryJob` + chống trùng, `MailRenderer` / `MailFormat` / `PlainText` / `MailQueue`, layout + 11 mẫu, `OrderMailListener`, `PaymentMailListener`, `RefundMailListener`, `CheckoutSessionExpiredEvent`, 7 nơi gọi cũ, `DevMailPreviewController`; test mới `EmailOutboxIT` (11), `OrderMailIT` (6), `RefundMailIT` (2), `MailTemplateRenderTest` (30), `MailBackoffTest`, `MailFormatTest`, `PlainTextTest`; tài liệu ENTITY 10.1, API_SPEC 1.17, Usecase.md, checklist, báo cáo, Excel, README ngày, CLAUDE.md, kịch bản 21 ca | chưa commit |
| 2026-12-06 | Commit 10 commit trên `feature/c11-email-outbox`: `00b8261` tài liệu chuẩn · `9748a26` hộp thư IN_APP · `b47c5b1` V34 · `650bd7e` outbox · `47da54b` mẫu + xem trước · `90b8d0d` email đơn · `abd0ba4` thanh toán thất bại · `40428ea` trả hàng · `06f43c6` email cũ · commit tài liệu ghi nhận; push + mở PR vào `develop` | xem PR |
| 2026-12-06 | J08.01–02 làm trong chuỗi C9 (`WithdrawalNotifier` + `AdminWithdrawalIT`); commit theo nhánh `feature/c9` | chưa commit |
