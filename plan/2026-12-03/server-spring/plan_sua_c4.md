# PLAN — Rà soát & sửa chuỗi C4 Vận chuyển (bổ sung cho `plan/2026-11-28/server-spring/plan_van_chuyen_c4.md`)

| | |
|---|---|
| **Ngày lập** | 2026-12-03 |
| **Thể loại** | server-spring (module `order`, `shipping`, `payment`) + `web/` (`admin-finance`) + tài liệu |
| **Nhánh** | tiếp tục trên `feature/c4-seller-orders` (chưa mở PR — sửa thẳng, kể cả `V29` vì **chưa merge**) |
| **Theo dõi** | [progress_sua_c4.md](progress_sua_c4.md) — cùng mã task `Sxx.yy` |
| **Nguồn rà soát** | diff `5fa8063..d1dfb54` (12 commit C4), chạy `ModuleBoundaryTest`, `OrderLifecycleTest`, `StubCarrierGatewayTest` (9/9 xanh); `FulfillmentFlowIT` chưa chạy được vì máy không bật Docker |
| **Người commit** | danh tính git trên máy — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |

---

## 0. Kết luận rà soát

**Đúng plan:** 12 commit khớp tên H01.C1…H11.C1; đủ endpoint 10.3 / 11.7 / 12.1; `shipping` không import `order` (ArchUnit xanh); gọi hãng ngoài transaction (N4); webhook xác thực secret so sánh hằng thời gian, chống trùng bằng UNIQUE + khóa dòng vận đơn, không kéo lùi trạng thái (N5); hạn giải ngân truyền đúng `delivered_at` (bẫy CLAUDE.md mục 9); bút toán COD cân; checklist UC ghi trung thực 🟡 (chưa ✅).

**Chưa đạt / có lỗi** — xếp theo mức độ:

| # | Mức | Vấn đề | Vị trí |
|---|---|---|---|
| F1 | 🔴 Tiền | Shop **từ chối đơn COD** → ký quỹ `PENDING_FUNDING` không bao giờ đóng (listener chỉ bắt `DELIVERED`, `RETURNED_TO_VENDOR`) → ký quỹ treo vĩnh viễn, lệch báo cáo C10 | `EscrowOrderStatusListener`, `OrderLifecycleService.reject` |
| F2 | 🔴 Vận đơn mồ côi | Tạo vận đơn GHN timeout 3 giây (plan: 10 giây). Hãng đã tạo nhưng mình báo 502 → nhả claim + `keys.abort` → shop bấm lại tạo **vận đơn thứ hai**. Bước ghi CSDL sau khi hãng trả mã mà lỗi thì trả `409 GNE-LOG-4091` (sai nghĩa), **không log ERROR kèm mã** (plan mục 9) | `GhnCarrierGateway`, `SellerShipments.create` |
| F3 | 🟠 C8 sẽ vỡ | `StubCarrierGateway.create` sinh mã `<hãng>-<mã đơn>` → `createReturn` cùng hãng trùng mã chiều đi → vi phạm `UNIQUE (carrier_type, tracking_code)` | `StubCarrierGateway`, `ShipmentFacade.createReturn` |
| F4 | 🟠 Lệch plan / web | Xác nhận đối soát đòi **mọi dòng** `MATCHED` (plan D16: chỉ ghi nhận dòng `MATCHED`); web chỉ khóa nút khi chưa cân → Staff bấm được nhưng BE trả 422; một dòng `NOT_FOUND` làm phiên kẹt | `CodReconciliationService.confirm`, `CodReconciliationPage` |
| F5 | 🟠 N1 | `markCodRemitted` đổi `DELIVERED → PAID` ngoài `OrderLifecycleService`, **không phát `OrderStatusChangedEvent`**; trạng thái sai ném `IllegalStateException` → 500 thay vì 409 | `OrderPaymentFacade.markCodRemitted` |
| F6 | 🟠 Job | `AutoConfirmOrdersJob` chạy cả lô 100 đơn trong **một** transaction: 1 đơn lỗi → rollback cả lô, lặp lại mỗi 15 phút (đơn "độc") | `AutoConfirmOrdersJob` |
| F7 | 🟡 | `CarrierRouter` chạy I/O chặn trên `ForkJoinPool.commonPool`; nuốt lỗi hãng không log; `create` báo giá lại — hãng shop chọn quá hạn lúc này → `409 NO_CARRIER` thay vì `502 GNE-LOG-5021` | `CarrierRouter` |
| F8 | 🟡 | Vận đơn `LOST` → đơn kẹt `DELIVERING`, không ai được báo | `OrderLifecycleService.applyShipmentStatus` |
| F9 | 🟡 | `GENIE_EXPRESS` đọc tọa độ kho (`pickup_lat/lng`) từ **địa chỉ người nhận** → không bao giờ có → hãng này không bao giờ được báo giá | `StubCarrierGateway.localDeliveryAvailable` |
| F10 | 🟡 | In phiếu khi chưa có vận đơn → `404 GNE-ORD-4041` ("không tìm thấy đơn") — nên là `409 GNE-ORD-4092` | `SellerShipments.existing / label` |
| F11 | 🟡 Thiếu test | Plan yêu cầu ~14 lớp test, mới có 3 (`OrderLifecycleTest`, `StubCarrierGatewayTest`, `FulfillmentFlowIT` — chỉ luồng COD thuận). 6 task test H02.05, H03.04, H04.05, H05.04, H06.06, H07.04 còn `[ ]` | `src/test/...` |
| F12 | ⚪ Quy ước | Vi phạm CLAUDE.md mục 6–7: controller khai field xen giữa method, tên lớp đầy đủ (`com.genie...`) rải khắp, trả `ResponseEntity<?>` / `JsonNode` / `Map` thay vì record `*Response` (Swagger không có schema); comment tiếng Anh hoặc không có dòng nguồn; adapter HTTP `GhnCarrierGateway` đặt ở `application` thay vì `infra`; đọc thẳng biến `CARRIER_MODE` thay vì khóa `genie.shipping.carrier-mode`; định dạng dồn (không cách sau dấu phẩy); tên ràng buộc `uk_shipment_carrier_tracking` / `uk_shipment_carrier_event` sai mẫu `uk_<bảng>_<ý nghĩa>`; `orders.ghn_order_code` bị ghi mã của cả hãng khác | nhiều file |
| F13 | ⚪ Tiến độ | H08.02 (badge, 9 theme, 360 px đủ ca), H10.04 (đối soát COD trên trình duyệt) chưa xong; nhật ký H11.C1 chưa ghi mã `d1dfb54`; plan muốn 4 nhánh xếp chồng nhưng đang 1 nhánh ~2.200 dòng (quy ước PR ≤ 400 dòng) | progress |

---

## 1. Quyết định cần chốt

| # | Vấn đề | Đề xuất | Chốt |
|---|---|---|---|
| Q1 | Đối soát khi bảng kê có dòng không `MATCHED` (F4) | **Giữ chặt** (mọi dòng phải `MATCHED` mới xác nhận) vì tiền vào là một khoản gộp, ghi nhận một phần sẽ để lại tiền không giải thích được. Sửa plan D16 + API_SPEC 11.7 + web khóa nút khi `matched_count < số dòng` và hiện lý do | ☐ |
| Q2 | Ký quỹ COD khi shop từ chối (F1) | Đóng ký quỹ `PENDING_FUNDING → REFUNDED`, **không** ghi bút toán phí ship (chưa giao), thêm `EscrowFacade.closeCancelledCod(orderId)` | ☐ |
| Q3 | Chống tạo vận đơn GHN lần hai (F2) | Trước khi gọi `create`, nếu đơn đã có lần thử trước (claim cũ) → gọi GHN `detail` theo `client_order_code` (mã đơn `TR-…`), có thì dùng lại; timeout tạo 10 giây | ☐ |
| Q4 | Tách PR | Tách lại thành 4 nhánh xếp chồng như plan H11.08 sau khi sửa xong (hoặc xin miễn và ghi lý do) | ☐ |

---

## 2. Danh sách task

### S00 — Chuẩn bị
- **[S00.01]** Bật Docker, chạy `./mvnw clean verify` trên `feature/c4-seller-orders` → ghi kết quả gốc (đặc biệt `FulfillmentFlowIT`, `SchemaValidationIT`, `SeedDataIT`) vào progress.
- **[S00.02]** Chốt Q1–Q4.

### S01 — Sửa lỗi tiền & vận đơn (F1, F2, F5)
- **[S01.01]** `EscrowFacade.closeCancelledCod` + `EscrowOrderStatusListener` bắt `CANCELLED_BY_VENDOR` khi đơn COD (cần thêm `paymentMethod` vào `OrderStatusChangedEvent` hoặc để facade tự lọc `COD_CASH`).
- **[S01.02]** `GhnCarrierGateway`: tách 2 `RestClient` — báo giá 3 giây, tạo / chi tiết 10 giây; thêm `findByClientCode(orderCode)` (GHN `/v2/shipping-order/detail-by-client-code`).
- **[S01.03]** `SellerShipments.create`: (a) hãng trả mã xong mà ghi CSDL lỗi → `log.error` kèm mã đơn + mã vận đơn, **không** `keys.abort` (để lần gửi lại không tạo vận đơn mới), lưu mã vận đơn vào cột tạm (vd `orders.pending_tracking_code`) để lần sau tái dùng; (b) trạng thái đơn đã đổi khi ghi → `409 GNE-ORD-4092` thay vì `4091`.
- **[S01.04]** `markCodRemitted` → chuyển vào `OrderLifecycleService.markCodRemitted` (audit + `OrderStatusChangedEvent` + `OrderPaidEvent`), lỗi trạng thái → `BusinessException(GNE-ORD-4092)`.
- **[S01.C1]** COMMIT — `fix(payment): close cod escrow when sellers reject unpaid orders`
- **[S01.C2]** COMMIT — `fix(shipping): avoid duplicate carrier waybills after slow or failed handovers`

### S02 — Độ bền job & điều phối hãng (F6, F7, F8, F10)
- **[S02.01]** `AutoConfirmOrdersJob`: lấy danh sách id (`SKIP LOCKED`), mỗi đơn một `TransactionTemplate` + `try/catch` log WARN.
- **[S02.02]** `CarrierRouter`: `Executor` riêng (bounded, vd 8 luồng) cho báo giá; log WARN khi hãng lỗi / quá hạn; `create` với hãng chỉ định không báo giá lại — gọi thẳng adapter, lỗi → `502 GNE-LOG-5021`.
- **[S02.03]** `LOST` → `AdminNotification` "Vận đơn … thất lạc" (giữ trạng thái đơn, Staff xử lý tay — ghi vào Usecase UC-LOG-03).
- **[S02.04]** Phiếu khi chưa có vận đơn → `409 GNE-ORD-4092`.
- **[S02.C1]** COMMIT — `fix(order): isolate auto-confirm failures and surface lost shipments`

### S03 — Đối soát COD theo Q1 (F4)
- **[S03.01]** BE: thông báo 422 nêu rõ "còn N dòng chưa khớp"; API_SPEC 11.7 + plan D16 ghi luật chặt.
- **[S03.02]** Web `CodReconciliationPage` + `cod.rules.ts`: nút xác nhận bật khi `is_balanced && matched_count === lines.length`; sửa mock cho cùng luật; test rule.
- **[S03.C1]** COMMIT — `fix(admin-ui): require every cod statement line to match before confirming`

### S04 — Stub & Genie Express (F3, F9)
- **[S04.01]** `StubCarrierGateway.create` nhận hậu tố chiều (`-R<refundRequestId>` cho chiều về) — thêm trường `direction/reference` vào `Parcel`.
- **[S04.02]** Tọa độ kho lấy từ `vendor_profiles` (nếu chưa có cột tọa độ → để `GENIE_EXPRESS` tắt hẳn và ghi rõ trong D5, bỏ đọc `pickup_lat` từ địa chỉ khách).
- **[S04.C1]** COMMIT — `fix(shipping): keep stub return waybills unique and read pickup coordinates from the shop`

### S05 — Bổ sung test còn nợ (F11)
- **[S05.01]** `SellerOrderRejectIT` — COD chưa trả: nhả giữ chỗ / cộng tồn, **ký quỹ đóng** (F1); online `PAID`: tồn cộng lại + AdminNotification; `PREPARING` đang có claim → 409.
- **[S05.02]** `AutoConfirmOrdersJobIT` — 25 giờ → `auto_confirmed`; 23 giờ → giữ; một đơn lỗi không chặn đơn khác (F6).
- **[S05.03]** `GhnCarrierGatewayTest` (MockWebServer) — tạo thành công, 4xx, quá hạn, tái dùng theo `client_order_code` (F2).
- **[S05.04]** `CarrierRouterTest` — 1 hãng quá hạn bị bỏ, luật ETA + 1 ngày, mọi hãng lỗi → GHN phí checkout, hãng chỉ định lỗi → 502.
- **[S05.05]** `CarrierWebhookIT` — chuỗi picked → delivering → delivered (`release_eligible_at = +7 ngày`); `delivery_fail` → giao lại; `returned` online / COD; `LOST`; carrier lạ → 404.
- **[S05.06]** `CodStatementParserTest` (BOM, dấu chấm ngăn cách, sai cột) + `CodReconciliationIT` bổ sung (Q1, dòng trùng, phiên khác).
- **[S05.07]** `WaybillPdfRendererTest` — trang 100×150 mm, có chữ "Đơn hàng", không có giá.
- **[S05.C1]** COMMIT — `test(shipping): cover rejection, auto-confirm, carrier routing and webhook journeys`

### S06 — Dọn theo quy ước (F12) — làm **sau** khi test S05 xanh để bảo vệ refactor
- **[S06.01]** `SellerOrderController`, `AdminCodRemittanceController`: field lên đầu, `import` thay tên đầy đủ, record `SellerOrderResponse`, `ShippingQuoteResponse`, `WaybillResponse`, `CodRemittanceResponse` thay `JsonNode` / `Map` / `?`.
- **[S06.02]** Chuyển `GhnCarrierGateway`, `StubCarrierGateway` sang `shipping/carrier/infra`; khóa `genie.shipping.carrier-mode: ${CARRIER_MODE:stub}` trong `application.yml`.
- **[S06.03]** Comment tiếng Việt + dòng nguồn đầu file (`// … (plan C4 H05.03; API_SPEC 10.3)`) cho mọi file mới; định dạng lại (IDE formatter).
- **[S06.04]** `V29`: đổi tên `uk_shipment_trackings_carrier_tracking`, `uk_shipment_events_carrier_event` (được sửa vì chưa merge); thêm `orders.tracking_code` chung hoặc ghi chú `ghn_order_code` chứa mã mọi hãng trong ENTITY 5.2.
- **[S06.C1]** COMMIT — `refactor(shipping): align c4 code with module and naming conventions`

### S07 — Hoàn tất & tiến độ
- **[S07.01]** `./mvnw clean verify` + `npm run verify` xanh.
- **[S07.02]** Chạy thật các ca còn thiếu của H10.04 (đối soát COD trên trình duyệt: tải CSV đủ / lệch / có dòng không khớp) + H08.02 (badge "Đơn mới", 9 theme).
- **[S07.03]** Progress C4: tick H02.05, H03.04, H04.05, H05.04, H06.06, H07.04, H08.02, H10.04 khi đạt; điền `d1dfb54` cho H11.C1; checklist UC (lớp Test ◐ → ☑, Chạy khi đã nghiệm thu).
- **[S07.04]** Tách 4 PR xếp chồng (Q4).
- **[S07.C1]** COMMIT — `docs(shipping): record c4 review fixes and remaining verification`

---

## 3. Ngoài phạm vi
- Hoàn tiền thật cho đơn online bị từ chối / hoàn hàng (`CancellationRefunds` bản thật — C8).
- Tích hợp thật GHTK / ViettelPost / J&T.
