# PLAN — Chuỗi C11 Email giao dịch (UC-NOT-03) — bản lập lại sau khi rà code

| | |
|---|---|
| **Ngày lập** | 2026-12-06 (thay bản [2026-11-28](../../2026-11-28/server-spring/plan_email_giao_dich_c11.md) — bản cũ lập khi C3–C8 chưa có code) |
| **Thể loại** | server-spring — module `notification` feature `email` (mới: outbox, gửi bất đồng bộ, thử lại, nhật ký) + mẫu HTML `templates/email/`; listener gửi mail đặt ở **module nguồn** `order`, `payment`, `support` |
| **Use case** | Gửi email giao dịch tự động (UC-NOT-03) |
| **Tài liệu chuẩn** | UC-NOT-03 (Usecase.md) · API 12.2 (bảng *Email tự động*, "gửi lại email lỗi tối đa 3 lần — 5 phút") · ENTITY 10.1 `Notification` · `docs/cau-hinh-moi-truong.md` (SMTP, Mailpit) · [README 2026-11-28](../../2026-11-28/README.md) mục 3 (đồ thị module) |
| **Theo dõi tiến độ** | [progress_email_giao_dich_c11.md](progress_email_giao_dich_c11.md) — cùng mã task `Jxx.yy` |
| **Phụ trách** | Lấy theo **`git config user.name`** trên máy thực hiện (ghi vào progress ở J00.01); không ghi tên cố định |
| **Người commit** | danh tính git đã cấu hình trên máy đó — không `--author`, không `--no-verify`; không `Co-Authored-By` / dấu vết AI |
| **Mục tiêu** | UC-NOT-03 ⬜ → ✅. Mọi email giao dịch ở API 12.2 đi qua **một** outbox: ghi trong transaction nghiệp vụ, gửi sau commit trên luồng riêng, lỗi thử lại tối đa 3 lần có backoff, có nhật ký; mẫu HTML dùng chung một layout |

---

## 0. Hiện trạng đã rà (`develop` @ `d2875ce`, 2026-12-06)

### 0.1 Đã có — dùng lại

| Phần | Hiện trạng |
|---|---|
| **Gửi mail** | `common/mail`: `EmailSender` (cổng), `SmtpEmailSender` (Thymeleaf + `JavaMailSender`, multipart HTML, ảnh inline `cid:` banner / logo, `@Retryable` 3 lần 2/4 s **trong luồng gọi**; **chỉ HTML, không có bản chữ thuần**), `MailTemplate` (**13** mẫu: OTP, PASSWORD_CHANGED, NEW_DEVICE_LOGIN, EMAIL_CHANGED, DELETION_SCHEDULED, KYC×3, PAYOUT_ACCOUNT_CHANGED, STAFF_INVITATION, ACCOUNT_REACTIVATED, PRODUCT_APPROVED / REJECTED), `MailBranding`. Test có sẵn `FakeEmailSender`. |
| **Mẫu HTML** | 13 tệp đã dùng + `order-confirmed.html`, `refund.html` (**bản nháp 5–9 dòng, dùng cú pháp `{{…}}` không phải Thymeleaf, `MailTemplate` không trỏ tới** — viết lại, không "sửa"). Mỗi mẫu **tự chứa** bố cục (bảng 600 px, CSS inline, banner + logo, dòng preheader ẩn, song ngữ bằng `th:with="en=${lang=='en'}"` — không có `messages_*.properties`). **Chưa có layout chung** → mỗi mẫu lặp ~60 dòng khung. |
| **7 nơi gọi `EmailSender`** | `OtpChallengeService` (OTP — người dùng đang chờ), `AccountMailListener` (`@Async` AFTER_COMMIT: đổi mật khẩu / thiết bị lạ / đổi email / mở khóa), `AccountDeletionListener`, `UserFacade` (mời nhân viên), `ProductModerationMailer`, `KycNotifier` (`@Async` AFTER_COMMIT), `PayoutAccountService`. → Phần lớn **đã** gửi sau commit bất đồng bộ; thứ thiếu là **bền (outbox) + nhật ký + thử lại**, không phải "chặn luồng". |
| **Bảng `notifications`** (V10) | `user_id BIGINT NOT NULL` (FK `users`), `type` **CHECK 16 giá trị**, `channel` CHECK `IN_APP / EMAIL`, `delivery_status` CHECK `PENDING / SENT / DELIVERED / FAILED`, `retry_count INT` (nullable), `sent_at`; index duy nhất `idx_notifications_user_read_created`. `NotificationFacade` ghi `IN_APP` + `SENT`. |
| **Sự kiện nguồn đã có** | C3: `PaymentSucceededEvent` (kèm danh sách đơn), `PaymentFailedEvent`, `EscrowReleasedEvent`; C2: `CheckoutCreatedEvent` (COD); order: `OrderStatusChangedEvent(from,to,actor,reason)`, `OrderPaidEvent`, `OrderCompletedEvent`; **C8**: `RefundRequestOpenedEvent`, `RefundRequestUpdatedEvent`, `DisputeResolvedEvent`, `RefundCompletedEvent` (javadoc đã ghi "Email … (C11)"), `PaymentRefundSucceededEvent`. Đã có `PaymentNotificationListener`, `CheckoutNotificationListener`, `OrderLifecycleListener`, `RefundNotifier` (thông báo **trong app** — email chạy song song, không thay). |
| **Dev tool** | `DevOrderToolsController` (`@Profile("local")`, `/api/v1/dev/orders`) là mẫu cho `DevMailPreviewController`; `SecurityConfig` whitelist `/api/v1/dev/payments/**` — cần thêm đường dẫn xem trước mẫu. |

### 0.2 Còn thiếu / lệch so với plan 2026-11-28 (lý do lập lại)

| # | Phát hiện | Hệ quả cho plan |
|---|---|---|
| G1 | `notifications.user_id NOT NULL` → **OTP đăng ký / đặt lại mật khẩu cho email chưa có tài khoản không có `user_id`** để ghi nhật ký | Outbox chỉ chứa mail **có người nhận là user**; OTP của người chưa có tài khoản **không vào nhật ký DB** (chỉ log dòng, che email) — D6 viết lại |
| G2 | `notifications.type` là CHECK 16 giá trị; dòng EMAIL phải mang một `type` hợp lệ | Quy ước: `type` = loại gần nhất (`PAYMENT_SUCCESS`, `ORDER_STATUS_CHANGED`, `REFUND_PROCESSED`, `NEW_ORDER_FOR_VENDOR`…), còn `SYSTEM_ALERT` cho mail hệ thống / bảo mật; **mẫu thật nằm ở `template_key`** — không mở rộng CHECK (tránh đụng enum NFR-12) — D2 |
| G3 | `Notification.markFailed()` làm `retryCount += 1` trên `Integer` nullable → **NPE** khi `retry_count` NULL (dòng IN_APP hiện không set) | Entity dùng `Objects.requireNonNullElse`, dòng EMAIL luôn `retry_count = 0`; thêm `DEFAULT 0`? — **không** (đụng dòng IN_APP cũ); xử lý ở entity — J02.02 |
| G4 | **5 truy vấn đọc / ghi hộp thư** không lọc `channel`: `InboxQueryService` (liệt kê), `InboxReadModel` (đếm chưa đọc), `InboxReadService` (2 lệnh đánh dấu đã đọc), `NotificationFacade` (đánh dấu đã đọc) | Thêm `channel = 'IN_APP'` ở cả 5 (D3) — nếu sót, mail `PENDING` làm tăng chấm đỏ. IT hồi quy làm **trước** khi có dòng EMAIL đầu tiên |
| G5 | `@Retryable` ở `SmtpEmailSender` bọc **cả** đường OTP (cần giữ) lẫn đường outbox (không được lồng thử lại) | Tách: `send(...)` giữ `@Retryable` (đường gửi ngay); thêm `deliver(...)` **một lần, không retry** cho outbox; `send` gọi `deliver` qua proxy bean `MailDeliverer` (tránh self-invocation làm mất `@Retryable`) — D4 |
| G6 | Mẫu `ORDER_PLACED` cần **bảng hàng** (tên SP, phân loại, SL, giá); các event nguồn chỉ có id + tổng | Mỗi listener nguồn đọc dòng hàng bằng facade / read-model của **chính cạnh phụ thuộc đã có** (payment → order đã có từ C3; order tự đọc; support → order đã có từ C8). `notification` **không** đọc bảng của module khác — D7, J05.00 |
| G7 | `RefundCompletedEvent` **không có mã giao dịch hoàn** (có `method`, `amount`, `coins`); `PaymentRefundSucceededEvent` có `gatewayRefundId`/`bankReference` | Thêm trường `transactionRef` vào `RefundCompletedEvent` (phát từ nơi đã biết `PaymentRefund`) — J07.00 |
| G8 | **C9 chưa có code** (chỉ entity `WithdrawalRequest` + enum; không service / event / migration — progress C9: 0 / 42) | J08 (mail rút tiền) **không làm được** — C11 làm sẵn **3 mẫu + `MailTemplate` + xem trước + IT dựng sự kiện giả**; listener nối khi C9 phát `WithdrawalDecidedEvent` (tên do C9 chốt). UC-NOT-03 chỉ ✅ khi J08 xong; trước đó ghi `◐` |
| G9 | Migration: `V33` đã thuộc C7; C9 / C10 cũng giữ chỗ số tạm | Số của C11 = **`max(V*) + 1` lúc làm** (hiện là `V34`), kiểm `git log origin/develop -- db/migration` trước khi mở PR |
| G10 | Vòng đời đơn: "hủy" có **3 nguồn khác dạng event** — C4 shop từ chối / C5 khách hủy đi qua `OrderStatusChangedEvent(to=CANCELLED)`; **phiên checkout hết hạn** do `ExpiredSessionSweeper` có thể hủy theo **phiên** (không chắc phát event theo đơn) | Rà ở J00.04; nếu sweeper không phát event theo đơn → thêm event nhỏ `CheckoutSessionExpiredEvent(sessionId, userId, orderCodes)` ở `order` — J06.00 |
| G11 | Mail tiền / ngày: web dùng `shared/lib/format.ts` (VND, giờ VN); backend chưa có helper | Thêm `common/mail/MailFormat` (`vnd(long)`, `dateTimeVn(OffsetDateTime)`, `maskAccount(String)`) — J04.00; mọi mẫu nhận **chuỗi đã định dạng** từ listener, mẫu không tự tính |

---

## 1. Nguyên tắc bắt buộc

| # | Nguyên tắc | Nguồn |
|---|---|---|
| N1 | **Outbox**: email = một dòng `notifications` (`channel=EMAIL`, `delivery_status=PENDING`) ghi **trong transaction nghiệp vụ** → rollback thì không có mail; commit xong mới gửi | UC-NOT-03 b2 |
| N2 | Gửi trên **luồng riêng** (`ThreadPoolTaskExecutor` 4 luồng, hàng đợi 500), không chặn request / listener | UC-NOT-03 b2 |
| N3 | Lỗi → `markFailed`; job 5 phút gửi lại; tối đa **1 lần gửi đầu + 3 lần gửi lại**, hết lượt → `FAILED` vĩnh viễn + log ERROR | UC-NOT-03 b5; API 12.2 |
| N4 | **Một layout chung** (Thymeleaf fragment), bảng ≤ 600 px, CSS inline, ảnh có `alt`, **có bản chữ thuần** (`multipart/alternative`), tiền / ngày qua `MailFormat` | UC-NOT-03 b3 |
| N5 | Không đưa dữ liệu nhạy cảm: số TK che giữa, không token / mật khẩu; **`metadata_json` chỉ chứa biến an toàn** (không OTP, không link kích hoạt) | TS 9 |
| N6 | OTP / bảo mật **giữ đường gửi ngay** (người dùng đang chờ, có `@Retryable`); chỉ **ghi nhật ký** thêm khi có `user_id` (G1) | UC-NOT-03 b1 |
| N7 | `notification` chỉ cung cấp `TransactionalMailer`; **listener gửi mail đặt ở module nguồn**; `notification` **không import** `order / payment / support / vendor` | README 11-28 mục 3 |
| N8 | **Mail không bao giờ làm hỏng nghiệp vụ**: thiếu email / user ẩn danh → bỏ qua + log DEBUG; lỗi dựng biến mẫu → bắt, log WARN, không ném ra ngoài transaction tiền / tồn | TECH_STACK 4.5 |
| N9 | **Một dòng = một lần claim**: dispatcher và job đều "thuê" dòng bằng `UPDATE … RETURNING` (D5) → không bao giờ gửi trùng do hai luồng cùng nhặt | — |

---

## 2. Quyết định cần chốt trước khi làm

| # | Vấn đề | Đề xuất (đã cân nhắc G1–G11) | Chốt |
|---|---|---|:---:|
| D1 | **Nơi lưu outbox** | **Giữ bảng `notifications`, `channel = EMAIL`** (đúng ENTITY 10.1, không thêm bảng — TLCN cố định 65 bảng). Đổi lại: 5 truy vấn hộp thư phải lọc kênh (G4) và mail không có `user_id` không vào nhật ký (G1). Phương án thay: bảng riêng `email_outbox` (sạch hộp thư, nhật ký đủ OTP) nhưng **phải sửa ENTITY + tăng số bảng** — chỉ chọn nếu nhóm đồng ý đổi chuẩn | ☐ |
| D2 | **Migration** | `V34` (số theo G9): `notifications` thêm `template_key VARCHAR(50)`, `recipient_email VARCHAR(255)` (chụp lúc xếp hàng), `locale VARCHAR(5)`, `next_attempt_at TIMESTAMPTZ`, `last_error VARCHAR(500)`; **index một phần** `idx_notifications_email_due (next_attempt_at) WHERE channel='EMAIL' AND delivery_status IN ('PENDING','FAILED')`; UNIQUE một phần chống trùng (D10). Dòng IN_APP: các cột mới NULL — không ảnh hưởng. **Không** đổi CHECK `type` (G2) | ☐ |
| D3 | **Hộp thư không được thấy dòng EMAIL** | Thêm `channel = 'IN_APP'` ở **5 chỗ** (G4); `InboxExcludesEmailIT` kiểm cả danh sách, đếm chưa đọc, "đọc tất cả", "đọc một dòng" với dòng EMAIL `PENDING` | ☐ |
| D4 | **API outbox + tách gửi** | `TransactionalMailer.queue(MailCommand)` `@Transactional(MANDATORY)` → INSERT `PENDING` + publish `MailQueuedEvent(id)`. `MailDispatcher` `@TransactionalEventListener(AFTER_COMMIT)` → claim (N9) → `executor` → `MailDeliverer.deliver` (một lần, không retry; G5) → `markSent` / `markFailed`. `MailCommand{userId, template, variables, locale?, referenceType, referenceId, notificationType}`; email lấy từ `UserFacade.emailOf` **lúc queue**. `TransactionalMailer.logSent/logFailed(...)` cho đường gửi ngay (N6) | ☐ |
| D5 | **Backoff + claim** | Lần gửi đầu ngay sau commit. Lỗi → `retry_count+1`, `next_attempt_at` = +1 phút / +5 phút / +25 phút (lỗi lần 4 → `FAILED` hết lượt). **Claim**: `UPDATE notifications SET next_attempt_at = now()+interval '2 minutes' WHERE id IN (SELECT id … WHERE channel='EMAIL' AND delivery_status IN ('PENDING','FAILED') AND next_attempt_at<=now() AND retry_count<=3 ORDER BY next_attempt_at LIMIT 50 FOR UPDATE SKIP LOCKED) RETURNING *` — dòng đang được xử lý bị "thuê" 2 phút nên job không nhặt trùng; tắt máy giữa chừng thì hết thuê là được gửi lại. `EmailRetryJob` `fixedDelay 5 phút` | ☐ |
| D6 | **7 nơi gọi hiện có** (viết lại theo G1, N6) | **Gửi ngay + ghi nhật ký** (`logSent/logFailed`, chỉ khi có `user_id`): OTP đã đăng nhập (step-up, đổi email), `NEW_DEVICE_LOGIN`, `PASSWORD_CHANGED`, `EMAIL_CHANGED`. **Chuyển hẳn sang `queue`**: KYC×3, `PRODUCT_APPROVED/REJECTED`, `DELETION_SCHEDULED`, `STAFF_INVITATION`, `PAYOUT_ACCOUNT_CHANGED`, `ACCOUNT_REACTIVATED`. OTP đăng ký / quên mật khẩu (email chưa có user): chỉ log, không nhật ký DB. **Rủi ro**: `STAFF_INVITATION` có link kích hoạt chứa token → **không** lưu token vào `metadata_json` (N5): dựng link lúc gửi từ `StaffInvitationStore`, hoặc để mail này ở nhóm "gửi ngay + log" — chốt ở J09.00 | ☐ |
| D7 | **Danh sách email giao dịch mới** — 11 mẫu | Khách: `ORDER_PLACED` (COD gửi lúc đặt; online gửi khi thanh toán thành công — "hóa đơn điện tử"), `PAYMENT_FAILED`, `ORDER_CANCELLED`, `REFUND_REQUEST_UPDATE`, `REFUND_COMPLETED`, `DISPUTE_RESULT`; Shop: `NEW_ORDER_FOR_VENDOR`, `REFUND_REQUEST_NEW`, `DISPUTE_RESULT`, `WITHDRAWAL_APPROVED / REJECTED / COMPLETED`. **Đối chiếu với bảng API 12.2 ở J00.04** — nếu 12.2 có thêm (đang giao / đã giao) thì thêm mẫu, nếu thiếu mẫu nào ở đây thì ghi rõ "ngoài API, giữ vì UC" | ☐ |
| D8 | **Cách listener nguồn gọi `queue`** | Sự kiện nguồn đều phát **trong** transaction → dùng **`@EventListener` đồng bộ** (cùng transaction, tiền lệ `PaymentRefundSucceededEvent` ↔ support) để dòng outbox cùng commit/rollback với nghiệp vụ (N1). **Không** dùng `AFTER_COMMIT` (không còn transaction → `MANDATORY` ném lỗi). Mọi listener bọc `try/catch` ngoài phần INSERT (N8) | ☐ |
| D9 | **Người nhận & ngôn ngữ** | Email = `UserFacade.emailOf(userId)` lúc queue; trống / `ANONYMIZED` / chưa xác minh → không xếp hàng. Ngôn ngữ: kiểm `users` có cột locale không (J00.04); **không có → mặc định `vi`** (mọi mail cũ đang truyền `vi`; `en` chỉ khi tìm được nguồn thật) — **không thêm cột** chỉ cho mail | ☐ |
| D10 | **Chống gửi trùng** | UNIQUE một phần `(user_id, template_key, reference_type, reference_id) WHERE channel='EMAIL' AND template_key IN (…một lần…)` cho `ORDER_PLACED`, `NEW_ORDER_FOR_VENDOR`, `REFUND_COMPLETED`, `WITHDRAWAL_*`; `queue` bắt `DuplicateKey` → coi như đã xếp (IPN gửi lại không sinh mail thứ hai). Mẫu lặp được (`PAYMENT_FAILED`, `REFUND_REQUEST_UPDATE`) không UNIQUE nhưng `queue` bỏ qua nếu cùng khóa trong 10 phút | ☐ |
| D11 | **Xem trước mẫu** | `GET /api/v1/dev/mail-preview/{template}?lang=vi` `@Profile("local")` dựng HTML + bản chữ thuần từ **dữ liệu mẫu** (`MailSamples`); thêm `/api/v1/dev/mail-preview/**` vào whitelist `SecurityConfig` **chỉ khi profile local**; đồng thời dùng `MailSamples` cho `MailTemplateRenderTest` (một nguồn dữ liệu mẫu) | ☐ |
| D12 | **Theo dõi** | Nhật ký = các dòng EMAIL (`delivery_status`, `retry_count`, `last_error`) tra bằng SQL; log có `mailId`, `template`, `attempt` (che email: `a***@gmail.com`). Màn Admin tra cứu **ngoài phạm vi**; nếu C10 xong thì thêm số mail `FAILED` vào khối "việc tồn" của dashboard (tùy chọn, không chặn ✅) | ☐ |
| D13 | **Ngoài phạm vi** | AWS SES / SendGrid (giữ cổng `EmailSender`), email marketing, hủy đăng ký, màn Admin tra email, tuỳ chọn tắt email của người dùng | ☐ |

---

## 3. Luồng xử lý

```
Nguồn phát sự kiện (trong transaction) ─► Listener nguồn (@EventListener, đồng bộ)
      └─ dựng biến mẫu (chuỗi đã định dạng bằng MailFormat) ─► TransactionalMailer.queue(cmd)    [MANDATORY]
            ├─ thiếu email / ẩn danh / trùng (D10) → bỏ qua
            └─ INSERT notifications(channel=EMAIL, PENDING, template_key, recipient_email, metadata_json, next_attempt_at=now)
               + publish MailQueuedEvent(id)
AFTER_COMMIT ─► MailDispatcher ─► claim (thuê 2 phút) ─► executor "mail-" (4 luồng, queue 500; đầy → bỏ, job nhặt)
      └─ MailDeliverer.deliver (HTML + chữ thuần, một lần)
            ├─ OK  → markSent(sent_at)
            └─ lỗi → markFailed(last_error, next_attempt_at theo D5)  [retry_count 4 → FAILED vĩnh viễn, log ERROR]
EmailRetryJob (5 phút) ─► claim lô 50 (SKIP LOCKED) ─► cùng đường gửi — cứu cả mail PENDING mất do tắt máy
OTP / bảo mật ─► EmailSender.send (@Retryable, gửi ngay) ─► TransactionalMailer.logSent / logFailed (nếu có user_id)
```

---

## 4. Cây file sẽ tạo / sửa

```
server-spring/src/main/resources/db/migration/V34__c11_email_outbox.sql        (mới — số theo G9)
server-spring/src/main/resources/templates/email/
    layout/base.html (mới — th:fragment: khung, banner, preheader, footer; slot nội dung)
    fragments/order-items.html · fragments/money-row.html · fragments/button.html (mới)
    order-confirmed.html · refund.html (VIẾT LẠI — hiện là bản nháp {{…}})
    payment-failed.html · order-cancelled.html · new-order-vendor.html
    refund-request-new.html · refund-request-update.html · dispute-result.html
    withdrawal-approved.html · withdrawal-rejected.html · withdrawal-completed.html   (mới)
server-spring/src/main/java/com/genie/
├── common/mail/MailTemplate.java        (sửa) + 11 mẫu; thêm cờ `once` (UNIQUE) và `defaultType`
├── common/mail/EmailSender.java         (sửa) giữ send(); SmtpEmailSender: bản chữ thuần + tách deliver (G5)
├── common/mail/MailDeliverer.java       (mới — bean riêng, không @Retryable)
├── common/mail/MailFormat.java          (mới — vnd / dateTimeVn / maskAccount — G11)
├── common/mail/PlainText.java           (mới — HTML → chữ thuần: bỏ thẻ, giữ xuống dòng, "Nhãn: giá trị")
├── notification/email/application/  TransactionalMailer · MailCommand · MailQueuedEvent · MailDispatcher
│                                    EmailRetryJob · MailBackoff · MailOutboxRepository (JDBC claim) · MailExecutorConfig
├── notification/email/infra/        DevMailPreviewController (@Profile local) · MailSamples
├── notification/inbox/…             InboxQueryService · InboxReadModel · InboxReadService · NotificationFacade (sửa — lọc IN_APP)
├── notification/inbox/domain/Notification.java (sửa — cột mới, markFailed an toàn null, markSent)
├── order/order/application/OrderMailListener.java            (mới — J05/J06)
├── payment/vnpay/application/PaymentMailListener.java        (mới — J05)
├── support/refund/application/RefundMailListener.java        (mới — J07)
├── payment/wallet/application/WithdrawalMailListener.java    (mới — J08, SAU C9)
└── 7 nơi gọi cũ (D6)
server-spring/src/test/java/com/genie/notification/email/…
    MailBackoffTest · PlainTextTest · MailFormatTest · MailTemplateRenderTest (13 cũ + 11 mới, dùng MailSamples)
    InboxExcludesEmailIT · TransactionalMailerIT · MailDispatcherIT · EmailRetryJobIT · MailClaimConcurrencyIT
    OrderMailIT · PaymentMailIT · RefundMailIT · (WithdrawalMailIT — J08)
docs: ENTITY (10.1 cột mới + Phụ lục E luồng outbox) · API_SPEC 12.2 · Usecase.md · CHECKLIST_TIEN_DO_UC.md · BAO_CAO_UC_DOC_LAP.md · Quản Lý UseCase.xlsx
docs/kiem-thu/kich-ban-2026-12-06-c11.md
```

---

## 5. Bảng ánh xạ sự kiện → mẫu → người nhận → nơi gọi

| Sự kiện nguồn | Mẫu | Người nhận | Listener (module) | Biến cần đọc thêm | Có sẵn? |
|---|---|---|---|---|---|
| `CheckoutCreatedEvent` (COD) | `ORDER_PLACED` | Khách | `OrderMailListener` (order) | dòng hàng + tổng từng đơn | ✅ event |
| `CheckoutCreatedEvent` (COD) | `NEW_ORDER_FOR_VENDOR` | Mỗi shop | `OrderMailListener` | mã đơn, hạn xác nhận 24 h | ✅ |
| `PaymentSucceededEvent` | `ORDER_PLACED` | Khách | `PaymentMailListener` (payment) | dòng hàng qua facade order (G6) | ⚠ cần facade đọc dòng hàng |
| `PaymentSucceededEvent` | `NEW_ORDER_FOR_VENDOR` | Mỗi shop (`PaidOrder.vendorUserId`) | `PaymentMailListener` | — | ✅ |
| `PaymentFailedEvent` | `PAYMENT_FAILED` | Khách | `PaymentMailListener` | link thanh toán lại, hạn giữ hàng | ⚠ đọc phiên |
| `OrderStatusChangedEvent(to=CANCELLED)` | `ORDER_CANCELLED` | Khách; thêm shop khi `actor=CUSTOMER` | `OrderMailListener` | lý do, phần đã hoàn | ✅ (reason) |
| Phiên hết hạn (G10) | `ORDER_CANCELLED` | Khách | `OrderMailListener` | — | ⚠ có thể thiếu event |
| `RefundRequestOpenedEvent` | `REFUND_REQUEST_NEW` | Shop | `RefundMailListener` (support) | hạn 48 h (`shopDeadlineAt`) | ✅ |
| `RefundRequestUpdatedEvent` | `REFUND_REQUEST_UPDATE` | Khách | `RefundMailListener` | `action`, `message` | ✅ |
| `DisputeResolvedEvent` | `DISPUTE_RESULT` | Khách + Shop | `RefundMailListener` | `outcome`, `verdict` | ✅ |
| `RefundCompletedEvent` | `REFUND_COMPLETED` | Khách | `RefundMailListener` | **mã giao dịch hoàn** | ⚠ thiếu (G7) |
| `WithdrawalDecidedEvent` / `…CompletedEvent` (C9) | `WITHDRAWAL_*` | Shop | `WithdrawalMailListener` (payment) | số TK che, mã giao dịch ngân hàng | ❌ C9 chưa có (G8) |
| Các email hiện có | (13 mẫu) | — | 7 nơi gọi — D6 | — | ✅ |

---

## 6. Cổng kiểm tra trước mỗi task `COMMIT`

1. `cd server-spring && ./mvnw verify` — gồm `ModuleBoundaryTest` (**`notification` không import `order / payment / support / vendor`**), `SchemaValidationIT`, `SeedDataIT`, `MailTemplateRenderTest`.
2. Backend `local` + Mailpit (`SMTP_HOST=localhost SMTP_PORT=1025` nếu `.env` trỏ Gmail): mail mới hiện ở `http://localhost:8025`, đọc được ở 360 px, có tab **Text**.
3. `GET /me/notifications` và số chưa đọc **không** thay đổi khi có dòng EMAIL.
4. Tick progress, ghi mã commit vào Nhật ký.

---

## 7. Danh sách task theo giai đoạn

Ký hiệu: `Jxx.yy` = task; `Jxx.Cn` = task commit.

### J00 — Chuẩn bị & rà soát còn lại
- **[J00.01]** `git config user.name` / `user.email` → ghi *Phụ trách*; ghi chuỗi đã merge (C3 / C4 / C5 / C6 / C7 / C8: có; C9: chưa).
- **[J00.02]** Chốt D1–D13 vào progress (D1, D6, D9 cần người quyết).
- **[J00.03]** Nhánh `feature/c11-email-outbox` từ `develop`; kiểm số migration kế (G9).
- **[J00.04]** Rà: bảng API 12.2 ↔ D7 · `users` có cột locale không · `ExpiredSessionSweeper` có phát event theo đơn không (G10) · facade đọc dòng hàng của order (G6) · `StaffInvitationStore` (D6) · 5 truy vấn hộp thư (G4) · `MailBranding` ảnh cid.

### J01 — Tài liệu trước
- **[J01.01]** ENTITY 10.1 (cột D2, luồng outbox, backoff, chống trùng, quy ước `type`/`template_key`), Phụ lục E; API_SPEC 12.2 (cột *mẫu*, *thời điểm gửi*, chu kỳ job); Usecase.md UC-NOT-03.
- **[J01.C1]** COMMIT — `docs(notification): specify the transactional email outbox and retry policy`

### J02 — Migration & hộp thư (làm trước mọi dòng EMAIL)
- **[J02.01]** `V34__c11_email_outbox.sql` (D2, index một phần, UNIQUE D10) + chạy `SchemaValidationIT`.
- **[J02.02]** `Notification`: cột mới; `markSent`; `markFailed(error, nextAt)` an toàn null (G3).
- **[J02.03]** Lọc `channel='IN_APP'` ở 5 chỗ (D3) + `InboxExcludesEmailIT`.
- **[J02.C1]** COMMIT — `fix(notification): keep email rows out of the in-app inbox`  *(đi trước)*
- **[J02.C2]** COMMIT — `feat(db): add email outbox scheduling columns to notifications`

### J03 — Outbox, gửi bất đồng bộ & thử lại
- **[J03.01]** `MailExecutorConfig` (4 luồng, queue 500, từ chối → bỏ, job nhặt), `MailCommand`, `MailQueuedEvent`, `TransactionalMailer.queue/logSent/logFailed` (D4, D9, D10, N8).
- **[J03.02]** `MailOutboxRepository` (claim D5, `RETURNING`), `MailBackoff`, `MailDispatcher`.
- **[J03.03]** `MailDeliverer` + `SmtpEmailSender` (G5): `send` giữ `@Retryable`, `deliver` một lần; `EmailRetryJob`.
- **[J03.04]** Test: `MailBackoffTest`; `TransactionalMailerIT` (ngoài transaction → lỗi; rollback → không dòng, không gửi; trùng D10; user ẩn danh → bỏ); `MailDispatcherIT` (fake sender lỗi 2 lần → `retry_count=2`, lần 3 `SENT`; lỗi mãi → `FAILED` sau 1+3 lần, `last_error` có nội dung); `EmailRetryJobIT` (dòng `PENDING` quá hạn thuê → được gửi; dòng đang thuê → không); `MailClaimConcurrencyIT` (2 luồng claim cùng lúc → mỗi dòng gửi đúng 1 lần).
- **[J03.C1]** COMMIT — `feat(notification): queue transactional emails in an outbox and retry failures`

### J04 — Layout & mẫu HTML
- **[J04.00]** `MailFormat` (+ test), `PlainText` (+ test, giữ bảng hàng đọc được ở dạng chữ), `SmtpEmailSender` gửi `multipart/alternative` (chữ thuần + HTML) **vẫn kèm ảnh inline** (G: hiện chỉ có HTML).
- **[J04.01]** `layout/base.html` + `fragments/*`; chuyển **13 mẫu cũ** sang layout (giữ nguyên chữ, ảnh render không đổi — so ảnh chụp Mailpit trước/sau cho OTP, KYC, mời nhân viên).
- **[J04.02]** Viết lại `order-confirmed.html`, `refund.html`; 9 mẫu mới (D7, trừ rút tiền) + `MailTemplate` (cờ `once`, `defaultType`).
- **[J04.03]** 3 mẫu rút tiền (D7) — làm ở đây để duyệt giao diện, chưa nối sự kiện.
- **[J04.04]** `MailSamples` + `DevMailPreviewController` (D11) + whitelist `SecurityConfig` theo profile.
- **[J04.05]** `MailTemplateRenderTest`: mỗi mẫu × `vi/en` render được; không còn `${`/`{{`/`th:`; có `<title>`; bản chữ thuần không rỗng; số TK đã che.
- **[J04.C1]** COMMIT — `refactor(notification): move email templates onto a shared responsive layout`
- **[J04.C2]** COMMIT — `feat(notification): add transactional email templates and a local preview`

### J05 — Đặt hàng & thanh toán (C2, C3) — nhánh `feature/c11-transaction-emails`
- **[J05.00]** Facade / read-model đọc dòng hàng (G6) — dùng cái sẵn có nếu đủ, không thì thêm 1 phương thức vào facade của module **sở hữu** dữ liệu.
- **[J05.01]** `OrderMailListener` (COD): `ORDER_PLACED` + `NEW_ORDER_FOR_VENDOR`.
- **[J05.02]** `PaymentMailListener`: thanh toán thành công → `ORDER_PLACED` (khách) + `NEW_ORDER_FOR_VENDOR` (từng shop); thất bại → `PAYMENT_FAILED`.
- **[J05.03]** `PaymentMailIT` (IPN thành công → 1 + N dòng; IPN gửi lại → không thêm), `OrderMailIT` (COD).
- **[J05.C1]** COMMIT — `feat(order): email buyers and sellers when an order is placed`
- **[J05.C2]** COMMIT — `feat(payment): email buyers when online payments succeed or fail`

### J06 — Hủy / từ chối đơn (C2, C4, C5)
- **[J06.00]** Nếu G10 xác nhận thiếu event theo đơn → `CheckoutSessionExpiredEvent` ở `order`.
- **[J06.01]** `ORDER_CANCELLED`: shop từ chối (C4), khách hủy (C5 — báo cả shop), tự hủy quá hạn (C2); kèm lý do + phần đã hoàn (tiền / Điểm / voucher).
- **[J06.02]** `OrderMailIT` bổ sung 3 nguồn hủy, đúng người nhận + nội dung lý do.
- **[J06.C1]** COMMIT — `feat(order): email buyers when orders are rejected, cancelled or expire`

### J07 — Trả hàng & hoàn tiền (C8)
- **[J07.00]** Thêm `transactionRef` vào `RefundCompletedEvent` (G7) + sửa nơi phát + test C8 liên quan.
- **[J07.01]** `RefundMailListener`: `REFUND_REQUEST_NEW`, `REFUND_REQUEST_UPDATE`, `DISPUTE_RESULT` (hai bên), `REFUND_COMPLETED`.
- **[J07.02]** `RefundMailIT`.
- **[J07.C1]** COMMIT — `feat(support): email return requests, dispute results and completed refunds`

### J08 — Rút tiền (C9) — **chặn bởi C9 (G8)**
- **[J08.01]** Khi C9 phát sự kiện duyệt / từ chối / hoàn tất: `WithdrawalMailListener`, số TK che (N5).
- **[J08.02]** `WithdrawalMailIT`.
- **[J08.C1]** COMMIT — `feat(payment): email sellers about withdrawal approval, rejection and completion`
- *Nếu C11 xong trước C9:* đánh `[-]` kèm lý do, UC-NOT-03 ở `◐`; mở task bổ sung khi C9 merge.

### J09 — Chuyển 7 nơi gọi cũ (D6)
- **[J09.00]** Chốt `STAFF_INVITATION` (token — N5) và OTP có / không `user_id`.
- **[J09.01]** Nhóm *gửi ngay + log*: `OtpChallengeService`, `AccountMailListener` (thiết bị lạ / đổi mật khẩu / đổi email). Nhóm *queue*: `KycNotifier`, `ProductModerationMailer`, `AccountDeletionListener`, `PayoutAccountService`, mở khóa tài khoản, `UserFacade` (nếu D6 cho phép).
- **[J09.02]** Hồi quy: `RegisterFlowIT`, `PasswordFlowIT`, `AccountDeletionIT`, `KycDecisionIT`, `ProductModerationIT`, `StaffActivationIT`, `PayoutAccountIT`, `OtpEmailTemplateTest` xanh + có dòng nhật ký (kèm test hành vi **không đổi**: OTP vẫn đến ngay, không chờ job).
- **[J09.C1]** COMMIT — `refactor(notification): route existing emails through the outbox log`

### J10 — Kiểm thử & chạy thật
- **[J10.01]** `docs/kiem-thu/kich-ban-2026-12-06-c11.md` — TC-C11-01…: mỗi hàng ở mục 5 tạo đúng một mail ở Mailpit, đúng số tiền / mã; tắt Mailpit giữa chừng → `FAILED` rồi tự gửi lại khi bật (≤ 3 lần, mốc 1/5/25 phút — chỉnh `genie.mail.backoff` để chạy thử nhanh); tắt backend khi mail `PENDING` → bật lại được gửi; rollback nghiệp vụ không có mail; IPN gửi lại không trùng; 360 px + tab Text; một lần Gmail thật (`.env`, không commit); chấm đỏ hộp thư không đổi.
- **[J10.02]** Chạy thật (backend `local` + Mailpit + web, Playwright thao tác, kiểm Mailpit qua `GET http://localhost:8025/api/v1/messages`); mỗi lỗi một commit `fix(…)`.
- **[J10.C1]** COMMIT — `docs(notification): add transactional email real-run scenarios`

### J11 — Hoàn thiện use case & tick tiến độ
- **[J11.01]** Usecase.md *Hiện trạng* UC-NOT-03 (ghi rõ mail đã nối / chưa — J08).
- **[J11.02]** `CHECKLIST_TIEN_DO_UC.md`: BE / Test / Chạy (UC chạy nền: GD, Nối `—`), Trạng thái (✅ khi mọi hàng mục 5 đã nối; thiếu C9 → `◐` + liệt kê), cột Phụ trách = tên J00.01, số mục 1 + phân hệ 10, dòng mục 5 *Nhật ký*.
- **[J11.03]** `BAO_CAO_UC_DOC_LAP.md` mục C11 · **[J11.04]** `Quản Lý UseCase.xlsx` UC-NOT-03 cột AA · **[J11.05]** README ngày 11-28 mục 7 tick C11 · **[J11.06]** CLAUDE.md thêm dòng C11 + bẫy `notifications` kênh EMAIL.
- **[J11.C1]** COMMIT — `docs(notification): record transactional emails as implemented`
- **[J11.07]** PR vào `develop`: `c11-email-outbox` (J00–J04) rồi `c11-transaction-emails` (J05–J11); mô tả nêu rõ PR > 400 dòng và phần J08 chờ C9.

---

## 8. Ngoài phạm vi
AWS SES / SendGrid, email marketing, hủy đăng ký / tuỳ chọn tắt email, màn Admin tra cứu email, đẩy email cho thông báo hệ thống Admin gửi hàng loạt (đã có kênh `platform_notifications`).

## 9. Rủi ro & cách xử lý

| Rủi ro | Xử lý |
|---|---|
| Dòng EMAIL lọt vào hộp thư / làm tăng chấm đỏ | D3 làm **đầu tiên** (J02.C1 đi trước), `InboxExcludesEmailIT` |
| Mail gửi khi transaction rollback | `MANDATORY` + gửi `AFTER_COMMIT`; IT |
| Mất mail khi tắt máy / SMTP lỗi | Dòng `PENDING` bền + `EmailRetryJob` + thuê 2 phút (D5) |
| Hai luồng cùng gửi một mail | Claim `UPDATE … RETURNING` + `MailClaimConcurrencyIT` (N9) |
| Webhook / IPN chạy lại gửi trùng | UNIQUE một phần (D10) + bắt `DuplicateKey` |
| Lỗi dựng mail làm hỏng thanh toán / hoàn tiền | N8: listener nguồn `try/catch`, mail chỉ INSERT một dòng |
| Rò token vào `metadata_json` / log | N5; `STAFF_INVITATION` xử lý riêng (D6, J09.00); log che email |
| OTP chậm vì đi qua hàng đợi | Giữ đường gửi ngay (N6); IT hồi quy đo "đến trong cùng request" |
| Vòng phụ thuộc `notification ↔ module nguồn` | N7; listener ở module nguồn; `ModuleBoundaryTest` |
| Trùng số migration với C9 / C10 | G9: lấy `max+1` lúc làm, kiểm `origin/develop` trước PR |
| C9 trễ → UC-NOT-03 không ✅ | Làm trước mẫu + xem trước (J04.03); J08 tách, ghi `◐` rõ ràng |

---

## 10. Điều chỉnh khi thực hiện (2026-12-06)

| # | Plan ghi | Đã làm | Lý do |
|---|---|---|---|
| A1 | `MailDeliverer` bean riêng (G5) | `EmailSender.sendOnce` (mặc định gọi `send`; `SmtpEmailSender` cài bản không `@Retryable`) + `common/mail/MailRenderer` dùng chung cho gửi thật / xem trước | `FakeEmailSender` của test thay được cả hai đường; không cần thêm bean |
| A2 | UNIQUE `(user_id, template_key, reference_type, reference_id)` liệt kê mẫu trong migration (D10) | Cột `dedupe_key` + UNIQUE một phần `(user_id, dedupe_key) WHERE channel = 'EMAIL'`; `MailTemplate.once()` quyết định | Thêm mẫu "một lần" sau này không cần migration |
| A3 | `MailQueuedEvent` + `MailExecutorConfig` (bean) | Đăng ký `afterCommit` trực tiếp; executor `mail-*` nằm trong `MailDispatcher` (không phải bean) | Một bean `Executor` mới làm Spring Boot 3.3 bỏ `applicationTaskExecutor` của mọi `@Async` |
| A4 | `queue` có `@Transactional(MANDATORY)` | Kiểm `isActualTransactionActive()` bằng tay, không proxy giao dịch; người nhận đọc bằng SQL | Lỗi đi qua proxy giao dịch đang tham gia sẽ đánh dấu rollback cả transaction tiền / tồn (N8) |
| A5 | 7 nơi gọi cũ chuyển sang `TransactionalMailer` (D6) | Cổng `common/mail/MailQueue` (`queueNow` — transaction riêng sau commit; `logSent` / `logFailed` — ghi sau khi transaction ngoài kết thúc); `PayoutAccountService` (vendor) gọi `queue` ngay trong transaction | `auth` / `catalog` không được import `notification` (vòng `notification → auth`); ghi nhật ký giữa transaction có thể chờ khóa `users` |
| A6 | Chuyển 13 mẫu cũ sang layout (J04.01) | **Giữ nguyên** 13 mẫu cũ (đã cùng bố cục); layout chung dùng cho 11 mẫu mới | Mẫu cũ có test khẳng định từng chi tiết (`OtpEmailTemplateTest`…), giao diện đã thống nhất — chuyển không thêm giá trị, chỉ thêm rủi ro |
| A7 | `PaymentMailListener` gửi hóa đơn khi thanh toán thành công (J05.02) | Hóa đơn online gửi từ `order` khi nghe `OrderPaidEvent` (không COD); `payment` chỉ gửi `PAYMENT_FAILED` | Dữ liệu đơn / dòng hàng nằm ở `order`; không cần thêm facade cho `payment` (G6) |
| A8 | Ngôn ngữ mặc định `vi`, tìm nguồn `en` (D9) | `customer_profiles.preferred_language` (đã có) | Không thêm cột |
| A9 | Lý do hủy theo ngôn ngữ người nhận | Nhãn lý do (API 16.4) ghi bằng tiếng Việt trong biến `reason` | Listener không biết ngôn ngữ người nhận lúc dựng biến; thư `en` vẫn dịch phần còn lại |
