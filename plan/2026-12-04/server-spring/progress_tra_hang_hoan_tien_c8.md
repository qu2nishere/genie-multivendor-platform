# PROGRESS — Chuỗi C8 Trả hàng & hoàn tiền (UC-SUP-01 · UC-SUP-02 · UC-SUP-03 · UC-SUP-04)

| | |
|---|---|
| **Plan** | [plan_tra_hang_hoan_tien_c8.md](./plan_tra_hang_hoan_tien_c8.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 · sửa & chuyển sang `plan/2026-12-04/` ngày 2026-12-04 |
| **Use case** | Tạo yêu cầu Trả hàng / Hoàn tiền (UC-SUP-01) · Người bán tiếp nhận và xử lý yêu cầu trả hàng (UC-SUP-02) · Nhân viên sàn phân xử tranh chấp khiếu nại (UC-SUP-03) · Thực hiện hoàn tiền — VNPay / VietQR / COD (UC-SUP-04) |
| **Tổng** | 47 task + 14 commit, 12 giai đoạn |
| **Nhánh** | `feature/c8-refund-requests` (U00–U04, U07–U08) → `feature/c8-refund-execution` (U05) → `feature/c8-disputes` (U06, U09–U11) — thực tế: 11 commit trên **một** nhánh `feature/c8-refund-requests` (code của 3 phần phụ thuộc nhau, mỗi commit đều build được); tách PR theo nhóm commit nếu cần |
| **Phụ trách** | qu2nishere (`git config user.name` — U00.01) |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-12-04 — đã commit (11 commit trên `feature/c8-refund-requests`); PR #137 đã mở; chờ chạy thật (U10.03) (60 / 61) |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Điều kiện tạo yêu cầu** | ☑ | Như đề xuất; cửa sổ 7 ngày dùng `OrderActions.RETURN_WINDOW` của C5 — 2026-12-04 |
| D2 | **Đầu vào** (API 7.5 🔁) | ☑ | **Theo API 7.5** (ưu tiên hình dạng request của API): `evidence[{object_key, media_type}]`, `refund_bank{bank_code, account_number, account_holder}`, `note` tùy chọn; lý do theo API 16 (7 mã: `DAMAGED_IN_TRANSIT, WRONG_SIZE_COLOR, COUNTERFEIT, MISSING_ACCESSORIES, NOT_RECEIVED, NOT_AS_DESCRIBED, DEFECTIVE`); `NOT_RECEIVED` không cần bằng chứng, chỉ đi với `REFUND_ONLY`; loại tệp suy từ khóa — 2026-12-04 |
| D3 | **Số tiền từng món** | ☑ | Công thức cộng dồn `⌊X·(c+q)/n⌋ − ⌊X·c/n⌋` cho tiền hàng / hoa hồng / voucher sàn / Điểm; ship hoàn khi lần này trả nốt toàn bộ đơn (mọi lý do đều là lỗi shop / vận chuyển); chặn theo `netPaidAmount`. Lưu 5 cột số liệu ở `refund_requests` (thêm so với plan) để D12 ghi sổ đúng số đã chốt — 2026-12-04 |
| D4 | **Bằng chứng** | ☑ | `REFUND_EVIDENCE` ≤ **10 MB** mọi tệp, JPEG / PNG / WebP / MP4 — theo LUU_TRU + API 4.1 (bỏ đề xuất video 100 MB / webm); `uploaded_by_role`; `POST /seller/refund-requests/{id}/evidence` — 2026-12-04 |
| D5 | **Khi tạo** (UC-SUP-01 b7) | ☑ | Như đề xuất (ký quỹ `HELD / PENDING_FUNDING → DISPUTED`; đang `FROZEN` → nhớ `DISPUTED`) — 2026-12-04 |
| D6 | **Shop xử lý** (API 10.4) | ☑ | Như đề xuất; shop "Nhờ sàn" được ở `REQUESTED / AWAITING_EVIDENCE / SHOP_REJECTED` (giao diện có nút ở `SHOP_REJECTED`) — 2026-12-04 |
| D7 | **Vận đơn chiều về** | ☑ | Như đề xuất; tạo vận đơn sau commit (transaction mới), hãng lỗi → báo Staff; `SellerShipments.returnParcel` dựng kiện `cod = 0` — 2026-12-04 |
| D8 | **Hạn chót** (cron 15 phút) | ☑ | Như đề xuất (cron `genie.refund.deadline-cron`, mặc định 15 phút) — 2026-12-04 |
| D9 | **Tài khoản nhận hoàn & mã chuyển khoản** | ☑ | Như đề xuất + cột `refund_bank_masked`; danh mục ngân hàng đọc chung `banks/banks.json` (không thêm cạnh `support → vendor`) — 2026-12-04 |
| D10 | **Thực hiện hoàn — VNPay** (UC-SUP-04 b1) | ☑ | Như đề xuất; **mỗi yêu cầu một `payment_refunds`** (UNIQUE `refund_request_id`), thử lại dùng chính dòng đó (`attempts`, `failure_reason`); cổng `VnpayRefundGateway` (test thay bản giả) — 2026-12-04 |
| D11 | **Thực hiện hoàn — VietQR / COD** | ☑ | Như đề xuất; COD chưa đối soát **chưa tạo** lệnh hoàn — Admin thấy "Chờ đối soát COD"; tiền về (`OrderPaidEvent`) thì mở lệnh — 2026-12-04 |
| D12 | **Ghi nhận hoàn xong** (một transaction) | ☑ | Như đề xuất, trừ: **không đảo `COMMISSION_REVENUE`** (hoa hồng chỉ ghi nhận lúc giải ngân — đã bỏ khỏi ký quỹ bằng `applyPartialRefund`); **bỏ thu hồi ví** khi ký quỹ đã giải ngân (không xảy ra trong luồng MVP — Staff tay). Điểm hoàn qua `CoinFacade.refundForRefundRequest` (tham chiếu `checkout:{phiên}:refund:{yêu cầu}`) — 2026-12-04 |
| D13 | **Phong tỏa ký quỹ** (API 11.4) | ☑ | Như đề xuất — 2026-12-04 |
| D14 | **Phân xử** (API 11.4) | ☑ | **Theo API 11.4**: `outcome ∈ REFUND_NOW, RETURN_THEN_REFUND, DENY, CARRIER_FAULT`, `verdict` bắt buộc; Staff **không** sửa số tiền (bỏ `refund_amount?`); `CARRIER_FAULT` giải ngân bằng `EscrowFacade.releaseNow(…, "CARRIER_FAULT")`; mở lại chỉ phán quyết có lợi cho khách, chưa có lệnh hoàn đang chạy / đã xong — 2026-12-04 |
| D15 | **Khách sau khi shop từ chối** (API 7.7, 7.8) | ☑ | Như đề xuất — 2026-12-04 |
| D16 | **Bổ sung bằng chứng** (API 7.6) | ☑ | Như đề xuất — 2026-12-04 |
| D17 | **Cài cổng `CancellationRefunds`** (C4 / C5) | ☑ | Như đề xuất (`@Lazy` cắt vòng bean `OrderLifecycleService ↔ SupportCancellationRefunds`) — 2026-12-04 |
| D18 | **Hoàn chuyển khoản muộn** (C3 D10 `LATE_PAYMENT_REFUND`) | ☑ | **Bỏ** (`[-]`) — Staff xử lý ngoài hệ thống như cũ — 2026-12-04 |
| D19 | **Danh sách của khách** | ☑ | Như đề xuất (`GET /me/refund-requests`, `/{id}`) — 2026-12-04 |
| D20 | **Thông báo & sự kiện** | ☑ | Như đề xuất; thông báo trong app + 4 sự kiện công khai `support/refund/event` — 2026-12-04 |
| D21 | **Cờ web** | ☑ | Như đề xuất (`refunds`, `seller-refunds`, `admin-disputes`); cần thêm `upload` để bằng chứng lên Silo thật — 2026-12-04 |
| D22 | **Ngoài phạm vi** | ☑ | Như đề xuất + hoàn chuyển khoản muộn (D18) — 2026-12-04 |
| D23 | **Đối soát COD khi đơn đang trả hàng** (mới 2026-12-04) | ☑ | Như đề xuất; thêm luật khớp của `CodReconciliationService.check` (`REMITTABLE`) — 2026-12-04 |
| D24 | **Tự hoàn tất đơn hoàn một phần** (mới 2026-12-04) | ☑ | Như đề xuất — 2026-12-04 |
| D25 | **Danh sách "yêu cầu đang mở"** (mới 2026-12-04) | ☑ | Như đề xuất (`OpenRefundStatusesTest`) — 2026-12-04 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| U00 | Chuẩn bị | 7 | 0 | 7 / 7 |
| U01 | Tài liệu trước | 3 | 1 | 4 / 4 |
| U02 | Migration, đồng bộ trạng thái & cầu nối C3 / C4 / C5 | 5 | 3 | 8 / 8 |
| U03 | Khách tạo yêu cầu (UC-SUP-01) | 4 | 1 | 5 / 5 |
| U04 | Shop xử lý & hạn chót (UC-SUP-02) | 5 | 1 | 6 / 6 |
| U05 | Thực hiện hoàn tiền (UC-SUP-04) — nhánh `feature/c8-refund-execution` | 5 | 2 | 7 / 7 |
| U06 | Sàn phân xử (UC-SUP-03) — nhánh `feature/c8-disputes` | 3 | 1 | 4 / 4 |
| U07 | Nối web phía khách (cờ `refunds`) | 1 | 1 | 2 / 2 |
| U08 | Nối web Seller › Trả hàng (cờ `seller-refunds`) | 1 | 1 | 2 / 2 |
| U09 | Nối web Admin › Trả hàng & Hoàn tiền (cờ `admin-disputes`) | 2 | 1 | 3 / 3 |
| U10 | Kiểm thử & chạy thật | 3 | 1 | 3 / 4 |
| U11 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 9 / 9 |
| **Tổng** | | **47** | **14** | **60 / 61** |

## U00 — Chuẩn bị

- [x] **U00.01** Chạy `git config user.name` / `user.email`; kiểm C3, C4, C5, C6 đã merge (`EscrowFacade`, `ShipmentFacade.createReturn`, `CancellationRefunds`, `actions` `REQUEST_RETURN` / `VIEW_RETURN`, `CoinLedgerService` hoàn theo tham chiếu).
- [x] **U00.02** Chốt D1–D25 vào progress.
- [x] **U00.03** Tạo nhánh `feature/c8-refund-requests` từ `develop`.
- [x] **U00.04** Đọc bảng đồng bộ ENTITY 8.1 + ví dụ số + `Order.ALLOWED` (đối chiếu plan bảng 3.1), CHECK `refund_requests.status`, `resolution_mode`, `payment_refunds.status`; quyền `HANDLE_DISPUTE` (CS Specialist) có trong preset nào; `AesGcmCipher` (KYC) để mã hóa TK nhận hoàn.
- [x] **U00.05** Tài liệu API refund VNPay sandbox (thứ tự trường băm, `vnp_RequestId`, mã phản hồi, hoàn một phần giao dịch nhiều đơn)
- [x] **U00.06** Đọc màn mock: Chi tiết đơn → "Yêu cầu Trả hàng / Hoàn tiền" (chọn món, lý do, tải ảnh / video, TK nhận hoàn), Tài khoản › Trả hàng, Seller › Trả hàng (4 phương án + hạn), Admin › Trả hàng & Hoàn tiền (bằng chứng hai bên, phán quyết, trạng thái hoàn Gateway, phong tỏa).
- [x] **U00.07** Chọn số migration còn trống trên `develop` (`V31` đã là C4) — sửa `V<n>` trong plan / progress / ENTITY / README 2026-11-28 mục 5.

## U01 — Tài liệu trước

- [x] **U01.01** ENTITY 8.1 (bảng đồng bộ cập nhật D5, D8, D12, D14, D17, D23; cột D9), 8.2 (công thức D3), 8.3 (`uploaded_by_role` D4), 5.2 (`Order.recordCodCollected`), 6.3 (`status_before_freeze` D13), 6.7 (`CARRIER_CLAIM_RECEIVABLE`), Phụ lục A (3 `AuditAction`, `RefundReasonCode`), Phụ lục E.
- [x] **U01.02** API_SPEC
- [x] **U01.03** Usecase.md
- [x] **U01.C1** 🔖 COMMIT `docs(support): specify return requests, seller handling, disputes and refund execution` · hash: `4a79a8a`

## U02 — Migration, đồng bộ trạng thái & cầu nối C3 / C4 / C5

- [x] **U02.01** `V<n>__c8_refund_dispute.sql` (D9, D4 `uploaded_by_role`, D13, 3 `AuditAction`).
- [x] **U02.02** `RefundAmounts` (D3, N2) + `RefundStateSync` (bảng 3.1) — thêm phương thức vào `EscrowFacade` (C3) và `OrderLifecycleService` (C5)
- [x] **U02.03** `ErrorCode`, `AuditAction`, `UploadPurpose.REFUND_EVIDENCE`, `RefundReasonCode`, `RefundStatus.OPEN`.
- [x] **U02.04** Test (`RefundAmountsTest`, `RefundStateSyncTest`, `OpenRefundStatusesTest`)
- [x] **U02.05** Cầu nối D23 (`fundCod`, `codRemitted`, `Order.recordCodCollected`) + D24 (tự hoàn tất `PARTIALLY_REFUNDED`) + `CodRemittanceDuringReturnIT`, `PartialRefundAutoCompleteIT`; chạy lại IT C3 / C4 / C5
- [x] **U02.C1** 🔖 COMMIT `feat(db): add refund account snapshot, refund codes and escrow freeze memory` · hash: `8c882ff`
- [x] **U02.C2** 🔖 COMMIT `feat(support): keep refund, order and escrow states in sync` · hash: `5864730` (thao tác ký quỹ; đồng bộ trạng thái nằm ở `RefundWorkflow` — `d9be874`
- [x] **U02.C3** 🔖 COMMIT `feat(order): keep cod remittance and auto-complete working during returns` · hash: `b7c8244`

## U03 — Khách tạo yêu cầu (UC-SUP-01)

- [x] **U03.01** `RefundRequestService.create` (D1–D5, D9) + `MeRefundController` `POST /me/refund-requests` 🔁, `GET` danh sách / chi tiết (D19).
- [x] **U03.02** `…/evidence` (D16), `…/escalate`, `…/accept-rejection` (D15).
- [x] **U03.03** `RefundEvidenceViewer` (N6)
- [x] **U03.04** Test
- [x] **U03.C1** 🔖 COMMIT `feat(support): let buyers open return and refund requests with evidence` · hash: `d9be874` (gộp U03 + U04 + U05.C2 — `support/refund` một commit vì các lớp phụ thuộc nhau`

## U04 — Shop xử lý & hạn chót (UC-SUP-02)

- [x] **U04.01** `SellerRefundService` + `SellerRefundController` (D6, D4 bằng chứng của shop).
- [x] **U04.02** Vận đơn chiều về + `ReturnShipmentListener` (D7).
- [x] **U04.03** `RefundDeadlineJob` (D8, N5).
- [x] **U04.04** Thông báo + sự kiện `support/refund/event` (D20).
- [x] **U04.05** Test
- [x] **U04.C1** 🔖 COMMIT `feat(support): let sellers handle return requests with deadlines and return shipments` · hash: `d9be874`

## U05 — Thực hiện hoàn tiền (UC-SUP-04) — nhánh `feature/c8-refund-execution`

- [x] **U05.01** `VnpayRefundSignature` + `VnpayRefundClient` (D10; `stub` / `http`).
- [x] **U05.02** `RefundExecutionService.execute` (N4, D10, D11) + D12 trong một transaction (tồn, Điểm, sổ cái, audit, D24).
- [x] **U05.03** `RefundTransferMatcher implements BankTransferMatcher` (D11); `AdminRefundController` (`sync`, `retry` 🔁, `mark-transferred`).
- [x] **U05.04** `SupportCancellationRefunds` (D17 — nhánh rút gọn, gọi cổng sau commit) thay bản mặc định của C5.
- [x] **U05.05** Test
- [x] **U05.C1** 🔖 COMMIT `feat(payment): refund vnpay transactions through the refund api` · hash: `2624461`
- [x] **U05.C2** 🔖 COMMIT `feat(support): execute approved refunds and confirm manual transfers through sepay` · hash: `d9be874`

## U06 — Sàn phân xử (UC-SUP-03) — nhánh `feature/c8-disputes`

- [x] **U06.01** `DisputeService` + `AdminDisputeController` (D14)
- [x] **U06.02** `EscrowFreezeService` (D13)
- [x] **U06.03** Test
- [x] **U06.C1** 🔖 COMMIT `feat(support): let staff arbitrate disputes and freeze escrows` · hash: `fdb64e6`

## U07 — Nối web phía khách (cờ `refunds`)

- [x] **U07.01** `refund.api.ts` (5 hàm + danh sách / chi tiết) — nút theo `actions` `REQUEST_RETURN` / `VIEW_RETURN`
- [x] **U07.C1** 🔖 COMMIT `feat(web): connect buyer return and refund requests to the real api` · hash: `a8c6b44` (gộp 3 cờ web — i18n / mã lỗi dùng chung`

## U08 — Nối web Seller › Trả hàng (cờ `seller-refunds`)

- [x] **U08.01** `seller-orders/refund.api.ts` (`listSellerRefunds`, `actOnRefund` + bằng chứng của shop)
- [x] **U08.C1** 🔖 COMMIT `feat(seller-ui): connect seller return handling to the real api` · hash: `a8c6b44`

## U09 — Nối web Admin › Trả hàng & Hoàn tiền (cờ `admin-disputes`)

- [x] **U09.01** `admin-disputes/dispute.api.ts` (9 hàm)
- [x] **U09.02** vi / en + `error-codes.ts` cho U07–U09; test mapper; kiểm 9 theme, 360 px; `npm run verify`.
- [x] **U09.C1** 🔖 COMMIT `feat(admin-ui): connect dispute arbitration and refund operations to the real api` · hash: `a8c6b44`

## U10 — Kiểm thử & chạy thật

- [x] **U10.01** `docs/api-tests/refunds.http`
- [x] **U10.02** `docs/kiem-thu/kich-ban-2026-12-04-c8.md`
- [ ] **U10.03** Chạy thật
- [x] **U10.C1** 🔖 COMMIT `docs(support): add refund api tests and real-run scenarios` · hash: `ad05317`

## U11 — Hoàn thiện use case & tick tiến độ

- [x] **U11.01** OpenAPI
- [x] **U11.02** `docs/web-backend-handoff.md`
- [x] **U11.03** Usecase.md
- [x] **U11.04** `CHECKLIST_TIEN_DO_UC.md`
- [x] **U11.05** `BAO_CAO_UC_DOC_LAP.md`
- [x] **U11.06** `Quản Lý UseCase.xlsx`
- [x] **U11.07** README 2026-11-28 (mục 5, mục 7)
- [x] **U11.C1** 🔖 COMMIT `docs(support): record returns, disputes and refunds as implemented` · hash: `commit ghi nhận tiến độ này`
- [x] **U11.08** Mở 3 PR xếp chồng vào `develop` (`c8-refund-requests` → `c8-refund-execution` → `c8-disputes`).

## Ghi chú

| Task | Ghi chú |
|---|---|
| (rà soát 2026-12-04) | Đối chiếu với code nhánh `feature/c4-seller-orders` (đã có C3, C5, C6, C4). Lỗi tìm được và cách sửa đã ghi vào plan: mục 0.2, D23–D25, bảng 3.1, *Lịch sử sửa*. Số migration `V32` cũ không còn chắc chắn — chọn lại ở U00.07 |
| U00.01 | `git config user.name` = `qu2nishere`; `develop` @ `5e177eb` đã có C3, C4 (PR #136), C5, C6. Docker 28.5, JDK 21 |
| U00.05 | API VNPay `merchant_webapi/api/transaction` (JSON POST): `refund` băm `vnp_RequestId|vnp_Version|vnp_Command|vnp_TmnCode|vnp_TransactionType|vnp_TxnRef|vnp_Amount|vnp_TransactionNo|vnp_TransactionDate|vnp_CreateBy|vnp_CreateDate|vnp_IpAddr|vnp_OrderInfo` (HMAC-SHA512); `02` toàn phần / `03` một phần (theo giao dịch — phiên nhiều đơn hoàn một đơn là `03`); `vnp_TransactionDate` = `vnp_PayDate` lấy từ JSON IPN đã lưu; thành công `vnp_ResponseCode = 00`; `querydr` coi hoàn xong khi `vnp_TransactionType ∈ {02,03}` và `vnp_TransactionStatus = 00` (`05 / 06` = đang xử lý). **Chưa kiểm với sandbox thật** (máy chưa có khóa) — `VnpayRefundSignatureTest` chỉ kiểm thứ tự trường + HMAC |
| U00.07 | Migration còn trống trên `develop`: `V32` (V28 C3, V29 C5, V30 C6, V31 C4). C7 cũng đăng ký `V31` → khi làm C7 phải dời số |
| U02.02 | Ranh giới module: support không chạm `order..domain` / `payment..domain` → `OrderReturnService.Actor` thay `CancelledBy`, `EscrowFacade.OnlineChannel` thay `LedgerAccount`. Phương thức đơn đặt ở lớp mới `OrderReturnService` (không đổi constructor `OrderLifecycleService` — unit test C5 dựng tay). Payment không import support: hoàn xong phát `PaymentRefundSucceededEvent` đồng bộ, support ghi nhận D12 trong cùng transaction |
| U02.04 | `RefundStateSyncTest` (unit theo bảng 3.1) thay bằng các IT đi đúng từng dòng bảng (`SellerRefundIT`, `ReturnShipmentIT`, `RefundDeadlineJobIT`, `DisputeResolveIT`, `CancellationRefundIT`, `CodRemittanceDuringReturnIT`, `PartialRefundIT`) — kiểm trên CSDL thật thay vì mock 3 module |
| U05.04 | Sửa kỳ vọng 2 test cũ khẳng định bản mặc định "báo Staff hoàn tay": `BuyerCancelOrderIT.paidOnlineOrderIsCancelledAndHandedToRefund` (C5), `SellerOrderFlowIT.rejectingPaidOnline…` (C4) → nay ký quỹ `REFUNDED`, có yêu cầu hệ thống `REFUNDED`. `BuyerOrderTestSupport.One` đổi `protected → public` để test C8 dựng được |
| U08.01 | API shop gửi bằng chứng (`POST /seller/refund-requests/{id}/evidence`) có ở backend + `.http`; giao diện Seller chưa có nút tải bằng chứng (prototype không có) — làm khi cần |
| U09.01 | Admin: `disputeActions` đổi theo D14 (Mở lại chỉ khi phán quyết có lợi cho khách chưa hoàn; `DENY` không mở lại) — sửa `dispute.rules.test.ts`; nhãn "Chờ đối soát tiền COD", lý do lỗi VNPay; Seller thêm trạng thái `APPROVED / REJECTED / RETURN_FAILED` |
| U09.02 | `npm run verify` xanh (lint, astro check, vitest, build, i18n 3587 khóa). Kiểm 9 theme + 360 px gộp vào chạy thật U10.03 |
| U10.03 | **Chưa làm** — theo CLAUDE.md cột *Chạy* chỉ tick khi người dùng tự thao tác trên hệ thống thật; kịch bản 24 ca ở `docs/kiem-thu/kich-ban-2026-12-04-c8.md` |
| Cổng | `./mvnw verify` (offline) xanh: 611 IT + unit, 0 lỗi (1 bỏ qua có sẵn), gồm `ModuleBoundaryTest`, `SchemaValidationIT`, `SeedDataIT`; 12 IT + 3 unit mới của C8 |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan + progress (45 task, 13 commit, 22 quyết định chờ chốt) | nhánh `feature/plan-c3-c11` |
| 2026-12-04 | Rà soát đồng bộ với C3 / C4 / C5 / C6, chuyển plan + progress sang `plan/2026-12-04/server-spring/`; thêm D23–D25, U00.07, U02.05, U02.C3 (47 task, 14 commit, 25 quyết định) | chưa commit |
| 2026-12-04 | Thực hiện U00–U11 (trừ chạy thật, commit, PR): `V32`, support (refund + dispute), payment/refund, cầu nối order / payment (D23, D24), web 3 cờ, tài liệu (ENTITY, API_SPEC 1.14, Usecase, checklist, báo cáo, Excel, handoff, `.http`, kịch bản). `./mvnw verify` + `npm run verify` xanh | `feature/c8-refund-requests` (chưa commit) |
| 2026-12-04 | Commit 11 commit: `37f16db` plan · `4a79a8a` tài liệu chuẩn · `8c882ff` V32 · `5864730` ký quỹ · `b7c8244` order · `2624461` VNPay refund · `d9be874` support/refund · `fdb64e6` support/dispute · `a8c6b44` web · `ad05317` `.http` + kịch bản · commit ghi nhận này. Chưa push | `feature/c8-refund-requests` |
| 2026-12-05 | Đồng bộ checklist / báo cáo UC (`93efdcf`), push nhánh, mở PR #137 vào `develop` (U11.08 — một PR, 12 commit; PR > 400 dòng đã ghi rõ trong mô tả) | PR #137 |
