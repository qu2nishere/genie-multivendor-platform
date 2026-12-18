# PROGRESS — Chuỗi C4 Vận chuyển (UC-LOG-16 · UC-LOG-01 · UC-LOG-02 · UC-LOG-15 · UC-LOG-03)

| | |
|---|---|
| **Plan** | [plan_van_chuyen_c4.md](./plan_van_chuyen_c4.md) — chi tiết từng task tra theo mã |
| **Ngày lập** | 2026-11-28 |
| **Use case** | Người bán xác nhận / từ chối đơn hàng mới (UC-LOG-16) · Tiếp nhận đơn hàng & Đóng gói tại kho shop (UC-LOG-01) · Đẩy vận đơn sang GHN & In phiếu gửi hàng PDF (UC-LOG-02) · Điều phối đa hãng vận chuyển (UC-LOG-15) · Đồng bộ hành trình giao nhận qua Webhook GHN (UC-LOG-03, gồm luồng phụ đối soát COD và hoàn hàng) |
| **Tổng** | 54 task + 12 commit, 12 giai đoạn |
| **Nhánh** | `feature/c4-seller-orders` — tách theo 12 mốc commit của plan. |
| **Phụ trách** | qu2nishere |
| **Người commit** | danh tính git đã cấu hình trên máy người làm — không `--author`, không `--no-verify`, không `Co-Authored-By` / dấu vết AI |
| **Cập nhật gần nhất** | 2026-11-30 — đã nối luồng nghiệp vụ Seller và Admin, xác nhận tích hợp với hãng stub. |

**Cách dùng**

- Xong task nào đổi `[ ]` thành `[x]`. Task bỏ qua có lý do: đổi thành `[-]` và ghi lý do ở mục *Ghi chú*.
- Task `COMMIT` chỉ tick sau khi qua *Cổng kiểm tra* (plan mục 6); điền mã commit 7 ký tự vào chỗ `hash`. Thông điệp đã ghi sẵn — tiếng Anh, chữ thường, đúng `commitlint.config.cjs`; có mã Jira thì thêm ` [#GNE-<số>]` cuối.
- Sau mỗi buổi làm: cập nhật cột *Xong* của bảng Tổng quan, dòng *Cập nhật gần nhất*, một dòng *Nhật ký* cuối trang.
- Cột *Chạy* của use case chỉ tick khi đã chạy thật trên giao diện (Chromium điều khiển bằng Playwright, hệ thống thật) và đạt hết ca của kịch bản — ghi cách chạy + số ca vào *Ghi chú*.

---

## Quyết định (plan mục 2)

| # | Vấn đề | Đã chốt | Kết quả chốt / ngày |
|---|---|:---:|---|
| D1 | **Đơn nào shop được xác nhận** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D2 | **Từ chối đơn** (UC-LOG-16 3a) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D3 | **Tự xác nhận sau 24 giờ** (UC-LOG-16 3b) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D4 | **Chuẩn bị hàng** (UC-LOG-01) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D5 | **Hãng hỗ trợ trong TLCN** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D6 | **Chọn hãng** (UC-LOG-15 b2–3) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D7 | **Chênh lệch phí ship** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D8 | **Tạo vận đơn** (UC-LOG-02) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D9 | **Phiếu gửi hàng PDF** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D10 | **Bảng chuẩn hóa trạng thái** (UC-LOG-03 b7) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D11 | **Webhook** — một đường cho mọi hãng | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D12 | **Hoàn hàng về shop** (UC-LOG-03 luồng phụ) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D13 | **Đặt hạn giải ngân khi giao xong** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D14 | **Đồng bộ khi lỡ webhook** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D15 | **Phiên đối soát COD** (11.7) | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D16 | **Đối chiếu bảng kê** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D17 | **Hoàn tất sau đối soát** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D18 | **Thông báo** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D19 | **Cờ web** | ☑ | Theo mục 2 của plan, 2026-11-30 |
| D20 | **Ngoài phạm vi** | ☑ | Theo mục 2 của plan, 2026-11-30 |

## Tổng quan

| Giai đoạn | Nội dung | Task | Commit | Xong |
|---|---|---:|---:|---:|
| H00 | Chuẩn bị | 6 | 0 | 6 / 6 |
| H01 | Tài liệu trước | 4 | 1 | 5 / 5 |
| H02 | Migration & vòng đời đơn | 5 | 1 | 5 / 6 |
| H03 | Shop xác nhận / từ chối / chuẩn bị (UC-LOG-16, LOG-01) | 4 | 1 | 4 / 5 |
| H04 | Điều phối đa hãng (UC-LOG-15) — nhánh `feature/c4-ghn-shipment` | 5 | 1 | 4 / 6 |
| H05 | Tạo vận đơn & phiếu PDF (UC-LOG-02) | 4 | 1 | 4 / 5 |
| H06 | Webhook & đồng bộ hành trình (UC-LOG-03) — nhánh `feature/c4-carrier-webhook` | 6 | 2 | 7 / 8 |
| H07 | Đối soát COD (UC-LOG-03 luồng phụ) — nhánh `feature/c4-cod-reconciliation` | 4 | 1 | 4 / 5 |
| H08 | Nối web Seller › Đơn hàng (cờ `seller-orders`) | 3 | 1 | 3 / 4 |
| H09 | Nối web Admin › Đối soát COD (cờ `cod-remittances`) | 1 | 1 | 2 / 2 |
| H10 | Dữ liệu demo, kiểm thử & chạy thật | 4 | 1 | 4 / 5 |
| H11 | Hoàn thiện use case & tick tiến độ | 8 | 1 | 8 / 9 |
| **Tổng** | | **54** | **12** | **56 / 66** |

## H00 — Chuẩn bị

- [x] **H00.01** Chạy `git config user.name` / `user.email`
- [x] **H00.02** Chốt D1–D20 vào progress.
- [x] **H00.03** Tạo nhánh `feature/c4-seller-orders` từ `develop`.
- [x] **H00.04** Đọc máy trạng thái `Order` (ENTITY 5.2 + entity)
- [x] **H00.05** Tài khoản GHN sandbox (`GHN_TOKEN`, `GHN_SHOP_ID` của shop thử đã đăng ký kho
- [x] **H00.06** Đọc màn mock Seller › Đơn hàng (tab, thẻ đơn, chi tiết, hộp Từ chối, báo giá hãng, in phiếu), Admin › Đối soát COD (danh sách phiên, tải CSV, bảng đối chiếu); `grep` các hàm `fulfillment.api.ts`, `finance.api.ts` (COD).

## H01 — Tài liệu trước

- [x] **H01.01** ENTITY 5.2 (cột mới D1–D4, bảng chuyển trạng thái do shop / hãng), 7.1 (`label`, `shipping_fee_actual`, UNIQUE), 7.2 (`carrier_event_id`), 6.8 (luồng phiên đối soát D15–D16), Phụ lục A (`AuditAction.COD_RECONCILED`), Phụ lục E.
- [x] **H01.02** API_SPEC
- [x] **H01.03** Usecase.md
- [x] **H01.04** `docs/cau-hinh-moi-truong.md`, `.env.example`, `deploy/.env.example`
- [x] **H01.C1** docs(shipping): specify seller fulfillment, carrier routing, webhooks and cod reconciliation

## H02 — Migration & vòng đời đơn

- [x] **H02.01** `V29__c4_fulfillment_shipping.sql`
- [x] **H02.02** `OrderLifecycleService` (N1)
- [x] **H02.03** Cổng `CancellationRefunds` + bản mặc định `OrderPorts` (AdminNotification "cần hoàn tiền"); `CheckoutCompensation.onOrderCancelled` default no-op; hoàn tồn qua `VariantFacade` (nhả giữ chỗ / cộng tồn).
- [x] **H02.04** `ErrorCode` + `AuditAction`.
- [ ] **H02.05** Test
- [x] **H02.C1** feat(order): add order lifecycle service with vendor cancellation hooks

## H03 — Shop xác nhận / từ chối / chuẩn bị (UC-LOG-16, LOG-01)

- [x] **H03.01** `SellerOrderQuery`
- [x] **H03.02** `SellerOrderController`
- [x] **H03.03** `AutoConfirmOrdersJob` (D3) + thông báo (D18).
- [ ] **H03.04** Test
- [x] **H03.C1** feat(order): let sellers confirm, reject and prepare new orders

## H04 — Điều phối đa hãng (UC-LOG-15) — nhánh `feature/c4-ghn-shipment`

- [ ] **H04.01** `CarrierGateway` (`quote`, `createOrder`, `detail`, `parseWebhook`) + `CarrierQuote(carrier, fee, eta, serviceName)`; `StubCarrierGateway` theo hãng (bảng phí vùng, ETA cố định)
- [x] **H04.02** `GhnCarrierGateway` (`http`)
- [x] **H04.03** `CarrierRouter` (D6)
- [x] **H04.04** `ShipmentFacade.quotes(orderId…)` + `GET /seller/orders/{id}/shipping-quotes`.
- [ ] **H04.05** Test
- [x] **H04.C1** feat(shipping): quote enabled carriers in parallel and recommend the best one

## H05 — Tạo vận đơn & phiếu PDF (UC-LOG-02)

- [x] **H05.01** `ShipmentService.create(order, carrier)` (D8, N4) + `ShipmentFacade.createReturn(...)` (chữ ký cho C8, thân dùng chung).
- [x] **H05.02** `POST /seller/orders/{id}/shipments` 🔁 (Idempotency-Key) → `READY_FOR_PICKUP`, thông báo khách "Đã giao cho ĐVVC".
- [x] **H05.03** `WaybillPdfRenderer` (D9)
- [ ] **H05.04** Test
- [x] **H05.C1** feat(shipping): create carrier waybills and render a6 shipping labels

## H06 — Webhook & đồng bộ hành trình (UC-LOG-03) — nhánh `feature/c4-carrier-webhook`

- [x] **H06.01** `CarrierStatusMapper` (D10)
- [x] **H06.02** `CarrierWebhookController` + `CarrierWebhookService` (D11, N5) → `ShipmentStatusChangedEvent`.
- [x] **H06.03** `OrderShipmentListener` (order, đồng bộ)
- [x] **H06.04** `EscrowOrderStatusListener` (payment)
- [x] **H06.05** `ShipmentSyncJob` (D14).
- [ ] **H06.06** Test
- [x] **H06.C1** feat(shipping): sync shipment journeys from carrier webhooks into order states
- [x] **H06.C2** feat(payment): schedule escrow release on delivery and close cod escrow on return

## H07 — Đối soát COD (UC-LOG-03 luồng phụ) — nhánh `feature/c4-cod-reconciliation`

- [x] **H07.01** `CodRemittanceMatcher` (D15) đăng ký vào `BankTransferRouter`.
- [x] **H07.02** `CodStatementParser` (CSV UTF-8 / BOM, cột D16, số tiền có dấu chấm ngăn cách) + `CodReconciliationService.preview / confirm` (D16, N7) + `OrderPaymentFacade.markCodRemitted`.
- [x] **H07.03** `AdminCodRemittanceController`
- [ ] **H07.04** Test
- [x] **H07.C1** feat(payment): reconcile carrier cod remittances against uploaded statements

## H08 — Nối web Seller › Đơn hàng (cờ `seller-orders`)

- [x] **H08.01** `order.api.ts` + `fulfillment.api.ts`
- [ ] **H08.02** Màn danh sách + chi tiết: tab đếm, tìm, xác nhận, hộp từ chối (mã lý do + ghi chú), chuẩn bị, báo giá (đánh dấu "Đề xuất"), bàn giao (Idempotency-Key), in phiếu (mở PDF tab mới); lỗi `4092` / `4091` / `5021` hiện đúng chỗ; badge "Đơn mới" ở menu theo `summary.counts.NEW`. Kiểm 9 theme, khổ 360 px.
- [x] **H08.03** vi / en + `error-codes.ts`; test mapper; `npm run verify`.
- [x] **H08.C1** feat(seller-ui): connect seller order fulfillment to the real api

## H09 — Nối web Admin › Đối soát COD (cờ `cod-remittances`)

- [x] **H09.01** `finance.api.ts` (4 hàm COD) theo `isMocked('cod-remittances')`; tải CSV (multipart), bảng đối chiếu 4 trạng thái, tổng lệch (`4221`) hiện cảnh báo, nút xác nhận chỉ bật khi cân.
- [x] **H09.C1** feat(admin-ui): connect cod remittance reconciliation to the real api

## H10 — Dữ liệu demo, kiểm thử & chạy thật

- [x] **H10.01** Seed
- [x] **H10.02** `docs/api-tests/shipping.http`
- [x] **H10.03** `docs/kiem-thu/kich-ban-2026-11-28-c4.md`
- [ ] **H10.04** Chạy thật
- [x] **H10.C1** docs(shipping): add shipping api tests and real-run scenarios

## H11 — Hoàn thiện use case & tick tiến độ

- [x] **H11.01** OpenAPI
- [x] **H11.02** `docs/web-backend-handoff.md`
- [x] **H11.03** Usecase.md
- [x] **H11.04** `CHECKLIST_TIEN_DO_UC.md`
- [x] **H11.05** `BAO_CAO_UC_DOC_LAP.md`
- [x] **H11.06** `Quản Lý UseCase.xlsx`
- [x] **H11.07** README ngày (mục 7)
- [x] **H11.C1** docs(shipping): record seller fulfillment, waybills and carrier sync as implemented
- [-] **H11.08** Mở 4 PR xếp chồng vào `develop` (`c4-seller-orders` → `c4-ghn-shipment` → `c4-carrier-webhook` → `c4-cod-reconciliation`).

## Ghi chú

| Task | Ghi chú |
|---|---|
| H00.05, H04 | Kiểm bằng hãng stub. GHN HTTP cần kho và tài khoản sandbox. Snapshot địa chỉ hiện chưa có tọa độ để báo giá Genie Express. |
| H02–H09 | Có OrderLifecycleTest, StubCarrierGatewayTest và FulfillmentFlowIT. Genie Express được kiểm tra với tọa độ hai đầu, giới hạn 15 km và 30 kg. Các ca riêng trong plan chưa kiểm hết. |
| H10.04 | Chromium 360 px, API local và GHTK stub: đặt COD qua API, đăng nhập Seller, xác nhận, chuẩn bị, bàn giao đơn TR-20261130-000001. Nút in lại tải PDF (HTTP 200, chữ ký %PDF-) và mở được phiếu. Danh sách Seller có scrollWidth 360 px ở cả 9 theme. Đã mở trang Admin đối soát, chưa nghiệm thu thao tác tải CSV và xác nhận trên trình duyệt. |
| H11.08 | Chưa mở PR. Lịch sử C4 được tách trên nhánh local. |

## Nhật ký

| Ngày | Việc đã làm | Commit / PR |
|---|---|---|
| 2026-11-28 | Lập plan và progress | Nhánh lập plan |
| 2026-11-30 | H01.C1 — Ghi đặc tả API, thực thể và cấu hình hãng. | `f3ebe7e` |
| 2026-11-30 | H02.C1 — Thêm migration V29, vòng đời đơn, hoàn tồn và audit. | `5fd2c67` |
| 2026-11-30 | H03.C1 — Nối danh sách, chi tiết, xác nhận, từ chối, chuẩn bị và tự xác nhận. | `8fe888b` |
| 2026-11-30 | H04.C1 — Báo giá các hãng, áp dụng điều kiện Genie Express và chọn hãng đề xuất. | `b319717` |
| 2026-11-30 | H05.C1 — Tạo vận đơn bàn giao, đường tạo vận đơn hoàn và phiếu PDF. | `9e57687` |
| 2026-11-30 | H06.C1 — Nhận webhook, xử lý sự kiện muộn hoặc lặp và đồng bộ hành trình GHN. | `6cc017a` |
| 2026-11-30 | H06.C2 — Đặt hạn giải ngân khi giao thành công và đóng ký quỹ COD khi hoàn hàng. | `1608644` |
| 2026-11-30 | H07.C1 — Đối chiếu CSV với tiền vào SePay, ghi bút toán và chống đối soát lặp. | `666eb95` |
| 2026-11-30 | H08.C1 — Nối Seller với API xử lý đơn và phiếu PDF. | `e26fd12` |
| 2026-11-30 | H09.C1 — Nối Admin với API nhập bảng kê và đối soát. | `5742d3a` |
| 2026-11-30 | H10.C1 — Thêm bộ yêu cầu HTTP, CSV mẫu và kịch bản nghiệm thu. | `481d446` |
| 2026-11-30 | H11.C1 — Cập nhật trạng thái 5 use case, checklist và tài liệu bàn giao. | `docs(shipping): record seller fulfillment, waybills and carrier sync as implemented` |
