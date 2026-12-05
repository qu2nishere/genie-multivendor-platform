# PLAN — Chuỗi C8 Trả hàng & hoàn tiền (UC-SUP-01 · UC-SUP-02 · UC-SUP-03 · UC-SUP-04)

| | |
|---|---|
| **Ngày lập** | 2026-11-28 (bộ plan nhóm C — [README 2026-11-28](../../2026-11-28/README.md)) · **sửa & chuyển sang thư mục 2026-12-04** (rà soát đồng bộ với code C3 / C4 / C5 / C6 — xem *Lịch sử sửa* cuối file) |
| **Thể loại** | server-spring (module `support` feature `refund` (+ `dispute` mới); hoàn tiền cổng ở `payment/vnpay`, khớp chuyển khoản ở `payment/sepay`; sửa nhỏ ở `order/order` + `payment/escrow` để luồng COD / tự hoàn tất không vỡ khi có trả hàng) + nối `web/` (feature `refunds`, `seller-orders` phần trả hàng, `admin-disputes`) |
| **Use case** | Tạo yêu cầu Trả hàng / Hoàn tiền (UC-SUP-01) · Người bán tiếp nhận và xử lý yêu cầu trả hàng (UC-SUP-02) · Nhân viên sàn phân xử tranh chấp khiếu nại (UC-SUP-03) · Thực hiện hoàn tiền — VNPay / VietQR / COD (UC-SUP-04) |
| **Tài liệu chuẩn** | UC phân hệ 09 (UC-SUP-01 dòng 2336, 02 dòng 2371, 03 dòng 2400, 04 dòng 2427) · API 7.5–7.8, 10.4, 11.4, 12.2 (hạn phản hồi 15 phút), 15 (`GNE-SUP-*`, `GNE-PAY-4093`) · ENTITY 8.1 `RefundRequest` (**bảng đồng bộ RefundRequest ↔ Order ↔ EscrowLedger**, ví dụ số), 8.2, 8.3, 5.2 `Order` (bảng `ALLOWED`), 6.2 `PaymentRefund`, 6.3 `EscrowLedger`, 7.1 `ShipmentTracking.forReturn` · TS 14 (hoàn một phần nhiều lần) — xem [README 2026-11-28](../../2026-11-28/README.md) |
| **Theo dõi tiến độ** | [progress_tra_hang_hoan_tien_c8.md](progress_tra_hang_hoan_tien_c8.md) — cùng mã task `Uxx.yy` |
| **Phụ trách** | Người làm plan — lấy theo **`git config user.name`** trên máy thực hiện (ghi vào progress ở U00.01); không ghi tên cố định |
| **Người commit** | danh tính git đã cấu hình trên máy đó — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Phụ thuộc** | **C3** (`EscrowFacade`, `LedgerPoster`, `WalletPoster`, `PaymentTransaction.recordRefund / refundableAmount`, `bank_transactions` + `SepayWebhookService` gọi danh sách `BankTransferMatcher`, `ContentCodeParser.REFUND = "TRRF"`), **C4** (`ShipmentFacade.createReturn(refundRequestId, Parcel, carrier)`, `ShipmentStatusChangedEvent` có `direction` + `refundRequestId`, `OrderLifecycleService`, `EscrowFacade.fundCod`, `OrderLifecycleService.codRemitted`), **C5** (`plan/2026-11-30/c5.md`: cổng `CancellationRefunds.refund(orderId, orderCode, reasonCode)`, `OrderActions` trả `REQUEST_RETURN` / `VIEW_RETURN`, tự hoàn tất `autoComplete` / `completeAfterRemittance`, `OrderReadFacts.OPEN_REFUND_STATUSES`), **C6** (hoàn Điểm theo tham chiếu `CoinLedgerService`, `PromotionCompensation.onOrderCancelled` đã hoàn voucher / Điểm khi hủy). **C11** nghe sự kiện của C8 (J07) |
| **Mục tiêu** | 4 use case ⬜ → ✅. Khách gửi yêu cầu có bằng chứng, ký quỹ bị phong tỏa; shop có 48 giờ (tự đồng ý khi im lặng); sàn phân xử; hoàn tiền VNPay tự động / VietQR + COD chuyển khoản tay có SePay xác nhận; khách + shop + sàn luôn bằng tiền gốc của đơn; **mọi nhánh đều kết thúc ở trạng thái đơn / ký quỹ mà job của C3 / C5 xử lý tiếp được (không kẹt tiền shop)** |

---

## 0. Hiện trạng đã khảo sát

### 0.1 Bảng / module (khảo sát gốc `develop` @ `1b66eae`, 2026-11-28)

| Phần | Đã có | Còn thiếu |
|---|---|---|
| **Bảng / entity** (`V8__refund.sql`) | `refund_requests` (`order_id`, `requested_by_user_id`, `refund_amount`, `reason`, `request_type`, `resolution_mode`, `status`, `resolved_by_staff_id`, `resolution_note`, `requested_at`, `shop_response_due_at`, `evidence_requested_at`, `evidence_request_note`, `resolved_at`, `shop_rejected_at`, `return_due_at`, `return_shipped_at`, `return_received_at`); `refund_request_items` (`order_item_id`, `quantity`, `item_refund_amount`); `refund_evidences` (`media_url`, `media_type`, `display_order`, `submission_round`); `payment_refunds` (`payment_transaction_id`, `refund_request_id`, `gateway_refund_id`, `amount`, `status`). `RefundRequest` có đủ phương thức máy trạng thái (`approve`, `approveByShop`, `autoApproveIfShopSilent`, `closeIfCustomerSilent`, `closeIfEvidenceNotProvided`, `confirmReturnReceived`, `escalateToDispute`, `failReturnIfOverdue`, `markRefunded`, `markReturnShipped`, `reject`, `requestMoreEvidence`, `shopReject`, `submitAdditionalEvidence`); `EscrowLedger.dispute / freeze / releaseDisputeHold / applyPartialRefund / markRefunded`; `Order.requestReturn / approveReturn / rejectReturn / markRefunded / complete`; `PaymentRefund.markSuccess / markFailed` | ⚠ Không lưu **tài khoản nhận hoàn** của khách (VietQR / COD) → cột snapshot (D9); không có mã chuyển khoản `TRRF{id}` riêng (D9); ký quỹ không nhớ trạng thái trước khi phong tỏa (D13). Toàn bộ service / API / job |
| **Module** | `support/refund/domain` chỉ có entity + repo | `support → order, payment, shipping, notification, promotion` (cạnh mới — README mục 3, đã ghi) |
| **Upload** | `UploadPurpose` chưa có bằng chứng | `REFUND_EVIDENCE` (bucket **riêng tư** `refund-evidence`, ảnh ≤ 10 MB, video ≤ 100 MB — D4) |
| **Mã lỗi** | `GNE-PAY-4093` (C3 đã thêm) | `GNE-SUP-4091`, `4092`, `4221` (API 15); **mới** `GNE-SUP-4093` (yêu cầu không ở bước cho phép thao tác), `GNE-SUP-4222` (số lượng / số tiền trả vượt phần đã mua) |
| **Web** | `refunds/refund.api.ts` (`listBanks`, `createRefund`, `addEvidence`, `escalateRefund`, `acceptRejection`), `seller-orders/refund.api.ts` (`listSellerRefunds`, `actOnRefund`), `admin-disputes/dispute.api.ts` (`listDisputes`, `resolveDispute`, `confirmReturnReceived`, `reopenDispute`, `freezeEscrow`, `unfreezeEscrow`, `syncRefund`, `retryRefund`, `markRefundTransferred`) — mock | Nối theo cờ (D21) |

### 0.2 Rà soát lại trên code C3 + C5 + C6 + C4 (nhánh `feature/c4-seller-orders`, 2026-12-04)

| Điểm C8 dựa vào | Code thật | Ảnh hưởng tới plan |
|---|---|---|
| Migration | `V28` C3 · `V29` C5 · `V30` C6 · **`V31` C4** (C4 đã dời `V29 → V31` khi gộp `develop`) — C7 cũng đăng ký `V31` | Số của C8 **không còn là `V32` chắc chắn** — chọn ở U00.07 (README mục 4) |
| `EscrowFacade` (C3) | có `openCod`, `holdOnline`, `fundCod`, `closeUncollected`, `scheduleRelease`, `releaseNow`, `closeUnfunded`, `statusOf`; **chưa có** `dispute`, `releaseDisputeHold`, `refundFull`, `refundPartial`, `freeze`, `unfreeze` | C8 thêm (U02.02) |
| `EscrowFacade.fundCod` | ném `IllegalStateException` nếu ký quỹ không `PENDING_FUNDING` | Đơn COD chưa đối soát có yêu cầu trả hàng (ký quỹ `DISPUTED`) **làm hỏng cả lượt đối soát COD** của C4 → D23 |
| `OrderLifecycleService.codRemitted` (C4) | chỉ nhận đơn COD `DELIVERED`, sai → `invalidStep()` | Cùng lỗi trên với đơn `RETURN_REQUESTED` / `RETURN_APPROVED` → D23 |
| `Order.ALLOWED` | `RETURN_REQUESTED → RETURN_APPROVED / RETURN_REJECTED`; `RETURN_APPROVED → REFUNDED / PARTIALLY_REFUNDED / COMPLETED`; `PARTIALLY_REFUNDED → RETURN_REQUESTED / COMPLETED`; `RETURN_REJECTED → COMPLETED`; `RETURNED_TO_VENDOR → REFUNDED`; **`CANCELLED*` / `COMPLETED` / `REFUNDED` là trạng thái cuối** | Mọi D phải đi đúng bảng này (N8). Hoàn tiền cho đơn đã hủy **không** đổi trạng thái đơn (D17) |
| Giải ngân | `EscrowReleaseJob` chỉ chọn ký quỹ `HELD` + `release_eligible_at ≤ now` + đơn **`COMPLETED`**; `autoComplete` / `findIdsDueForAutoComplete` chỉ nhận đơn `DELIVERED` (online) / `PAID` (COD) | Đơn `PARTIALLY_REFUNDED` không bao giờ `COMPLETED` → **ký quỹ kẹt mãi** → D24 |
| Yêu cầu đang mở | `OrderReadFacts.OPEN_REFUND_STATUSES` + chuỗi lặp trong `OrderRepository.findIdsDueForAutoComplete` = `REQUESTED, AWAITING_EVIDENCE, SHOP_REJECTED, DISPUTED, AWAITING_RETURN_SHIPMENT, APPROVED` | C8 không đổi danh sách; thêm test giữ đồng bộ với `RefundStatus` (D25) |
| Cờ trên đơn (C5) | `actions` gồm `REQUEST_RETURN` (giao ≤ 7 ngày, chưa có yêu cầu mở) / `VIEW_RETURN` — **không** có trường `can_request_return` | Web đọc `actions` (D21, U07) |
| Vận đơn chiều về (C4) | `ShipmentFacade.createReturn(long refundRequestId, Parcel parcel, String carrier)` — idempotent theo yêu cầu, mã `<mã đơn>-R<id>`; `ShipmentStatusChangedEvent(shipmentId, orderId, direction, refundRequestId, trackingCode, status, occurredAt)` phát **đồng bộ** | D7 dùng đúng chữ ký; listener của support lọc `direction = RETURN` |
| SePay | Không có class `BankTransferRouter`: `SepayWebhookService` nhận `List<BankTransferMatcher>`; `ContentCodeParser` đã tách `TRRF\d+` trước `TR\d+` | `RefundTransferMatcher implements BankTransferMatcher` (D11) |
| Sổ cái | `LedgerAccount.CUSTOMER_REFUND_PAYABLE` đã có (C3 chừa cho C8); chưa có `CARRIER_CLAIM_RECEIVABLE` | C8 thêm 1 giá trị (D14) |
| Điểm (C6) | `CoinLedgerService` hoàn theo `refundReference` (idempotent, giữ hạn lô gốc); `CoinCheckoutService.refundOrder` hoàn **cả đơn** khi hủy, tham chiếu `…:order:{orderId}`; `PromotionCompensation.onOrderCancelled` đã chạy trong transaction hủy | Hoàn Điểm của C8 dùng tham chiếu riêng theo yêu cầu (D12); nhánh hủy đơn **không** hoàn Điểm lần hai (D17) |
| Một giao dịch nhiều đơn | `EscrowFacade.holdOnline(List<OrderMoney>, …)` — một `PaymentTransaction` (một phiên checkout) trả cho nhiều đơn con | Giới hạn hoàn **theo đơn** là `Order.netPaidAmount()`; `refundableAmount()` của giao dịch chỉ là chặn phụ (N2) |

---

## 1. Nguyên tắc bắt buộc

| # | Nguyên tắc | Nguồn |
|---|---|---|
| N1 | **Ba máy trạng thái đi cùng nhau** — mọi chuyển của `RefundRequest` cập nhật `Order` (qua `OrderLifecycleService` — C4 / C5) và `EscrowLedger` (qua `EscrowFacade` — C3) **trong cùng transaction**, đúng bảng đồng bộ ENTITY 8.1; một lớp `RefundStateSync` duy nhất làm việc này (test theo bảng) | ENTITY 8.1 |
| N2 | **Tiền hoàn ≤ tiền khách đã trả cho đúng các món đó**: `item_refund_amount ≤ (line_total − prorated_discount) × qty_trả / qty_mua`; tổng mọi lần hoàn của **đơn** ≤ `Order.netPaidAmount()` (cả COD lẫn online); với VNPay thêm chặn phụ `PaymentTransaction.refundableAmount()` (một giao dịch có thể trả cho nhiều đơn con cùng phiên); khách + shop + sàn = tiền gốc | UC-SUP-01, 04 ràng buộc; TS 14 |
| N3 | Một đơn có **tối đa một** yêu cầu đang mở; trả tiếp món khác chỉ khi yêu cầu trước đã đóng (`PARTIALLY_REFUNDED` cho phép tạo mới) | API 15 `GNE-SUP-4092` |
| N4 | Gọi cổng hoàn tiền **ngoài** transaction dài: tạo `PaymentRefund PENDING` (tx 1) → gọi VNPay **sau commit** → ghi kết quả + đổi trạng thái (tx 2); lỗi → `FAILED`, **không** giải ngân cho shop khi chưa hoàn xong. Áp dụng cả khi được gọi từ transaction hủy đơn (D17) | UC-SUP-04 1a |
| N5 | Cron hạn chót `FOR UPDATE SKIP LOCKED`, mỗi yêu cầu một transaction, gọi đúng phương thức entity | LLD 10 |
| N6 | Bằng chứng ở bucket **riêng tư**; xem qua URL ký tạm 10 phút, chỉ khách đó, shop của đơn, nhân viên có quyền | LUU_TRU; TS 9 |
| N7 | Sổ cái mọi lần hoàn qua `LedgerPoster` (C3); support không tự `INSERT financial_ledger`, không tự sửa `vendor_wallets` | README mục 4 |
| N8 | **Mọi đổi trạng thái đơn theo đúng `Order.ALLOWED`** — C8 không thêm cạnh mới vào bảng; phương thức mới cần cho C8 được thêm vào `OrderLifecycleService` (module `order`, ghi `recordTransition`), support chỉ gọi các phương thức đó. Bảng tóm tắt ở mục 3.1 | ENTITY 5.2, 8.1; README mục 4 |
| N9 | **Không nhánh nào để tiền shop kẹt**: kết thúc yêu cầu → đơn về `COMPLETED` (ký quỹ `HELD`, job C3 giải ngân) hoặc `REFUNDED` (ký quỹ `REFUNDED`); `PARTIALLY_REFUNDED` được tự hoàn tất (D24) | ENTITY 8.1 |

---

## 2. Quyết định cần chốt trước khi làm

| # | Vấn đề | Căn cứ | Đề xuất | Chốt |
|---|---|---|---|---|
| D1 | **Điều kiện tạo yêu cầu** | UC-SUP-01 tiền điều kiện; API 7.5; `Order.requestReturn` | Đơn của người gọi, `delivered_at` có, `status ∈ {DELIVERED (online hoặc COD chưa đối soát), PAID (COD đã đối soát), PARTIALLY_REFUNDED}`, `now < delivered_at + 7 ngày` (dùng lại `OrderActions.RETURN_WINDOW` / `returnWindowOpen` — không tạo tham số thứ hai), không có yêu cầu mở (N3) → ngược lại `409 GNE-SUP-4092`. Đơn `COMPLETED` (đã xác nhận / tự hoàn tất) **không** tạo được — khớp C5 (`REQUEST_RETURN` không trả cho đơn `COMPLETED`) | ☐ |
| D2 | **Đầu vào** (API 7.5 🔁) | UC-SUP-01 b2–5 | `{order_id, request_type ∈ REFUND_ONLY, RETURN_AND_REFUND, items:[{order_item_id, quantity}], reason_code ∈ DAMAGED_IN_TRANSIT, WRONG_ITEM, COUNTERFEIT, MISSING_PARTS, NOT_RECEIVED, note ≤ 500, evidence_keys:[…], refund_account?: {bank_code, account_number, account_name}}`; Idempotency-Key bắt buộc. Bằng chứng **≥ 1 ảnh + ≥ 1 video** (`422 GNE-SUP-4221`) — trừ `NOT_RECEIVED` (chỉ cần ghi chú). `refund_account` bắt buộc khi đơn VietQR / COD (D9). `ORDER_CANCELLED` / `DELIVERY_FAILED_RETURNED` chỉ dùng cho yêu cầu hệ thống (D17), khách gửi → 422 | ☐ |
| D3 | **Số tiền từng món** | UC-SUP-01 b7; N2 | `item_refund_amount = round_down((line_total − prorated_discount) × q / quantity_mua)`; phần ship: **không** hoàn phí ship trừ khi trả **toàn bộ** đơn với lý do lỗi shop / vận chuyển (`DAMAGED_IN_TRANSIT`, `WRONG_ITEM`, `COUNTERFEIT`, `MISSING_PARTS`, `NOT_RECEIVED`) → cộng `shipping_fee − shipping_discount_amount`; số lượng vượt phần còn lại (trừ phần đã hoàn trước) → `422 GNE-SUP-4222`; tổng vượt `Order.netPaidAmount()` → `422 GNE-SUP-4222`. Kèm `refundCommission` = Σ `OrderItem.commissionAmount × q / quantity_mua` (đầu vào của `applyPartialRefund`). Ghi công thức vào ENTITY 8.2 | ☐ |
| D4 | **Bằng chứng** | UC-SUP-01 b5; N6 | `UploadPurpose.REFUND_EVIDENCE` (riêng tư, `image/jpeg|png|webp ≤ 10 MB`, `video/mp4|webm ≤ 100 MB`); `refund_evidences.submission_round` 1 (lúc tạo), 2 (bổ sung); shop gửi bằng chứng khi phân xử (UC-SUP-03 b2) → **thêm** `POST /seller/refund-requests/{id}/evidence` (round 1 của shop — cột `uploaded_by_role` mới: `CUSTOMER`, `VENDOR`) — bổ sung vào API 10.4 | ☐ |
| D5 | **Khi tạo** (UC-SUP-01 b7) | ENTITY 8.1 dòng 1 | Một transaction: `RefundRequest REQUESTED`, `shop_response_due_at = now + 48h`, items, evidences; `Order.requestReturn()` → `RETURN_REQUESTED`; `EscrowFacade.dispute(orderId)` → `DISPUTED` **từ cả `HELD` lẫn `PENDING_FUNDING`** (đúng ENTITY 8.1 và `EscrowLedger.dispute()` — bỏ đề xuất cũ "giữ `PENDING_FUNDING`"); đơn COD chưa đối soát vẫn đối soát được nhờ D23; thông báo shop "Yêu cầu trả hàng mới — hạn 48 giờ" + sự kiện `RefundRequestOpenedEvent` (D20) | ☐ |
| D6 | **Shop xử lý** (API 10.4) | UC-SUP-02 b3; ENTITY 8.1 | `GET /seller/refund-requests?status&page&size` + chi tiết (bằng chứng URL ký); `POST …/request-evidence {message}` (một lần — `409 GNE-SUP-4091`; đồng hồ shop dừng, khách có 48 giờ; đơn **giữ** `RETURN_REQUESTED`); `POST …/approve {resolution: APPROVE_REFUND_ONLY | APPROVE_WITH_RETURN}` (`WITH_RETURN` chỉ khi khách chọn `RETURN_AND_REFUND`) → đơn `approveReturn()` → `RETURN_APPROVED`, ký quỹ giữ `DISPUTED`; `POST …/reject {reason}` → `SHOP_REJECTED`, `shop_rejected_at`, **đơn giữ `RETURN_REQUESTED`** (không gọi `rejectReturn()` — nếu không, khách khiếu nại thắng sẽ không còn đường `RETURN_REJECTED → RETURN_APPROVED`); `POST …/escalate` (shop nhờ sàn) → `DISPUTED`; `POST …/confirm-return-received` (hàng về kho — khi webhook không về). Sai bước → `409 GNE-SUP-4093` | ☐ |
| D7 | **Vận đơn chiều về** | UC-SUP-02 phương án 2; C4 | `approve(WITH_RETURN)` → `AWAITING_RETURN_SHIPMENT`, `return_due_at = now + 7 ngày`, `ShipmentFacade.createReturn(refundRequestId, Parcel(người gửi = địa chỉ giao của đơn, người nhận = kho shop, không COD, mã = mã đơn), carrier của vận đơn chiều đi)` — gọi lại cho cùng yêu cầu trả vận đơn cũ; lỗi hãng → vẫn chuyển trạng thái, báo Staff tạo tay (không chặn quyết định của shop). `ReturnShipmentListener` (support, `@EventListener` đồng bộ trên `ShipmentStatusChangedEvent` với `direction = RETURN` và `refundRequestId != null`): `PICKED_UP` → `markReturnShipped()`; `DELIVERED` → `confirmReturnReceived()` → `APPROVED` → hoàn tiền (D10 / D11 sau commit). Đơn giữ `RETURN_APPROVED` suốt chặng này | ☐ |
| D8 | **Hạn chót** (cron 15 phút) | UC-SUP-01, 02; API 12.2; ENTITY 8.1 | `RefundDeadlineJob`: `REQUESTED` quá `shop_response_due_at` → `autoApproveIfShopSilent()` (theo phương án khách chọn; `RETURN_AND_REFUND` → tạo vận đơn chiều về như D7; đơn → `RETURN_APPROVED`); `AWAITING_EVIDENCE` quá `evidence_requested_at + 48h` → `closeIfEvidenceNotProvided()` → `REJECTED`; `SHOP_REJECTED` quá `shop_rejected_at + 48h` → `closeIfCustomerSilent()` → `REJECTED`; `AWAITING_RETURN_SHIPMENT` quá `return_due_at` chưa gửi → `failReturnIfOverdue()` → `RETURN_FAILED`. **Đóng không hoàn:** `REJECTED` → đơn `RETURN_REQUESTED → RETURN_REJECTED → COMPLETED`; `RETURN_FAILED` → đơn `RETURN_APPROVED → COMPLETED`; cả hai ký quỹ `releaseDisputeHold()` → `HELD` (hoặc `PENDING_FUNDING` nếu COD chưa nộp) và `EscrowReleaseJob` của C3 giải ngân khi `release_eligible_at` (= giao + 7 ngày) đã qua — **không** gọi `releaseNow`. Phương thức đơn mới: `OrderLifecycleService.closeReturnWithoutRefund(orderId, trigger)` (N8, bảng 3.1). Thông báo hai bên | ☐ |
| D9 | **Tài khoản nhận hoàn & mã chuyển khoản** | UC-SUP-04 b1 (VietQR / COD) | Migration C8: `refund_requests.refund_bank_snapshot_json` (ngân hàng, số TK, tên — **mã hóa** bằng `AesGcmCipher` như giấy tờ KYC, chỉ Staff có quyền xem bản rõ), `refund_code` (`TRRF{id}`, UNIQUE). Kiểm tên chủ TK không bắt buộc khớp tên khách (khách có thể nhờ người thân) — ghi UC | ☐ |
| D10 | **Thực hiện hoàn — VNPay** (UC-SUP-04 b1) | VNPay API refund | `RefundExecutionService.execute(refundRequestId)`: (tx 1) `PaymentRefund PENDING`; gọi `VnpayRefundClient` **sau commit** (`vnp_Command=refund`, `vnp_TransactionType` `02` toàn phần / `03` một phần **theo giao dịch** (giao dịch nhiều đơn → hoàn một đơn là `03`), `vnp_TxnRef` gốc, `vnp_Amount`, `vnp_TransactionNo`, `vnp_TransactionDate`, `vnp_CreateBy`, `vnp_RequestId` duy nhất, chữ ký HMAC-SHA512 theo thứ tự trường của API refund — khác thứ tự lúc thanh toán; `PAYMENT_MODE=stub` → thành công giả lập); (tx 2) thành công → `markSuccess(gateway_refund_id)`, `PaymentTransaction.recordRefund(amount)`, D12; lỗi → `markFailed()`, AdminNotification, yêu cầu giữ `APPROVED`, ký quỹ giữ `DISPUTED`. Admin `POST /admin/refunds/{id}/sync` (hỏi `querydr`), `POST /admin/refunds/{id}/retry` 🔁 | ☐ |
| D11 | **Thực hiện hoàn — VietQR / COD** | UC-SUP-04 b1 | Yêu cầu `APPROVED` → `PaymentRefund` `PENDING` loại thủ công (`payment_transaction_id` = giao dịch gốc nếu VietQR, `NULL` nếu COD), hiện trong Admin "Chờ chuyển khoản thủ công" kèm VietQR tới TK khách, nội dung `TRRF{id}`; `RefundTransferMatcher implements BankTransferMatcher` (đăng ký như `PaymentTransferMatcher` / `CodRemittanceMatcher`): tiền **ra** có `TRRF{id}` + số tiền khớp → D12, `referenceCode` ghi `resolution_note`; lệch → `UNMATCHED` + cảnh báo; `POST /admin/refunds/{id}/mark-transferred {bank_reference?}` xác nhận tay (sau 24 giờ không khớp hoặc khi cần). **COD chưa đối soát** (ký quỹ chưa nhận tiền): sàn chưa cầm tiền của khách nên **chưa hiện lệnh chuyển** — `PaymentRefund` ở trạng thái chờ, Admin thấy nhãn "Chờ đối soát COD"; khi C4 nạp ký quỹ (D23) thì lệnh tự mở. (Bỏ đề xuất cũ "trừ vào lần đối soát COD kế tiếp" — C4 không có bước đó) | ☐ |
| D12 | **Ghi nhận hoàn xong** (một transaction) | UC-SUP-04 b2, b5; N1, N7, N8 | `RefundRequest.markRefunded()`; đơn: `Order.markRefunded(amount)` (từ `RETURN_APPROVED`) → `REFUNDED` (hoàn hết) / `PARTIALLY_REFUNDED`; ký quỹ: hoàn hết → `markRefunded()`; một phần → `applyPartialRefund(refundGross, refundCommission)` + `releaseDisputeHold()` → `HELD` rồi D24; hoàn tồn các món đã trả về (`RETURN_AND_REFUND` sau khi nhận hàng, qua `VariantFacade.restock`); hoàn Điểm theo phần phân bổ của các dòng bị trả bằng `CoinLedgerService` với `refundReference = <debitReference>:refund:{refundRequestId}` (idempotent, không trùng tham chiếu `…:order:{orderId}` của C6) qua phương thức mới `CoinFacade.refundForRefundRequest(...)` — cạnh `support → promotion`; **voucher không trả lại lượt** khi trả hàng (chỉ khi hủy — C6); sổ cái `REFUND` (Nợ `ESCROW_LIABILITY` phần shop + Nợ `COMMISSION_REVENUE` phần hoa hồng đảo + Nợ `MARKETING_EXPENSE` phần sàn đã tài trợ / Có `GATEWAY_CLEARING` hoặc `BANK`); audit `REFUND_PROCESSED`; thông báo + `RefundCompletedEvent` (C11). **Ký quỹ đã `RELEASED`** không thể xảy ra trong luồng MVP (D1 chặn đơn `COMPLETED`; D14 bỏ mở lại sau `SELLER_WINS`) → gặp thì ném lỗi + AdminNotification, Staff xử lý tay (thu hồi `DEBIT_REFUND` qua `WalletPoster` để DATN — D22) | ☐ |
| D13 | **Phong tỏa ký quỹ** (API 11.4) | API 11.4 `freeze` / `unfreeze` | Migration C8: `escrow_ledgers.status_before_freeze`; `POST /admin/escrows/{id}/freeze {reason}` (bắt buộc lý do) → `FROZEN` (không giải ngân, không hoàn, `fundCod` bỏ qua đổi trạng thái); đã `RELEASED` / `REFUNDED` → `409 GNE-PAY-4093`; `unfreeze` → về `status_before_freeze`. Audit **`ESCROW_FROZEN` / `ESCROW_UNFROZEN`** (mới). Quyền `HANDLE_DISPUTE` (`StaffPermissionEnum` đã có) | ☐ |
| D14 | **Phân xử** (API 11.4) | UC-SUP-03 b1–4; ENTITY 8.1 | `GET /admin/disputes?status=OPEN|RESOLVED&page&size` (OPEN = `DISPUTED`; kèm bằng chứng hai bên, lịch sử, vận đơn); `POST /admin/disputes/{id}/resolve {decision, note (bắt buộc), refund_amount?}` — `decision` ∈ `BUYER_REFUND_ONLY` (→ `approve(APPROVE_REFUND_ONLY)`, đơn `RETURN_APPROVED` → hoàn), `BUYER_WITH_RETURN` (→ `AWAITING_RETURN_SHIPMENT` + vận đơn về, đơn `RETURN_APPROVED`), `SELLER_WINS` (→ `reject()` → `REJECTED`, đóng như D8: đơn `COMPLETED`, ký quỹ `HELD`, cảnh báo khách — **phán quyết cuối**), `CARRIER_FAULT` (hoàn khách 100 % do **sàn ứng**: đơn `RETURN_APPROVED → REFUNDED` qua `markRefunded(netPaid)`; ký quỹ `releaseDisputeHold()` → `HELD` rồi **giải ngân ngay** cho shop bằng `EscrowFacade.releaseNow` (đơn `REFUNDED` không bao giờ `COMPLETED` nên `EscrowReleaseJob` không tự chạy) — `releaseNow` cần nhận thêm tham số `trigger` (`CARRIER_FAULT`); sổ cái hoàn: Nợ `CARRIER_CLAIM_RECEIVABLE` (tài khoản mới — thêm vào `LedgerAccount`) / Có `GATEWAY_CLEARING` hoặc `BANK`; không đảo hoa hồng, không trả tồn; sàn tự đòi hãng ngoài hệ thống). Lý do `COUNTERFEIT` + người mua thắng → trả `suggested_actions: [LOCK_PRODUCT]` để web gọi API khóa sản phẩm sẵn có (UC-CAT-11) — **không** thêm cạnh `support → catalog`. `POST …/confirm-return-received`; `POST …/reopen` → `DISPUTED` **chỉ** khi phán quyết là `BUYER_*` / `CARRIER_FAULT` trong 24 giờ và **chưa** có `PaymentRefund SUCCESS` (đơn vẫn `RETURN_APPROVED` nên phán quyết lại vẫn hợp lệ theo `ALLOWED`); `SELLER_WINS` → `409 GNE-SUP-4093` (đơn đã `COMPLETED`, ký quỹ có thể đã giải ngân). Audit **`DISPUTE_RESOLVED`** (mới) + `DisputeResolvedEvent` (C11) | ☐ |
| D15 | **Khách sau khi shop từ chối** (API 7.7, 7.8) | UC-SUP-02 3a | `POST /me/refund-requests/{id}/escalate` (trong 48 giờ từ `shop_rejected_at`, hoặc khi `AWAITING_EVIDENCE` cho là vô lý) → `DISPUTED`, đơn giữ `RETURN_REQUESTED`; `POST …/accept-rejection` → `REJECTED` + đóng như D8 | ☐ |
| D16 | **Bổ sung bằng chứng** (API 7.6) | UC-SUP-01 luồng thay thế | `POST /me/refund-requests/{id}/evidence {evidence_keys}` chỉ khi `AWAITING_EVIDENCE` → `submitAdditionalEvidence()` → `REQUESTED`, `shop_response_due_at = now + 48h`, round 2 | ☐ |
| D17 | **Cài cổng `CancellationRefunds`** (C4 / C5) | UC-ORD-10 b4; UC-LOG-03 hoàn hàng | `SupportCancellationRefunds implements CancellationRefunds` (support; `refund(orderId, orderCode, reasonCode)`) được gọi **trong** transaction hủy / hoàn hàng: chỉ tạo `RefundRequest` hệ thống (`REFUND_ONLY`, `APPROVED`, `requested_by_user_id = customer`, lý do `ORDER_CANCELLED` / `DELIVERY_FAILED_RETURNED`, số tiền = `Order.netPaidAmount()` kể cả ship) + `PaymentRefund PENDING`; gọi VNPay / mở lệnh chuyển khoản **sau commit** (N4). Ghi nhận xong dùng **nhánh rút gọn** của D12: **không** đổi trạng thái đơn khi đơn `CANCELLED*` (trạng thái cuối — chỉ cộng `refundedAmount` / `paymentStatus` qua phương thức đơn mới `OrderLifecycleService.recordCancellationRefund(orderId, amount)`); đơn `RETURNED_TO_VENDOR` → `markRefunded` → `REFUNDED` như bảng `ALLOWED`; **không** hoàn tồn (C5 `ReservationService.returnAll` / C4 đã làm), **không** hoàn Điểm / voucher (C6 `onOrderCancelled` đã làm); ký quỹ `HELD` → `markRefunded()`; sổ cái như D12 nhưng không có dòng hoa hồng đã chốt nếu chưa giải ngân. Thay bản mặc định AdminNotification của C5 | ☐ |
| D18 | **Hoàn chuyển khoản muộn** (C3 D10 `LATE_PAYMENT_REFUND`) | C3 | Admin tạo lệnh hoàn tay từ dòng `bank_transactions` `UNMATCHED` (`POST /admin/bank-transactions/{id}/refund {account}`) → `PaymentRefund` thủ công + `TRRF` — **tùy chọn**, làm nếu kịp (bỏ thì đánh `[-]`, Staff xử lý ngoài hệ thống) | ☐ |
| D19 | **Danh sách của khách** | API 7.5 | `GET /me/refund-requests?page&size` + chi tiết `GET /me/refund-requests/{id}` (dòng thời gian, hạn chót, nút hợp lệ) — nếu API chưa có thì **thêm** vào 7.5 (màn "Trả hàng / Hoàn tiền" của Tài khoản đang dùng). Nút "Xem yêu cầu" ở chi tiết đơn đã có từ C5 (`VIEW_RETURN`) | ☐ |
| D20 | **Thông báo & sự kiện** | UC-SUP-01 b8; UC-SUP-04 b3; C11 J07 | Thông báo trong app — shop: yêu cầu mới (hạn 48 giờ), khách bổ sung / khiếu nại, phán quyết; khách: shop yêu cầu bổ sung / đồng ý / từ chối (hạn 48 giờ khiếu nại), vận đơn chiều về, đã hoàn tiền (`REFUND_PROCESSED`); Staff: hoàn VNPay lỗi, chờ chuyển khoản. **Sự kiện công khai** `support/refund/event/` (chỉ id + giá trị, phát sau commit) cho C11 J07: `RefundRequestOpenedEvent` (→ `REFUND_REQUEST_NEW`), `RefundRequestUpdatedEvent(action ∈ EVIDENCE_REQUESTED, APPROVED, REJECTED)` (→ `REFUND_REQUEST_UPDATE`), `DisputeResolvedEvent` (→ `DISPUTE_RESULT`), `RefundCompletedEvent` (→ `REFUND_COMPLETED`) | ☐ |
| D21 | **Cờ web** | — | `refunds` (khách: tạo, bổ sung, khiếu nại, chấp nhận, danh sách — nút "Trả hàng" theo `actions` chứa `REQUEST_RETURN`, "Xem yêu cầu" theo `VIEW_RETURN` của C5), `seller-refunds` (Seller › Trả hàng), `admin-disputes` (Admin › Trả hàng & Hoàn tiền: phân xử, hoàn tiền, phong tỏa) | ☐ |
| D22 | **Ngoài phạm vi** | — | Bồi thường từ hãng vận chuyển (ngoài hệ thống), gỡ nhãn Chính hãng tự động, thu hồi ví shop khi ký quỹ đã giải ngân (Staff tay — D12), MoMo / ZaloPay | ☐ |
| D23 | **Đối soát COD khi đơn đang trả hàng** (mới — 2026-12-04) | C4 D15–D16; `fundCod`, `codRemitted` | Đơn COD giao xong chưa đối soát mà khách mở yêu cầu: đơn `RETURN_REQUESTED` / `RETURN_APPROVED`, ký quỹ `DISPUTED`. Khi hãng chuyển tiền: (a) `EscrowFacade.fundCod` nhận ký quỹ `PENDING_FUNDING` **hoặc** `DISPUTED` / `FROZEN` chưa nạp (nạp tiền + bút toán như cũ; `EscrowLedger.fund` chỉ đổi sang `HELD` khi đang `PENDING_FUNDING`, nên ký quỹ vẫn `DISPUTED`); (b) `OrderLifecycleService.codRemitted` nhận đơn COD `DELIVERED` (như cũ) **hoặc** đang ở `RETURN_REQUESTED` / `RETURN_APPROVED` / `RETURN_REJECTED` — nhánh sau gọi `Order.recordCodCollected(at)` (phương thức entity mới: `paymentStatus = SUCCESS`, `fundingStatus = FUNDED`, `fundedAt`, **không** đổi `status`; ghi ENTITY 5.2), không phát hoàn tất; (c) nếu có `PaymentRefund` COD đang "chờ đối soát" (D11) → mở lệnh chuyển khoản. Sửa file của C3 / C4 — ghi ở PR | ☐ |
| D24 | **Tự hoàn tất đơn hoàn một phần** (mới — 2026-12-04) | ENTITY 8.1 dòng `APPROVED → REFUNDED` ("giải ngân netAmount mới"); `ALLOWED` `PARTIALLY_REFUNDED → COMPLETED` | Mở rộng C5: `OrderRepository.findIdsDueForAutoComplete` và `OrderLifecycleService.completableAfterDelivery` nhận thêm đơn `PARTIALLY_REFUNDED` (cả online lẫn COD) — quá `delivered_at + 7 ngày`, không có yêu cầu mở, ký quỹ `HELD` → `complete()` + `releaseNow` (giải ngân `netAmount` đã giảm). Khi hoàn một phần xong **sau** khi đã quá hạn 7 ngày (yêu cầu kéo dài) → hoàn tất + giải ngân ngay trong transaction D12 qua cùng phương thức | ☐ |
| D25 | **Danh sách "yêu cầu đang mở"** (mới — 2026-12-04) | `OrderReadFacts.OPEN_REFUND_STATUSES`, `OrderRepository` | Giữ nguyên 6 trạng thái (`REQUESTED, AWAITING_EVIDENCE, SHOP_REJECTED, DISPUTED, AWAITING_RETURN_SHIPMENT, APPROVED`) — trùng định nghĩa "mở" của C8 (N3). Thêm `RefundStatus.OPEN` (tập hằng) ở support + test `OpenRefundStatusesTest` so chuỗi của order với tập đó (order không import support nên kiểm bằng test, không dùng chung hằng) | ☐ |

---

## 3. Luồng nghiệp vụ chi tiết

```
Khách: POST /uploads/presigned-urls (REFUND_EVIDENCE) → POST /me/refund-requests 🔁 (D1–D5)
        → RefundStateSync: RR REQUESTED · Order RETURN_REQUESTED · Escrow DISPUTED (từ HELD hoặc PENDING_FUNDING) → báo shop (48 giờ)
Shop:  request-evidence (D6) ─► khách POST …/evidence (D16) ─► REQUESTED
       approve REFUND_ONLY ─► APPROVED · Order RETURN_APPROVED ─► RefundExecutionService (D10 / D11, sau commit) ─► REFUNDED (D12)
       approve WITH_RETURN ─► AWAITING_RETURN_SHIPMENT · Order RETURN_APPROVED + vận đơn RETURN (D7) ─► webhook DELIVERED ─► APPROVED ─► hoàn
       reject ─► SHOP_REJECTED (Order giữ RETURN_REQUESTED) ─► khách escalate (D15) ─► DISPUTED
                                                         └► accept-rejection / quá 48 giờ ─► REJECTED · Order RETURN_REJECTED → COMPLETED · Escrow HELD
RefundDeadlineJob 15 phút (D8)
Admin: GET /admin/disputes → resolve (D14) ─► hoàn / trả hàng / bác (cuối) / lỗi hãng (sàn ứng, shop vẫn được giải ngân ngay)
       refunds/{id}/sync · retry · mark-transferred ; escrows/{id}/freeze · unfreeze (D13)
SePay tiền ra TRRF{id} ─► RefundTransferMatcher ─► D12
Hủy đơn đã trả (C5) / hãng hoàn hàng (C4) ─► CancellationRefunds (D17) ─► RR hệ thống APPROVED ─► hoàn sau commit (nhánh rút gọn)
Hãng chuyển tiền COD khi đơn đang trả hàng ─► D23 (nạp ký quỹ, đơn giữ trạng thái trả hàng)
EscrowReleaseJob (C3) giải ngân đơn COMPLETED · autoComplete (C5 + D24) hoàn tất cả đơn PARTIALLY_REFUNDED quá hạn
```

### 3.1 Bảng chuyển trạng thái đơn mà C8 dùng (khớp `Order.ALLOWED` + ENTITY 8.1 — dùng làm ca test `RefundStateSyncTest`)

| Sự kiện C8 | `RefundRequest` | `Order` (phương thức) | `EscrowLedger` | Phương thức `OrderLifecycleService` (order) |
|---|---|---|---|---|
| Khách tạo | → `REQUESTED` | `DELIVERED` / `PAID` / `PARTIALLY_REFUNDED` → `RETURN_REQUESTED` (`requestReturn`) | `HELD` / `PENDING_FUNDING` → `DISPUTED` | `openReturn(orderId, rrId)` (mới) |
| Yêu cầu bổ sung / nộp bổ sung / shop từ chối / khiếu nại | `AWAITING_EVIDENCE` ⇄ `REQUESTED` / `SHOP_REJECTED` / `DISPUTED` | giữ `RETURN_REQUESTED` | giữ `DISPUTED` | — |
| Duyệt (shop / cron / sàn) | → `APPROVED` hoặc `AWAITING_RETURN_SHIPMENT` | → `RETURN_APPROVED` (`approveReturn`) | giữ `DISPUTED` | `approveReturn(orderId, actor)` (mới) |
| Đóng không hoàn (`REJECTED`) | → `REJECTED` | `RETURN_REQUESTED → RETURN_REJECTED → COMPLETED` | `releaseDisputeHold` → `HELD` / `PENDING_FUNDING` | `closeReturnWithoutRefund(orderId, trigger)` (mới) |
| Khách không gửi hàng (`RETURN_FAILED`) | → `RETURN_FAILED` | `RETURN_APPROVED → COMPLETED` | `releaseDisputeHold` | `closeReturnWithoutRefund` (cùng phương thức, rẽ theo trạng thái) |
| Hoàn hết | → `REFUNDED` | `RETURN_APPROVED → REFUNDED` (`markRefunded`) | `markRefunded` → `REFUNDED` | `recordReturnRefund(orderId, amount)` (mới) |
| Hoàn một phần | → `REFUNDED` | `RETURN_APPROVED → PARTIALLY_REFUNDED` | `applyPartialRefund` + `releaseDisputeHold` → `HELD` | `recordReturnRefund` (+ D24 nếu đã quá hạn) |
| `CARRIER_FAULT` | → `REFUNDED` | `RETURN_APPROVED → REFUNDED` | `releaseDisputeHold` → `releaseNow` (`RELEASED`) | `recordReturnRefund` + `EscrowFacade.releaseNow(…, CARRIER_FAULT)` |
| Hoàn do hủy (D17) | `APPROVED` → `REFUNDED` | **giữ** `CANCELLED*`; `RETURNED_TO_VENDOR → REFUNDED` | `HELD` → `REFUNDED` | `recordCancellationRefund(orderId, amount)` (mới) |
| Đối soát COD khi đang trả hàng (D23) | — | giữ trạng thái; `recordCodCollected` | nạp tiền, giữ `DISPUTED` | `codRemitted` (sửa) |

---

## 4. Cây file sẽ tạo / sửa

```
server-spring/src/main/resources/db/migration/V<n>__c8_refund_dispute.sql             (mới — số chọn ở U00.07)
server-spring/src/main/java/com/genie/
├── common/error/ErrorCode.java          (sửa) SUP-4091, 4092, 4093, 4221, 4222
├── common/audit/AuditAction.java        (sửa) ESCROW_FROZEN, ESCROW_UNFROZEN, DISPUTE_RESOLVED
├── common/storage/UploadPurpose.java    (sửa) REFUND_EVIDENCE
├── support/refund/
│   ├── domain/       RefundRequest (sửa: refundCode, bankSnapshot), RefundEvidence (uploadedByRole), RefundReasonCode (mới), RefundStatus (sửa: tập OPEN — D25)
│   ├── application/  RefundRequestService (khách) · SellerRefundService · RefundStateSync · RefundAmounts · RefundDeadlineJob
│   │                 ReturnShipmentListener · RefundExecutionService · RefundTransferMatcher · SupportCancellationRefunds
│   │                 RefundEvidenceViewer (URL ký) · RefundNotifications
│   ├── event/        RefundRequestOpenedEvent · RefundRequestUpdatedEvent · DisputeResolvedEvent · RefundCompletedEvent (D20)
│   └── api/          MeRefundController · SellerRefundController · AdminDisputeController · AdminRefundController
├── support/dispute/application/DisputeService.java · EscrowFreezeService.java
├── order/order/
│   ├── domain/Order.java                       (sửa) recordCodCollected (D23)
│   ├── domain/OrderRepository.java             (sửa) findIdsDueForAutoComplete nhận PARTIALLY_REFUNDED (D24)
│   └── application/OrderLifecycleService.java  (sửa) openReturn · approveReturn · closeReturnWithoutRefund · recordReturnRefund
│                                                       · recordCancellationRefund · codRemitted (D23) · completableAfterDelivery (D24)
├── payment/escrow/application/EscrowFacade.java (sửa) dispute · releaseDisputeHold · refundFull · refundPartial · freeze · unfreeze
│                                                       · fundCod nhận DISPUTED / FROZEN (D23) · releaseNow(…, trigger) (D14)
├── payment/vnpay/application/VnpayRefundClient.java · VnpayRefundSignature.java   (mới — C8 thêm vào module payment)
├── payment/ledger/domain/LedgerAccount.java (sửa) CARRIER_CLAIM_RECEIVABLE
└── promotion/coin/application/CoinFacade.java (sửa — refundForRefundRequest, dùng CoinLedgerService)
server-spring/src/test/java/com/genie/support/…
    RefundAmountsTest · RefundStateSyncTest (bảng mục 3.1) · VnpayRefundSignatureTest · OpenRefundStatusesTest
    RefundRequestCreateIT · RefundEvidenceIT · SellerRefundIT · ReturnShipmentIT · RefundDeadlineJobIT
    VnpayRefundIT · ManualRefundTransferIT · PartialRefundConcurrencyIT · DisputeResolveIT · EscrowFreezeIT · CancellationRefundIT
    CodRemittanceDuringReturnIT · PartialRefundAutoCompleteIT
web/src/features/refunds/… · seller-orders/infrastructure/refund.api.ts · admin-disputes/infrastructure/dispute.api.ts · error-codes.ts · i18n
docs/Document/… ENTITY (8.1–8.3, 5.2, 6.2, 6.3, 6.7, Phụ lục A/E) · API_SPEC (7.5–7.8, 10.4, 11.4, 12.2, 15) · LUU_TRU · Usecase.md · CHECKLIST · BAO_CAO · xlsx
docs/api-tests/refunds.http · docs/kiem-thu/kich-ban-2026-12-04-c8.md
```

---

## 5. Bảng ánh xạ Use case → API → Dữ liệu

| Bước UC | Endpoint / tác vụ | Bảng | Quyền |
|---|---|---|---|
| UC-SUP-01 | `POST /me/refund-requests` 🔁, `POST …/{id}/evidence`, `…/escalate`, `…/accept-rejection`, `GET /me/refund-requests…` | `refund_requests`, `refund_request_items`, `refund_evidences`, `orders`, `escrow_ledgers` | chủ đơn |
| UC-SUP-02 | `GET /seller/refund-requests`, `POST …/request-evidence | approve | reject | confirm-return-received | escalate | evidence`, `RefundDeadlineJob`, webhook vận đơn RETURN | như trên + `shipment_trackings` | VENDOR |
| UC-SUP-03 | `GET /admin/disputes`, `POST …/resolve | confirm-return-received | reopen`, `POST /admin/escrows/{id}/freeze | unfreeze` | như trên + `system_logs` | `HANDLE_DISPUTE` |
| UC-SUP-04 | `RefundExecutionService`, `POST /admin/refunds/{id}/sync | retry | mark-transferred`, SePay tiền ra `TRRF` | `payment_refunds`, `payment_transactions`, `escrow_ledgers`, `vendor_wallets`, `wallet_transactions`, `financial_ledger`, `product_variants`, `coin_transactions` | nội bộ / Staff |

**Mã lỗi:** `GNE-SUP-4091` (đã yêu cầu bổ sung 1 lần), `4092` (quá hạn / đã có yêu cầu mở / đơn `COMPLETED`), `4221` (thiếu bằng chứng), `GNE-PAY-4093` (ký quỹ đã giải ngân / hoàn — không phong tỏa được); **mới:** `GNE-SUP-4093` (sai bước — kể cả mở lại sau `SELLER_WINS`), `GNE-SUP-4222` (vượt phần đã mua / đã hoàn / `netPaidAmount`).

---

## 6. Cổng kiểm tra trước mỗi task `COMMIT`

1. `cd server-spring && ./mvnw verify` — `ModuleBoundaryTest` (không module nào import `support`; `support` chỉ import các module ở README mục 3; phần sửa trong `order` / `payment` không import `support`).
2. Swagger: summary `UC-SUP-01…04`.
3. `docs/api-tests/refunds.http`: tạo yêu cầu thiếu video → 4221; lần 2 khi đang mở → 4092; shop yêu cầu bổ sung 2 lần → 4091; hoàn một phần 2 lần vượt tổng → 4222; mở lại sau `SELLER_WINS` → 4093.
4. Các IT cũ của C3 / C4 / C5 vẫn xanh (`EscrowReleaseJobIT`, `CodRemittance…IT`, `OrderAutoComplete…IT`) — D23 / D24 sửa file của các chuỗi đó.
5. Đụng `web/`: `npm run verify`.
6. Tick progress, ghi mã commit vào Nhật ký.

---

## 7. Danh sách task theo giai đoạn

Ký hiệu: `Uxx.yy` = task; `Uxx.Cn` = task commit.

### U00 — Chuẩn bị

- **[U00.01]** Chạy `git config user.name` / `user.email` — ghi vào dòng *Phụ trách* của progress; kiểm C3, C4, C5, C6 đã merge (`EscrowFacade`, `ShipmentFacade.createReturn`, `CancellationRefunds`, `OrderActions` có `REQUEST_RETURN` / `VIEW_RETURN`, `CoinLedgerService` hoàn theo tham chiếu).
- **[U00.02]** Chốt D1–D25 vào progress.
- **[U00.03]** Tạo nhánh `feature/c8-refund-requests` từ `develop`.
- **[U00.04]** Đọc bảng đồng bộ ENTITY 8.1 + ví dụ số + `Order.ALLOWED` (đối chiếu bảng mục 3.1, chép thành ca test), CHECK `refund_requests.status`, `resolution_mode`, `payment_refunds.status`; quyền `HANDLE_DISPUTE` (CS Specialist) có trong preset nào; `AesGcmCipher` (KYC) để mã hóa TK nhận hoàn.
- **[U00.05]** Tài liệu API refund VNPay sandbox (thứ tự trường băm, `vnp_RequestId`, mã phản hồi, hoàn một phần giao dịch nhiều đơn) — ghi tóm tắt vào *Ghi chú*.
- **[U00.06]** Đọc màn mock: Chi tiết đơn → "Yêu cầu Trả hàng / Hoàn tiền" (chọn món, lý do, tải ảnh / video, TK nhận hoàn), Tài khoản › Trả hàng, Seller › Trả hàng (4 phương án + hạn), Admin › Trả hàng & Hoàn tiền (bằng chứng hai bên, phán quyết, trạng thái hoàn Gateway, phong tỏa).
- **[U00.07]** Chọn số migration: `git fetch && git log origin/develop --oneline -- server-spring/src/main/resources/db/migration` — lấy số kế tiếp còn trống (hiện `V31` đã là C4; C7 cũng đăng ký `V31` nên sẽ dời), sửa `V<n>` trong plan / progress / ENTITY và dòng C8 ở README 2026-11-28 mục 5.

### U01 — Tài liệu trước

- **[U01.01]** ENTITY 8.1 (bảng đồng bộ cập nhật D5, D8, D12, D14, D17, D23; cột D9), 8.2 (công thức D3), 8.3 (`uploaded_by_role` D4), 5.2 (`Order.recordCodCollected` D23), 6.3 (`status_before_freeze` D13), 6.7 (`CARRIER_CLAIM_RECEIVABLE`), Phụ lục A (3 `AuditAction`, `RefundReasonCode`), Phụ lục E.
- **[U01.02]** API_SPEC — 7.5 (D1–D3, `refund_account`, danh sách D19), 7.6–7.8 (D15, D16), 10.4 (D6 + `evidence` của shop D4), 11.4 (D10, D11, D13, D14 — `reopen` chỉ cho phán quyết có lợi cho khách), 12.2, 15 (`GNE-SUP-4093`, `4222`), lịch sử phiên bản.
- **[U01.03]** Usecase.md — UC-SUP-01 (không hoàn ship trừ trả cả đơn — D3; tên TK không cần khớp — D9; COD chưa đối soát hoàn sau khi đối soát — D11), UC-SUP-03 (CARRIER_FAULT sàn ứng, `SELLER_WINS` là cuối — D14), UC-SUP-04 (ký quỹ đã giải ngân → Staff xử lý tay — D12).
- **[U01.C1]** COMMIT — `docs(support): specify return requests, seller handling, disputes and refund execution`

### U02 — Migration, đồng bộ trạng thái & cầu nối C3 / C4 / C5

- **[U02.01]** `V<n>__c8_refund_dispute.sql` (D9, D4 `uploaded_by_role`, D13, 3 `AuditAction` — chép đủ danh sách `ck_system_logs_action_type`).
- **[U02.02]** `RefundAmounts` (D3, N2) — hàm thuần + `RefundStateSync` (N1, N8, bảng 3.1): thêm vào `EscrowFacade` của C3 `dispute`, `releaseDisputeHold`, `refundFull`, `refundPartial`, `releaseNow(…, trigger)`; thêm vào `OrderLifecycleService` `openReturn`, `approveReturn`, `closeReturnWithoutRefund`, `recordReturnRefund`, `recordCancellationRefund` (đều qua `recordTransition`) — file của C3 / C5, ghi ở PR.
- **[U02.03]** `ErrorCode`, `AuditAction`, `UploadPurpose.REFUND_EVIDENCE`, `RefundReasonCode`, `RefundStatus.OPEN` (D25).
- **[U02.04]** Test — `RefundAmountsTest` (chia lẻ, đã hoàn một phần trước, có / không ship, vượt `netPaidAmount`), `RefundStateSyncTest` (mọi dòng bảng 3.1 — trạng thái RR × Order × Escrow sau mỗi chuyển; chuyển trái `ALLOWED` phải ném lỗi), `OpenRefundStatusesTest`.
- **[U02.05]** Cầu nối (D23, D24): `EscrowFacade.fundCod` nhận ký quỹ `DISPUTED` / `FROZEN`; `Order.recordCodCollected` + `OrderLifecycleService.codRemitted` nhận đơn trả hàng; `findIdsDueForAutoComplete` + `completableAfterDelivery` nhận `PARTIALLY_REFUNDED`. Test — `CodRemittanceDuringReturnIT` (đơn COD giao → mở yêu cầu → hãng chuyển tiền → lượt đối soát xanh, ký quỹ nạp đủ nhưng vẫn `DISPUTED`, đơn giữ `RETURN_REQUESTED`; sau đó bác → `HELD` → `EscrowReleaseJob` giải ngân), `PartialRefundAutoCompleteIT` (hoàn một phần trong hạn → đơn `PARTIALLY_REFUNDED`, ký quỹ `HELD`; quá 7 ngày → `COMPLETED` + giải ngân `netAmount` mới; hoàn một phần khi đã quá hạn → hoàn tất ngay); chạy lại IT cũ của C3 / C4 / C5.
- **[U02.C1]** COMMIT — `feat(db): add refund account snapshot, refund codes and escrow freeze memory`
- **[U02.C2]** COMMIT — `feat(support): keep refund, order and escrow states in sync`
- **[U02.C3]** COMMIT — `feat(order): keep cod remittance and auto-complete working during returns`

### U03 — Khách tạo yêu cầu (UC-SUP-01)

- **[U03.01]** `RefundRequestService.create` (D1–D5, D9) + `MeRefundController` `POST /me/refund-requests` 🔁, `GET` danh sách / chi tiết (D19).
- **[U03.02]** `…/evidence` (D16), `…/escalate`, `…/accept-rejection` (D15).
- **[U03.03]** `RefundEvidenceViewer` (N6) — URL ký 10 phút theo quyền xem.
- **[U03.04]** Test — `RefundRequestCreateIT` (đơn `DELIVERED` 3 ngày → 201, đơn `RETURN_REQUESTED`, ký quỹ `DISPUTED`; 8 ngày → 4092; `COMPLETED` → 4092; thiếu video → 4221; `NOT_RECEIVED` không cần ảnh; số lượng vượt → 4222; yêu cầu thứ 2 khi đang mở → 4092; cùng Idempotency-Key → cùng kết quả; COD chưa đối soát → ký quỹ `PENDING_FUNDING → DISPUTED`; đơn `PARTIALLY_REFUNDED` trong hạn → 201; chi tiết đơn của C5 đổi `REQUEST_RETURN` → `VIEW_RETURN`), `RefundEvidenceIT` (URL ký cho khách / shop đúng, shop khác → 404).
- **[U03.C1]** COMMIT — `feat(support): let buyers open return and refund requests with evidence`

### U04 — Shop xử lý & hạn chót (UC-SUP-02)

- **[U04.01]** `SellerRefundService` + `SellerRefundController` (D6, D4 bằng chứng của shop).
- **[U04.02]** Vận đơn chiều về + `ReturnShipmentListener` (D7).
- **[U04.03]** `RefundDeadlineJob` (D8, N5).
- **[U04.04]** Thông báo + sự kiện `support/refund/event` (D20).
- **[U04.05]** Test — `SellerRefundIT` (4 phương án; `WITH_RETURN` cho `REFUND_ONLY` → 409; bổ sung lần 2 → 4091; shop khác → 404; từ chối → đơn vẫn `RETURN_REQUESTED`), `ReturnShipmentIT` (webhook RETURN `PICKED_UP` → `return_shipped_at`; `DELIVERED` → `APPROVED` → gọi hoàn; sự kiện `OUTBOUND` không chạm yêu cầu), `RefundDeadlineJobIT` (4 nhánh hạn chót; mỗi nhánh đúng trạng thái đơn / ký quỹ theo bảng 3.1, gồm `RETURN_FAILED` → `RETURN_APPROVED → COMPLETED`; chạy 2 lần song song không xử lý trùng).
- **[U04.C1]** COMMIT — `feat(support): let sellers handle return requests with deadlines and return shipments`

### U05 — Thực hiện hoàn tiền (UC-SUP-04) — nhánh `feature/c8-refund-execution`

- **[U05.01]** `VnpayRefundSignature` + `VnpayRefundClient` (D10; `stub` / `http`).
- **[U05.02]** `RefundExecutionService.execute` (N4, D10, D11) + D12 trong một transaction (tồn, Điểm qua `CoinFacade.refundForRefundRequest`, sổ cái, audit, D24 khi đã quá hạn).
- **[U05.03]** `RefundTransferMatcher implements BankTransferMatcher` (D11); `AdminRefundController` (`sync`, `retry` 🔁, `mark-transferred`); COD "chờ đối soát" mở lệnh khi D23 nạp ký quỹ.
- **[U05.04]** `SupportCancellationRefunds` (D17 — nhánh rút gọn, gọi cổng sau commit) thay bản mặc định của C5.
- **[U05.05]** Test — `VnpayRefundSignatureTest` (vector mẫu), `VnpayRefundIT` (MockWebServer: toàn phần → `REFUNDED`, ký quỹ `REFUNDED`, sổ cái cân; một phần → `PARTIALLY_REFUNDED`, ký quỹ `HELD` với `net` giảm đúng; giao dịch nhiều đơn hoàn một đơn → `vnp_TransactionType=03`; lỗi → `FAILED` + ký quỹ không giải ngân; retry → thành công), `ManualRefundTransferIT` (SePay tiền ra `TRRF` đúng số → hoàn xong; lệch → `UNMATCHED`; xác nhận tay; COD chưa đối soát → chưa có lệnh, đối soát xong → có lệnh), **`PartialRefundConcurrencyIT`** (2 yêu cầu hoàn một phần liên tiếp + gửi lại cùng lúc → tổng hoàn ≤ `netPaidAmount` — TS 14), `CancellationRefundIT` (hủy đơn VNPay đã trả → RR hệ thống → hoàn sau commit, đơn giữ `CANCELLED`, **Điểm chỉ hoàn một lần** (C6), tồn không cộng hai lần; hãng hoàn hàng đơn online → `RETURNED_TO_VENDOR → REFUNDED`).
- **[U05.C1]** COMMIT — `feat(payment): refund vnpay transactions through the refund api`
- **[U05.C2]** COMMIT — `feat(support): execute approved refunds and confirm manual transfers through sepay`

### U06 — Sàn phân xử (UC-SUP-03) — nhánh `feature/c8-disputes`

- **[U06.01]** `DisputeService` + `AdminDisputeController` (D14) — danh sách, chi tiết (bằng chứng hai bên, vận đơn, lịch sử), phán quyết 4 loại, nhận hàng hoàn, mở lại (chỉ phán quyết có lợi cho khách chưa hoàn); audit `DISPUTE_RESOLVED`; `LedgerAccount.CARRIER_CLAIM_RECEIVABLE`.
- **[U06.02]** `EscrowFreezeService` (D13) — `POST /admin/escrows/{id}/freeze | unfreeze`, audit.
- **[U06.03]** Test — `DisputeResolveIT` (khách khiếu nại sau khi shop từ chối → `DISPUTED`; `BUYER_REFUND_ONLY` → hoàn; `SELLER_WINS` → đơn `COMPLETED`, ký quỹ `HELD`, `EscrowReleaseJob` giải ngân khi tới hạn; `CARRIER_FAULT` → khách được hoàn, đơn `REFUNDED`, shop được giải ngân **ngay** + bút toán `CARRIER_CLAIM_RECEIVABLE`; mở lại `BUYER_*` chưa hoàn → `DISPUTED`; mở lại sau khi đã hoàn / sau `SELLER_WINS` → 4093; thiếu quyền → 403), `EscrowFreezeIT` (phong tỏa → job giải ngân bỏ qua; gỡ → về trạng thái cũ; đã giải ngân → 4093; đối soát COD khi đang phong tỏa vẫn nạp tiền).
- **[U06.C1]** COMMIT — `feat(support): let staff arbitrate disputes and freeze escrows`

### U07 — Nối web phía khách (cờ `refunds`)

- **[U07.01]** `refund.api.ts` (5 hàm + danh sách / chi tiết) — form chọn món + số lượng (web hiện số tiền **ước tính**, số cuối lấy từ phản hồi của server — `RefundAmounts`), lý do, tải ảnh / video (presigned riêng tư), TK nhận hoàn khi VietQR / COD (`listBanks` đã có — B4), bổ sung bằng chứng, khiếu nại, chấp nhận; nút ở Chi tiết đơn theo `actions` (`REQUEST_RETURN` / `VIEW_RETURN` — C5).
- **[U07.C1]** COMMIT — `feat(web): connect buyer return and refund requests to the real api`

### U08 — Nối web Seller › Trả hàng (cờ `seller-refunds`)

- **[U08.01]** `seller-orders/refund.api.ts` (`listSellerRefunds`, `actOnRefund` + bằng chứng của shop) — 4 phương án, đồng hồ 48 giờ, xem ảnh / video, lỗi `4091` / `4093`.
- **[U08.C1]** COMMIT — `feat(seller-ui): connect seller return handling to the real api`

### U09 — Nối web Admin › Trả hàng & Hoàn tiền (cờ `admin-disputes`)

- **[U09.01]** `admin-disputes/dispute.api.ts` (9 hàm) — hàng chờ, bằng chứng hai bên, phán quyết (ghi chú bắt buộc), "Trạng thái hoàn tiền Gateway" (đồng bộ / thử lại), "Chờ chuyển khoản thủ công" (VietQR tới TK khách, nội dung `TRRF…`, "Đã chuyển khoản"; nhãn "Chờ đối soát COD"), phong tỏa / gỡ; ẩn nút "Mở lại" với `SELLER_WINS`.
- **[U09.02]** vi / en + `error-codes.ts` cho U07–U09; test mapper; kiểm 9 theme, 360 px; `npm run verify`.
- **[U09.C1]** COMMIT — `feat(admin-ui): connect dispute arbitration and refund operations to the real api`

### U10 — Kiểm thử & chạy thật

- **[U10.01]** `docs/api-tests/refunds.http` — mọi luồng mục 3 + webhook RETURN + SePay `TRRF`.
- **[U10.02]** `docs/kiem-thu/kich-ban-2026-12-04-c8.md` — TC-C8-01…: hàng vỡ → shop đồng ý hoàn ngay (VNPay sandbox hoàn thật nếu có khóa); trả hàng có vận đơn về; shop yêu cầu bổ sung → khách nộp; shop im lặng 48 giờ (chỉnh giờ) → tự đồng ý; shop từ chối → khách khiếu nại → sàn xử 4 kiểu; hoàn một phần rồi trả tiếp món khác → hết hạn tự hoàn tất + giải ngân; COD chưa đối soát mở yêu cầu → đối soát → hoàn tay qua VietQR + webhook SePay; hủy đơn VNPay → hoàn tự động; phong tỏa ký quỹ; 9 theme; 360 px.
- **[U10.03]** Chạy thật — web build `PUBLIC_REAL_API=…,orders,refunds,seller-refunds,admin-disputes` + backend `local` + Postgres + Redis + Silo + Mailpit; Chromium (Playwright) với khách, chủ shop, CS Specialist; mỗi lỗi một commit `fix(…)`.
- **[U10.C1]** COMMIT — `docs(support): add refund api tests and real-run scenarios`

### U11 — Hoàn thiện use case & tick tiến độ

- **[U11.01]** OpenAPI — summary `UC-SUP-01…04`.
- **[U11.02]** `docs/web-backend-handoff.md` — 3 cờ đã nối.
- **[U11.03]** Usecase.md — *Hiện trạng* 4 UC; UC-ORD-10 (hoàn tiền tự động đã có — cập nhật câu của C5); UC-ORD-12 (tự hoàn tất cả đơn hoàn một phần — D24).
- **[U11.04]** `CHECKLIST_TIEN_DO_UC.md` — tick 5 lớp 4 UC (+ đổi ô `◐` của UC-ORD-10 nếu C5 để lại), Trạng thái, **cột Phụ trách = tên ở U00.01**, số mục 1 + phân hệ 09, dòng mục 5 *Nhật ký*.
- **[U11.05]** `BAO_CAO_UC_DOC_LAP.md` — mục C8 + dòng *Phụ trách*.
- **[U11.06]** `Quản Lý UseCase.xlsx` — 4 UC, cột AA.
- **[U11.07]** README 2026-11-28 (mục 7) — tick dòng C8; mục 5 ghi số migration thật.
- **[U11.C1]** COMMIT — `docs(support): record returns, disputes and refunds as implemented`
- **[U11.08]** Mở 3 PR xếp chồng vào `develop` (`c8-refund-requests` → `c8-refund-execution` → `c8-disputes`).

---

## 8. Ngoài phạm vi

- Đòi bồi thường hãng vận chuyển, gỡ nhãn Chính hãng tự động, thu hồi ví shop khi ký quỹ đã giải ngân (Staff tay), hoàn chuyển khoản muộn (D18 tùy chọn).

## 9. Rủi ro & cách xử lý

| Rủi ro | Xử lý |
|---|---|
| Ba máy trạng thái lệch nhau | Một lớp `RefundStateSync` + test theo bảng 3.1 (= ENTITY 8.1 + `Order.ALLOWED`) |
| Hoàn vượt số đã trả khi hoàn nhiều lần / gửi lại | `RefundAmounts` trừ phần đã hoàn, chặn bằng `netPaidAmount`; khóa dòng đơn + giao dịch; `PartialRefundConcurrencyIT` |
| VNPay hoàn lỗi nhưng shop đã được giải ngân | Ký quỹ giữ `DISPUTED` tới khi `REFUNDED` (N4); job giải ngân bỏ qua |
| Lộ bằng chứng / TK ngân hàng khách | Bucket riêng tư + URL ký; TK mã hóa AES-GCM, chỉ Staff có quyền xem |
| Cron và thao tác tay cùng lúc trên một yêu cầu | `SKIP LOCKED` + khóa dòng ở thao tác tay; kiểm trạng thái trong entity |
| Đối soát COD vỡ cả lượt vì một đơn đang trả hàng | D23 + `CodRemittanceDuringReturnIT` |
| Tiền shop kẹt ở đơn hoàn một phần / `CARRIER_FAULT` | D24 (tự hoàn tất) + `releaseNow` cho `CARRIER_FAULT`; `PartialRefundAutoCompleteIT`, `DisputeResolveIT` |
| Hoàn Điểm / tồn hai lần ở đơn bị hủy | D17 nhánh rút gọn; `CancellationRefundIT` kiểm số dư Điểm và tồn |
| Sửa file của C3 / C4 / C5 làm đỏ test của chuỗi đó | Cổng mục 6 bước 4; ghi rõ file đụng tới trong mô tả PR |

---

## Lịch sử sửa

| Ngày | Nội dung |
|---|---|
| 2026-11-28 | Lập plan (thư mục `plan/2026-11-28/server-spring/`) |
| 2026-12-04 | Rà soát với code C3 / C4 / C5 / C6 (nhánh `feature/c4-seller-orders`) và chuyển sang `plan/2026-12-04/server-spring/`. Thêm mục 0.2, N8–N9, bảng 3.1, D23 (đối soát COD khi đang trả hàng), D24 (tự hoàn tất đơn hoàn một phần), D25 (danh sách yêu cầu mở); sửa D1 (COD `DELIVERED`), D5 (ký quỹ `PENDING_FUNDING → DISPUTED` theo ENTITY), D6 / D15 (shop từ chối giữ đơn `RETURN_REQUESTED`), D7 (chữ ký `createReturn`), D8 (`RETURN_FAILED` đi `RETURN_APPROVED → COMPLETED`), D11 (COD chưa đối soát chờ, bỏ "trừ lần đối soát sau"), D12 (Điểm theo tham chiếu riêng, ký quỹ đã giải ngân → Staff tay), D14 (`CARRIER_FAULT` giải ngân ngay, mở lại chỉ phán quyết có lợi cho khách), D17 (nhánh rút gọn, gọi cổng sau commit, không hoàn Điểm / tồn lần hai), D20 (sự kiện cho C11), D21 (`actions` thay `can_request_return`); `BankTransferRouter` → `BankTransferMatcher`; migration `V32` → số chọn ở U00.07; thêm U00.07, U02.05, U02.C3 |
| 2026-12-04 (thực hiện) | Chốt D1–D25 khi làm (chi tiết ở progress mục *Quyết định*): tên trường request / phán quyết theo API 7.5 / 11.4 (`evidence[]`, `refund_bank`, `outcome ∈ REFUND_NOW, RETURN_THEN_REFUND, DENY, CARRIER_FAULT`, `verdict`); bằng chứng ≤ 10 MB (LUU_TRU); mỗi yêu cầu một `payment_refunds`; không đảo hoa hồng ở sổ cái, bỏ thu hồi ví; D18 bỏ; migration `V32` |
