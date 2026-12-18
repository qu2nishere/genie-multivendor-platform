# Hàng bị hãng hoàn về shop — chờ xử lý (giao lại / hoàn tiền)

> Ngày: 2026-12-18 · Phụ trách: Khoa18062005 · Phạm vi: C4 (vận chuyển) + C8 (hoàn tiền) + web · Migration `V36`

## 1. Vấn đề

Trước đây, khi hãng báo `returned` (giao thất bại rồi hoàn hàng về shop), đơn chuyển ngay `RETURNED_TO_VENDOR`, trả
kho và **tự hoàn tiền** (đơn online). Sai nghiệp vụ: hoàn hàng có thể do sai địa chỉ (khách sửa được) hoặc shop đóng gói
hư — hai bên vẫn muốn tiếp tục giao, chỉ cần shop gửi lại cho hãng.

## 2. Quyết định (đã chốt với người dùng 2026-12-18)

| # | Quyết định |
|---|---|
| D1 | Thêm trạng thái `RETURNED_AWAITING_ACTION` ("Hoàn về shop – chờ xử lý"); `RETURNED_TO_VENDOR` giữ nghĩa "đã kết thúc" |
| D2 | Hạn xử lý **48 giờ** kể từ mốc hãng báo `returned` (`genie.order.return-decision-window`, mặc định `PT48H`) |
| D3 | **Phí vận đơn giao lại shop chịu** — cộng vào `escrow_ledgers.shop_shipping_subsidy`, trừ khi giải ngân, không vượt `gross − commission` (phần vượt sàn chịu) |
| D4 | Giao lại = **vận đơn chiều đi mới** (vận đơn cũ `RETURNED` giữ làm lịch sử); mã gửi hãng thêm hậu tố `-G<lần giao>` |
| D5 | Khách có thể **hủy và nhận lại tiền** khi shop chưa giao lại; quá hạn → hệ thống tự hoàn tiền |

## 3. Luồng

```
DELIVERY_FAILED → RETURNING → RETURNED_AWAITING_ACTION (due = returned + 48h, chưa hoàn tiền, chưa trả kho)
  ├─ shop "Giao lại" (POST /seller/orders/{id}/redeliver) → PREPARING → tạo vận đơn mới (phí shop chịu) → READY_FOR_PICKUP …
  └─ shop "Kết thúc & hoàn tiền" (POST /seller/orders/{id}/confirm-return-refund)
     / khách "Hủy và nhận lại tiền" (POST /me/orders/{id}/refund-returned)
     / job quá hạn (ReturnDecisionTimeoutJob, 15 phút)
        → RETURNED_TO_VENDOR: trả kho; online → RefundRequest hệ thống DELIVERY_FAILED_RETURNED → REFUNDED;
          COD → đóng ký quỹ chưa thu + bút toán ship 2 chiều (EscrowOrderStatusListener, không đổi)
```

## 4. Thay đổi

**Backend (`server-spring`)**
- `V36__return_awaiting_action.sql`: `ck_orders_status` thêm giá trị; `orders.return_decision_due_at`; index job;
  `uq_shipment_outbound` chỉ ràng buộc vận đơn chiều đi chưa `RETURNED`.
- `OrderStatus`, `Order` (`returnDecisionDueAt`, `markReturnedAwaitingAction`, `redeliver`, `ALLOWED`).
- `OrderLifecycleService`: nhánh `RETURNED` mới, `redeliver`, `confirmReturnRefund`, `refundReturnedByCustomer`,
  `expireReturnDecision`, `finishReturn`; `ReturnDecisionTimeoutJob`; `OrderRepository.findIdsDueForReturnRefund`.
- `ShipmentFacade` (hậu tố `-G`, vận đơn mới nhất, `hasReturnedOutbound`); `SellerShipments` ghi phí qua
  `OrderEscrowGateway.chargeShopShipping` → `EscrowFacade` → `EscrowLedger.addShopShippingCharge`.
- API: `SellerOrderController` (`/redeliver`, `/confirm-return-refund`), `OrderController` (`/refund-returned`),
  `DevOrderToolsController` (`/dev/orders/return-timeout`, chỉ `local`).
- Đọc: `SellerOrderQuery` (`status = RETURN_PENDING`, `return_decision_due_at`, vận đơn mới nhất), `BuyerOrderQuery`
  (nhóm `RETURN`, `return_decision_due_at`, sự kiện của mọi lần giao), `OrderActions` (`REFUND_RETURNED`),
  `AdminDashboardQueries` (đơn đang chạy).

**Web** — khách: badge "Hàng đã hoàn về shop", khung giải thích + hạn, nút "Hủy và nhận lại tiền" (thẻ + trang
theo dõi); shop: badge "Hoàn về – chờ xử lý", ghi chú + hạn, nút "Giao lại" / "Kết thúc & hoàn tiền"; giao lại chỉ còn
"Sẵn sàng giao cho ĐVVC". i18n vi / en.

**Tài liệu** — API_SPEC 1.19, ENTITY v1.9, Usecase UC-LOG-03.

## 4b. Bổ sung cùng ngày

- Chi tiết đơn phía shop (`GET /seller/orders/{id}`): `previous_shipments`, `redelivery_fee`, `refund`, `restocked` —
  hộp "Chi tiết" hiện vận đơn trước, phí giao lại, kết quả hoàn tiền / cộng lại kho.
- Số đã bán (`products.sold`): `ProductSoldListener` (order, sau commit `OrderCompletedEvent`) → `VariantFacade.addSold`
  cộng `quantity − số lượng đã hoàn tiền` của từng dòng. Chỉ cộng dồn (không có job đối soát đêm — sẽ ghi đè số liệu
  mẫu của seed); đơn hoàn thành trước thay đổi này không được cộng lại.

## 5. Kiểm thử

- Unit: `OrderLifecycleTest` (returned chờ xử lý, giao lại, shop hoàn tiền, khách COD, hết hạn), `OrderActionsTest`.
- IT `SellerOrderFlowIT`: COD chờ rồi shop kết thúc (trả kho, đóng ký quỹ, không giao lại được nữa); online giao lại
  (vận đơn `-G2`, `shop_shipping_subsidy` tăng, giao thành công, không có yêu cầu hoàn); online quá hạn → hoàn tiền.
- Web: `order.rules.test.ts`.
- Chạy tay (máy dev): đặt đơn → tạo vận đơn → `run/Payment/ship-sim.command` kịch bản `hoan` → thử 3 nhánh; nhánh hết
  hạn: `UPDATE orders SET return_decision_due_at = now() WHERE id = …` rồi `POST /api/v1/dev/orders/return-timeout`.

## 6. Việc

- [x] Migration + domain + service + job + API
- [x] Phí giao lại vào ký quỹ
- [x] Web khách + shop + i18n
- [x] Tài liệu API_SPEC / ENTITY / Usecase
- [x] Test unit + IT (viết)
- [x] `./mvnw verify` (523 unit + 710 IT, gồm phần 4b) + `npm run verify` (429 test) trên máy dev — 2026-12-18
- [ ] Chạy tay 3 nhánh trên giao diện
- [ ] Báo người làm C4 / C8 (đổi hành vi `returned`)
