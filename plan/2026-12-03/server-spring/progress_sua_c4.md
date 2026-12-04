# PROGRESS — Rà soát & sửa chuỗi C4

| | |
|---|---|
| **Plan** | [plan_sua_c4.md](./plan_sua_c4.md) |
| **Ngày lập** | 2026-12-03 |
| **Nhánh** | `feature/c4-seller-orders` (chưa commit — chờ người dùng yêu cầu) |
| **Cập nhật gần nhất** | 2026-12-03 — xong S00–S06 (trừ S06.04), S07.01; còn S07.02 (chạy thật trên trình duyệt), S07.04 (tách PR), các commit. Plan / progress ngày 2026-11-28 **giữ nguyên** theo yêu cầu — mọi ghi chú sửa / đồng bộ nằm ở file này |

## Quyết định

| # | Vấn đề | Đã chốt | Kết quả |
|---|---|:---:|---|
| Q1 | Đối soát khi có dòng không khớp | ☑ | Giữ chặt: mọi dòng phải `MATCHED` (BE đã chặt từ trước; web `canConfirm` cũng đã chặt — chỉ mock + API_SPEC 11.7 còn lệch, đã sửa). Plan C4 D16 vẫn ghi "chỉ dòng `MATCHED`" — khác code, xem mục Đồng bộ |
| Q2 | Ký quỹ COD khi shop từ chối | ☑ | Sau khi gộp `develop` (2026-12-04): `reject` gọi `OrderEscrowGateway.closeUnfunded` của C5 — cùng đường với khách hủy; bỏ `closeCancelledCod` + nhánh hủy trong `EscrowOrderStatusListener` của bản C4 |
| Q3 | Chống tạo vận đơn GHN lần hai | ☑ | GHN tạo lỗi / quá hạn → hỏi `detail-by-client-code` theo mã đơn, có thì dùng lại; timeout tạo 10 giây, báo giá 3 giây |
| Q4 | Tách PR | ☐ | Để người dùng quyết khi commit / đẩy nhánh |

## Task

- [x] S00.01 · [x] S00.02 (Q1–Q3)
- [x] S01.01 · [x] S01.02 · [x] S01.03 · [x] S01.04 · [ ] S01.C1 · [ ] S01.C2
- [x] S02.01 · [x] S02.02 · [x] S02.03 · [x] S02.04 · [ ] S02.C1
- [x] S03.01 · [x] S03.02 · [ ] S03.C1
- [x] S04.01 · [x] S04.02 · [ ] S04.C1
- [x] S05.01 · [x] S05.02 · [x] S05.03 · [x] S05.04 · [x] S05.05 · [x] S05.06 · [x] S05.07 · [ ] S05.C1
- [x] S06.01 · [x] S06.02 · [x] S06.03 · [-] S06.04 · [ ] S06.C1
- [x] S07.01 · [ ] S07.02 · [-] S07.03 · [ ] S07.04 · [ ] S07.C1

## Ghi chú

| Task | Ghi chú |
|---|---|
| S00.01 | Trước khi sửa: `FulfillmentFlowIT` 1/1, `SchemaValidationIT` 2/2, `SeedDataIT` 5/5, `ModuleBoundaryTest` 4/4 xanh. |
| S07.01 | Sau khi sửa: `./mvnw verify` — unit 405 / IT 548 xanh (1 bỏ qua có sẵn); `npm run verify` xanh (i18n 3543 khóa). Lần `clean verify` đầu lỗi biên dịch test do VS Code dọn `target/` giữa chừng (bẫy CLAUDE.md) — chạy lại xanh. |
| F4 (rà soát) | Rà soát ban đầu ghi web cho bấm xác nhận khi chỉ cần cân — **sai**: `cod.rules.ts canConfirm` đã đòi mọi dòng khớp từ commit `5742d3a`. Chỉ mock `confirmReconciliation` còn luật cũ → đã sửa + thêm ca test. |
| S01.03 | Bàn giao 3 bước; lỗi ghi CSDL sau khi hãng đã tạo vận đơn → `log.error` kèm mã; đơn đổi trạng thái giữa chừng → `409 GNE-ORD-4092`. Order không còn ghi thẳng `shipment_trackings` — qua `ShipmentFacade.recordOutbound / outbound`. |
| S02.03 | `LOST` → `AdminInboxFacade.raise(SYSTEM_ALERT)`; đơn giữ trạng thái. Bản mặc định `CancellationRefunds` cũng chuyển sang `AdminInboxFacade` (trước ghi thẳng bảng `admin_notifications` của module notification). |
| S04 | `Parcel` thêm `from / to` (tọa độ, nullable) + `withCode`; `createReturn` thêm hậu tố `-R<id>` và dùng đúng hãng chỉ định (`CarrierRouter.createWith`). `ShipmentStatusChangedEvent` thêm `shipmentId, direction, refundRequestId, trackingCode` — order chỉ nghe chiều đi (`OrderShipmentListener` tách riêng). |
| S05 | MockRestServiceServer thay MockWebServer (repo chưa có okhttp; cùng khuôn `HttpGhnFeeClientTest`). `ShipmentSyncJobIT` không viết — job chỉ bật khi `http`, phần gọi GHN có `GhnCarrierGatewayTest.detailReadsStatusAndTime`; phần ghi đi chung `CarrierWebhookService` đã có IT. |
| S06.01 | Danh sách / chi tiết đơn và phiên COD vẫn trả JSON read-model (`JsonNode` / `Map`) — dựng bằng SQL, đổi sang record là viết lại cả read-model; báo giá / vận đơn / xác nhận COD đã có kiểu (`Quote`, `Waybill`, `Confirmed`, `Preview`). |
| S06.04 | **Bỏ đổi tên ràng buộc trong V29**: V29 đã chạy ở CSDL máy dev (H10.04) — sửa file sẽ lệch checksum Flyway, phải `repair` / dựng lại CSDL. Ghi chú `ghn_order_code` chứa mã mọi hãng đã thêm vào ENTITY 5.2 + entity. |
| S07.03 | Đã cập nhật `CHECKLIST_TIEN_DO_UC.md` (lớp Test 5 UC ◐ → ☑ + nhật ký), API_SPEC 11.7, ENTITY 5.2. **Không** sửa `plan/2026-11-28/` (plan + progress C4, plan C5, C8) theo yêu cầu — progress C4 vẫn để H02.05, H03.04, H04.01, H04.05, H05.04, H06.06, H07.04 `[ ]` dù test đã đủ (xem S05). |
| Gộp develop (2026-12-04) | C5, C6 merge trước C4. Giữ bản C5 của `OrderLifecycleService` (thêm phương thức shop / hãng của C4, dùng `recordTransition`), `OrderStatusChangedEvent(from, to, actor, reason, at)`, `CancellationRefunds.refund(orderId, orderCode, reasonCode)`, `OrderPorts`, `Order.cancel(…, CancelledBy, reason, note, now)`, `ReservationService.returnAll`, `VariantFacade.restock`, `EscrowLedger.closeUnfunded`; bỏ bản trùng của C4. Migration C4 đổi `V29 → V31`, bỏ các cột C5 đã thêm (`confirmed_at`, `cancel_*`, `ready_for_pickup_at`); `reject_reason` của API 10.3 = `cancel_reason — cancel_note`. **CSDL máy dev đã chạy V29 của C4 cần dựng lại** (lệch lịch sử Flyway). Excel UC: lấy bản develop, sửa XML 10 ô C4 (S / AA dòng 56–60). |

## Đồng bộ với các chuỗi C khác (plan ngày 2026-11-28 giữ nguyên — đọc ở đây)

| Chuỗi | Điểm nối với C4 sau khi sửa |
|---|---|
| C4 D16 | Code + API_SPEC 11.7: xác nhận đối soát chỉ khi **mọi dòng** `MATCHED` (plan D16 cũ ghi "chỉ dòng `MATCHED`"). |
| C3 | `EscrowReleaseJob` chưa đọc `shipment_trackings.shipping_fee_actual` (C4 D7) — đã ghi ở `docs/web-backend-handoff.md` mục C4 2026-11-30, là việc của C3. |
| C5 | Đã merge trước C4 — C4 dùng chung `OrderLifecycleService`, `recordTransition`, `OrderEscrowGateway.closeUnfunded`, `CancellationRefunds` của C5. Đối soát COD đi qua `OrderLifecycleService.codRemitted` rồi `OrderPaidEvent(paymentMethod = COD)` → `CodRemittedCompletionListener.completeAfterRemittance` (C5 Q14). |
| C6 | `CheckoutCompensation.onOrderCancelled` được gọi khi shop từ chối — khớp D10. |
| C8 | U04.02 / D7: chữ ký thật `ShipmentFacade.createReturn(refundRequestId, Parcel parcel, String carrier)` — C8 dựng `Parcel` (người gửi = khách, người nhận = kho shop, `cod = 0`); hãng của đơn gốc lấy từ `shipment_trackings.carrier_type` chiều `OUTBOUND`. Webhook chiều về phát `ShipmentStatusChangedEvent` `direction = RETURN` + `refundRequestId` (order bỏ qua) — `ReturnShipmentListener` nghe sự kiện đó. D17: `SupportCancellationRefunds` thay bản mặc định qua `@ConditionalOnMissingBean`. |
| C10 | `orders.auto_confirmed`, `confirmed_at`, `cancelled_at` có sẵn. |
| C11 | `OrderStatusChangedEvent` (khuôn C5) có `to`, `actor`, `reason` — shop từ chối: `to = CANCELLED_BY_VENDOR`, `actor = VENDOR`, `reason` = mã lý do; ghi chú ở `orders.cancel_note`. |

## Nhật ký

| Ngày | Việc đã làm | Commit |
|---|---|---|
| 2026-12-03 | Rà soát C4 (diff `5fa8063..d1dfb54`), chạy 3 test không cần Docker (9/9 xanh), lập plan sửa | — |
| 2026-12-03 | Thực hiện S00–S07.01: sửa F1, F2, F5–F10, F12; bù test F11; cập nhật API_SPEC 11.7, ENTITY 5.2, checklist UC (plan ngày 28 giữ nguyên) | chưa commit |
