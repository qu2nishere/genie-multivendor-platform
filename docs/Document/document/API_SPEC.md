# GENIE — ĐẶC TẢ API REST (API Specification)

| Thuộc tính | Nội dung |
|---|---|
| Mã tài liệu | GENIE-TLCN-API |
| Phiên bản | **1.24 (2026-12-24)** — theo policy tiền 2.4; bản nền: 1.4 (2026-11-16) — đồng bộ với mã nguồn `genie-multivendor-platform` (AUTH đã hiện thực, giao diện `web/` đã dựng trên mock, kho tệp Silo); bản trước: 1.3 — khớp hợp đồng OpenAPI `genie-api-spec` v1.1.0 (Swagger UI); khớp bộ tài liệu TLCN **v1.3** (ENTITY.md 71 bảng, LLD 8.5 & 12.1, Document_Vi 3.5 & 3.7.1 đã đồng bộ theo file này) và giao diện `genie/ui_kits/` |
| Ngày lập | 2026-11-08 |
| Phạm vi | Toàn bộ API mà các màn hình **Storefront, Auth, Seller Center, Admin Console** cần — không thêm trường/endpoint mà màn hình không dùng |
| Base URL | `https://api.genie.vn/api/v1` (staging: `https://api.staging.genie.vn/api/v1`) |
| Định dạng | JSON `snake_case`, UTF-8 |
| Tài liệu gốc | LLD.md mục 8 & 12, TECH_STACK_VA_QUY_UOC.md mục 8–9, ENTITY.md, Usecase.md, BAO_CAO_DOI_CHIEU_GIAO_DIEN.md |
| Lịch sử | 1.26 (2026-12-25): 6.10 `vietqr` thêm `simulated` · 1.25 (2026-12-25): 7.2 thêm `handover`, `refund_request.message_from`, `refund_request.close_reason`; 7.3, 10.4 hủy được đơn shop đang giao lại khi chưa có vận đơn mới; 10.2 thêm `orders_overdue`; 10.3 trả `cancelled_by`, `cancel_reason`, `cancel_note`, `handover` thay `reject_reason`; 12.2 thêm tác vụ trễ bàn giao; 6.x trả `404 GNE-CAT-4042` khi shop không còn bán · 1.24 (2026-12-24): 11.4 `switch-to-transfer` nhận thêm `gateway_check`, mã mới `GNE-SUP-4094`; 3.12 thêm đích `SELLER_PRODUCT`, `SELLER_CATALOG`; shop nhận thông báo trong ứng dụng khi sản phẩm được duyệt / từ chối / khóa / mở khóa và khi đề xuất danh mục được xử lý · 1.23 (2026-12-24): 3.5 xóa tài khoản chặn thêm khi ví / ký quỹ của shop còn tiền, tới hạn 30 ngày mà còn đơn hoặc tiền thì hoãn ẩn danh; đối chiếu lại toàn bộ với controller và DTO (plan tài liệu T02) — thêm 2.10a, `GET /admin/disputes/{id}`, `POST /admin/ledger-reconciliation`; JSON mẫu cho 11.19–11.22; bổ sung các trường còn thiếu; gạch `attribute-filters` (web đọc `summary.facets.attribute`), đường kiểm tra sống là `/actuator/health`; bản OpenAPI xuất sẵn ở `docs/openapi/` · 1.22 (2026-12-24): plan sau quét toàn diện (`plan/2026-12-23/quet-toan-dien/`) — 0.11 hạn mức tính theo địa chỉ khách kể cả khi web gọi thay; 3.2 đổi email thu hồi phiên khác; 7.9 đánh giá đơn COD ngay khi khách xác nhận đã nhận; 10.3 thêm `from`, `to`, `sku`; 11.13 định nghĩa Số đơn, Cảnh báo; 11.16 banner chặn ngày đã qua · 1.21 (2026-12-23): plan sửa lỗi rà soát (`plan/2026-12-23/ra-soat/`) — 5.18 chiến dịch đọc `campaigns.yml`; 10.5 `GET /seller/categories` đủ 3 cấp; 10.7 / 11.14 chặn loại trừ ngành cha; 10.8 `LOW_RATING` gồm đánh giá AI báo tiêu cực; 11.3 hoa hồng riêng 0–8%; 11.8 thêm `GET /admin/shop-commissions`, `PATCH /admin/shops/{shop_id}/commission`; 16 thêm mã nhật ký danh mục, rút tiền (V46) · 1.20 (2026-12-22): policy tiền 2.2 ([Policy_Voucher_Commission_Escrow_Refund.md](../kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md), [Policy_Thanh_Toan_Toi_Thieu.md](../kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md); plan `plan/2026-12-22/`) — 3.14, 6.8, 6.9, 10.7 bỏ voucher freeship của shop; 6.8 bước shop tự miễn ship, `carriers[]`, `selected_carrier`, `coin_limit`, `payment_methods[]`; 6.9 thêm `carriers`, lý do `SHOP_ALREADY_FREESHIP` / `SHOP_NOT_IN_SCOPE`; 6.10–6.12 `422 GNE-PAY-4221`; 7.5 ai chịu ship, hoàn chỉ gồm Điểm; 10.3 khối `money`; 10.4 / 11.4 `at_fault_party`, `shipping_charge`, `POST /admin/refunds/{id}/switch-to-transfer`; 10.10 `outstanding_debt`, dòng `RETURN_SHIPPING`; 11.2 `refund_adjustment`; 11.9 tài khoản `VENDOR_RECEIVABLE`; 11.14 `vendor_scope`, bắt buộc `max_discount` khi `FREESHIP`, bỏ `CO_SPONSOR` · 1.19 (2026-12-18): hàng bị hãng hoàn về shop chờ xử lý (plan `plan/2026-12-18/hoan-hang-cho-xu-ly.md`) — `OrderStatus` thêm `RETURNED_AWAITING_ACTION` (20 trạng thái); hãng báo `returned` không còn hoàn tiền ngay: shop **giao lại** (`POST /seller/orders/{id}/redeliver`, vận đơn chiều đi mới, phí shop chịu) hoặc **kết thúc & hoàn tiền** (`POST /seller/orders/{id}/confirm-return-refund`), khách **hủy và nhận lại tiền** (**thêm 7.4a**), quá 48 giờ hệ thống tự hoàn (12.2); 7.1 / 7.2 `allowed_actions` thêm `REFUND_RETURNED`, 7.2 thêm `return_decision_due_at`; 10.3 `status = RETURN_PENDING`, `return_decision_due_at`, `allowed_actions` thêm `REDELIVER, CONFIRM_RETURN_REFUND`; 16.3 ánh xạ tab; 10.3 chi tiết đơn thêm `previous_shipments`, `redelivery_fee`, `refund`, `restocked`; `products.sold` cộng khi đơn `COMPLETED` (đã trừ phần hoàn tiền) · 1.18 (2026-12-06): plan C9 ví & rút tiền (UC-VND-20, UC-ADM-04, UC-ADM-05 — `plan/2026-11-28/server-spring/plan_vi_rut_tien_c9.md`) — 10.10 tham số sổ giao dịch (`page`, `size`, `summary.total_in / total_out`), khối "Đang rút" chỉ giữ tiền (balance trừ khi hoàn tất), mã lỗi `GNE-WAL-4093 / 4095`; 11.6 `status=UNCONFIRMED`, `summary.unconfirmed_count`, `transfer.qr_image_url`, xác nhận tay / SePay ghi `bank_reference`, `GNE-WAL-4094 / 4041` · 1.17 (2026-12-06): plan C11 email giao dịch (UC-NOT-03 — `plan/2026-12-06/server-spring/plan_email_giao_dich_c11.md`) — 12.2 bảng *Email tự động* thêm cột *Mẫu* + *Thời điểm gửi*, outbox kênh `EMAIL`, lịch gửi lại 1 / 5 / 25 phút, công cụ xem trước mẫu máy dev · 1.16 (2026-12-05): plan C10 báo cáo (UC-VND-08, UC-ADM-06, UC-VND-19 — `plan/2026-11-28/server-spring/plan_bao_cao_c10.md`) — 10.2 luật từng khối `GET /seller/dashboard`, `revenue` theo `payment_confirmed_at` / `confirmed_at`; 10.9 bảng định nghĩa chỉ số, `comparison_label`, gộp nguồn truy cập, `conversion_rate` nguồn = `null`, cache 5 phút; 10.11 luật chế độ nghỉ (đơn chặn, `pending_order_codes` là mảng, gọi lại khi đang nghỉ, voucher shop ẩn); 11.1 hiện thực `GET /admin/queues`; 11.2 định nghĩa chỉ số sàn, `range` của biểu đồ theo `month`, kỳ của `operations` / `growing-shops`, nội dung CSV; 11.9 `from` / `to`, `limit`, phân trang cursor, `summary`, 11 tài khoản kế toán thật, CSV ≤ 100.000 dòng; 12.2 giờ chạy job kết thúc nghỉ · 1.15 (2026-12-05): plan C7 đánh giá (UC-SOC-03, 04, 05, UC-AI-07 — `plan/2026-11-28/server-spring/plan_danh_gia_c7.md`) — 4.1 hiện thực `REVIEW_IMAGE` / `REVIEW_VIDEO`; 5.8 phân trang số trang + `sort`, ẩn tên, không nhãn cảm xúc; 7.9 luật nội dung / tệp / điểm / `is_reviewed`, `404 GNE-ORD-4041`; 7.10 `is_helpful_by_me`, thân `201` của báo cáo, ai được báo cáo / bấm Hữu ích; 10.8 `page`/`size`, `product_id`, `is_visible`, `sentiment`, luật SĐT, thông báo `REVIEW_REPLIED`; 10.9 `range` đầy đủ, `weekly`, `top_negative_products`; 11.5 nhóm theo đánh giá, `reports[]`, `summary.counts`, thứ tự hàng chờ theo UC (≥ 3 báo cáo trước AI), `REVIEW_RESTORED`; 12.1 hợp đồng gửi / gọi lại PhoBERT; 12.2 điều kiện quét lại · 1.14 (2026-12-04): plan C8 trả hàng & hoàn tiền (UC-SUP-01…04 — `plan/2026-12-04/server-spring/plan_tra_hang_hoan_tien_c8.md`) — 7.5 luật tạo (đơn đã giao ≤ 7 ngày, `DELIVERED / PAID` COD / `PARTIALLY_REFUNDED`), `note`, `refund_bank` cho VietQR / COD, phản hồi `201` khối `refund_request`, `422 GNE-SUP-4222`; **thêm 7.5a** `GET /me/refund-requests` + chi tiết; 7.6–7.8 luật bước; 10.4 thêm `GET /{id}`, `POST /{id}/evidence`, `deadline_at` / `shop_message`, trạng thái `APPROVED / REJECTED / RETURN_FAILED`; 11.4 ánh xạ trạng thái, `request_status`, `outcome`, luật mở lại, khối `refund` (`failure_reason`, `manual_transfer.account_number / bank_code / account_holder / awaiting_cod_remittance`), `CARRIER_FAULT` sàn ứng tiền, phong tỏa chặn hoàn; 15 thêm `GNE-SUP-4041 / 4093 / 4222` · 1.13 (2026-12-03): plan C6 khuyến mãi khi mua (UC-PRO-04, 10, 05, 06 — `plan/2026-11-28/server-spring/plan_khuyen_mai_khi_mua_c6.md`) — 6.8 `vouchers` bỏ trống = server tự chọn bộ tốt nhất, khối `vouchers_applied` / `best_selection` / `coins` / `warnings` / `capped`, dòng có `line_total`, `shop_discount`, `coin_discount`, `flash_sale`; 6.9 hiện thực + `is_best`, lý do mở rộng; 6.10 không gửi `vouchers` = không dùng mã, `422 GNE-VCH-4221 details{voucher_id, reason}`, `409 GNE-INV-4091 / GNE-PRO-4093`, `422 GNE-PRO-4225`; 5.16 `upcoming`, `variants`; 10.7 đăng ký theo `variant_id`; 11.15 `note`, luật khung giờ; 15 thêm `GNE-PRO-4093 / 4094 / 4095 / 4225` · 1.12 (2026-11-30): plan C5 sau giao hàng (UC-ORD-09, 10, 11, 12 — `plan/2026-11-30/c5.md`) — 0.1 `/me/orders/**` chỉ cho người mua; 6.13 luật hủy nhóm (phiên `CANCELLED`, `404 GNE-PAY-4041`, `409 GNE-PAY-4094`); 7.1 phong bì `pagination` + `summary.counts`, `customer_confirmed_at`; 7.2 `milestones[]`, `events[].source`, `customer_confirmed_at`, `completed_at`, `cancelled_by`, `cancelled_at`; 7.3 `details.hint`, `cancelled_order_ids`, `note` bắt buộc khi `OTHER`; 7.4 `escrow_released`, `message`, `RETURN_IN_PROGRESS`; 12.2 điều kiện tự hoàn tất (COD đã đối soát); 15 `GNE-ORD-4041` dùng cả cho người mua · 1.11 (2026-11-29): plan C3 thanh toán & ký quỹ (UC-PAY-01, 03, 05, 06, 07 — `plan/2026-11-28/server-spring/plan_thanh_toan_ky_quy_c3.md`) — 6.10 mã `TR{id}`, `payment.status`, `qr_image_url`, `return_url` cùng origin, chế độ giả lập; 6.11 khối `payment` của giao dịch mới nhất; 6.12 luật thanh toán lại / đổi COD, thất bại không nhả giữ chỗ; 12.1 thứ tự kiểm IPN, Return chỉ chuyển hướng, SePay ghi `bank_transactions` trước khi khớp; 15 `GNE-PAY-4041`, `GNE-PAY-4094` · 1.10 (2026-11-27): plan voucher B5 (UC-PRO-01, 02, 03 — `plan/2026-11-26/server-spring/plan_voucher_b5.md`) — `$Voucher.shop.id` = `vendor_profiles.id`; 3.14 luật lưu (quà đổi Điểm `404`, hết lượt `USAGE_LIMIT_REACHED`, tài khoản nội bộ `403 GNE-ORD-4031`, xóa idempotent); 5.13 thêm `codes`, `limit` 1–12, không trả voucher đã kết thúc / đã tắt, cache 60 giây; 10.7 / 11.14 trạng thái `ACTIVE / SCHEDULED / ENDED / DISABLED`, tiêu đề voucher shop tự sinh, FREESHIP nhận `max_discount`, giới hạn giá trị, `excluded_product_ids`, luật sửa khi đang chạy, tắt một chiều, `summary`, `is_coin_reward`, xóa khi đã kết thúc hoặc đã tắt; 15 thêm `GNE-VCH-4094` · 1.9 (2026-11-27): plan chat (UC-SOC-01, 02, UC-VND-06 — `plan/2026-11-26/server-spring/plan_chat_khach_shop.md`) — 8.1 cursor + `summary.unread_total`, chỉ hội thoại đã có tin; 8.2 `409 GNE-SOC-4096`, tài khoản nội bộ 403, lời chào tự động; 8.3 `status` chỉ `DELIVERED` / `SEEN`, `is_auto`, `product.slug` / `is_available`, `order.status`; 8.4 `variant_id`, ảnh `tmp/` của chính người gửi, ≤ 2.000 ký tự, 20 tin / 10 giây, gửi lại cùng `client_message_id` → cùng tin; **thêm 8.6** chọn đơn cho thẻ đơn hàng; 13 gói tin `/user/queue/chat`; 4.1 hiện thực `CHAT_IMAGE`; 15 `GNE-SOC-4096` · 1.8 (2026-11-26): plan thông báo (UC-NOT-01, UC-NOT-05 — `plan/2026-11-26/server-spring/plan_thong_bao_realtime.md`) — 3.12 bảng `type → category` (thêm `CHAT_MESSAGE`, `link.type = CONVERSATION`), phân trang cursor gộp 3 nguồn, `image_url`, dòng `an_` lọc theo quyền + đọc chung, `is_read: false` → 422, `pn_` ngoài đối tượng → 404; 4.1 hiện thực `NOTIFICATION_IMAGE`; 11.17 tiêu đề ≤ 100, lọc HTML phía server, `send_at` ≥ now + 1 phút / ≤ 90 ngày, ≤ 500 email, `reach_count` chốt lúc phát, `is_scheduled` = chưa phát, xóa được cả khi đã phát; 13 gói tin `/user/queue/notifications` + luật `/topic/platform` chỉ cho `ALL` · 1.7 (2026-11-22): plan B2 danh mục & hoa hồng — 5.1 ẩn cả nhánh khi cha ẩn, header `Cache-Control`; 5.2 thêm `parent_id`; 11.8 khung 3,5–8 % (thay 0–50), mặc định lưu `platform_settings`, quyền đổi hoa hồng; 11.11 thêm `description`, `level`, `requires_business_license`, `effective_commission_rate`, `details` của `GNE-CAT-4091 / 4092`, luật di chuyển / xóa, `summary.inherited` + luật trùng `code` trong nhánh, `data_type` không đổi được · 1.6 (2026-11-19): plan B1 nhân viên & phân quyền — 2.11 thêm `POST /auth/staff-activations/otp-challenges` và `challenge_id`, `OtpPurpose.STAFF_ACTIVATION`; 11.13 `suspension` tách `reason_code` / `note`; 11.18 trạng thái `INVITATION_EXPIRED` + `invitation_expires_at`, `staff_title = CUSTOM` khi STAFF không gắn chức danh, mã mới `GNE-ADM-4093`; 16.2 thêm `StaffStatus`; 0.1 + mục 6: tài khoản nội bộ không dùng giỏ hàng / đặt hàng (`403 GNE-ORD-4031`, 2026-11-20); 11.18 email nhân viên theo `STAFF_EMAIL_DOMAINS`, thêm `GET /admin/staff/email-check` + `details.taken_by` ở `GNE-ADM-4091`; 2.10 + 3.3 + 15 mã `GNE-AUTH-4033` (tài khoản nội bộ không đăng nhập / liên kết Google, Zalo); 11.13 hiện thực `/admin/users`; 13 hiện thực WebSocket + kênh `/user/queue/account` (2026-11-21) · 1.5 (2026-11-18): Mở shop & KYC hiện thực — 4.1 thêm `KYC_DOCUMENT` / `SHOP_LOGO` / `SHOP_COVER`, 9.2 giữ phiên, 10.11 thêm `GET /seller/payout-account`, 10.12 `document_file_names`, 11.3 `is_mall` + quyền hoa hồng, 12 hợp đồng callback AI Worker mới (ADR 0011) · 1.4 (2026-11-16): mục 2–3 chỉnh theo backend AUTH thật (đăng ký chưa tạo `users` tới khi OTP đúng, `GNE-AUTH-4012`, refresh trả kèm `user`, callback OAuth cố định + `next`, thêm `POST /me/identities/{provider}/authorize`, liên kết Google phải trùng email `GNE-AUTH-4098`, gỡ liên kết cần `current_password`, xóa tài khoản giữ phiên hiện tại); thêm mã `GNE-SYS-4040/4050/5000`; mục 5.18 bổ sung 6 endpoint công khai giao diện đang dùng; trường `product_slug` ở giỏ / `$OrderItem`; mục 17.5 đối chiếu 21 endpoint lệch giữa mã web và spec; kho tệp MinIO → Silo (ADR 0009 — mã `GNE-MINIO-5003` giữ nguyên) · 1.3 (2026-11-08): đồng bộ với hợp đồng Swagger `genie-api-spec` — đổi `GNE-WAL-4002/4033/4034` thành `GNE-WAL-4221/4222/4092` cho khớp định dạng mã, thêm 7 mã lỗi còn thiếu (`GNE-AUTH-4097`, `GNE-ORD-4041`, `GNE-CAT-4095`, `GNE-VND-4096`, `GNE-VND-4224`, `GNE-NOT-4221`, `GNE-ADM-4092`), chốt cấu trúc phản hồi 6.3 / 7.6 / 7.8, `client_message_id`, payload webhook SePay / hãng vận chuyển / KYC nội bộ (mục 17.4) · 1.2 (2026-11-08): rà phủ toàn bộ — thêm mở khóa tài khoản qua email, tìm nhanh ở Seller Center, mục 12.2 tác vụ nền & email tự động (UC-ORD-08, UC-ORD-12, UC-PAY-07, UC-NOT-03) · 1.1 (2026-11-08): bổ sung đổi email, từ khóa xu hướng, chi tiết đơn phía shop, cảm xúc đánh giá (PhoBERT), phong tỏa ký quỹ, xóa banner; mọi chênh lệch ở mục 17 đã xử lý · 1.0 (2026-11-08): bản đầu |

> **Cách đọc:** mỗi endpoint ghi *màn hình dùng nó*, *quyền*, *mã UC*, rồi tới request/response mẫu. Đối tượng dùng lại nhiều lần được định nghĩa một lần ở **mục 1 (Schema dùng chung)** và gọi bằng tên `$TênSchema` — khi chuyển sang OpenAPI, mỗi `$TênSchema` là một `components/schemas`.
>
> **Nguyên tắc thiết kế xuyên suốt:**
> 1. **Màn hình trả gì thì API trả nấy.** Danh sách trả DTO rút gọn, trang chi tiết trả DTO đầy đủ; không có trường "để dành".
> 2. **REST theo tài nguyên:** CRUD dùng đúng `GET / POST / PUT / PATCH / DELETE`; chuyển trạng thái có luật nghiệp vụ (hủy đơn, duyệt KYC…) dùng *custom method* `POST /{tài-nguyên}/{id}/{động-từ}` theo quy ước dự án (TECH_STACK mục 8).
> 3. **Ít round-trip:** một trang = 1–3 lời gọi; dữ liệu dùng chung nhiều nơi (tim yêu thích, shop đã theo dõi) lấy một lần bằng endpoint trả *danh sách ID*, để danh sách sản phẩm công khai cache được (không chứa dữ liệu riêng từng người).
> 4. **Server tính, client hiển thị:** giá giỏ hàng, voucher, Điểm, nút hành động của đơn (`allowed_actions`) do server tính — client không tự dựng lại máy trạng thái.

---

## MỤC LỤC

0. [Quy ước chung](#0-quy-ước-chung)
1. [Schema dùng chung](#1-schema-dùng-chung)
2. [Xác thực — Auth (khách vãng lai)](#2-xác-thực--auth)
3. [Tài khoản của tôi — `/me`](#3-tài-khoản-của-tôi--me)
4. [Tải tệp — Uploads](#4-tải-tệp--uploads)
5. [Danh mục, sản phẩm, shop, trang chủ — `/public`](#5-danh-mục-sản-phẩm-shop-trang-chủ--public)
6. [Giỏ hàng, thanh toán — Cart & Checkout](#6-giỏ-hàng-và-thanh-toán)
7. [Đơn mua, trả hàng, đánh giá (khách)](#7-đơn-mua-trả-hàng-đánh-giá-khách)
8. [Chat Khách ↔ Shop](#8-chat-khách--shop)
9. [Mở shop — Become a Seller](#9-mở-shop)
10. [Seller Center — `/seller`](#10-seller-center--seller)
11. [Admin Console — `/admin`](#11-admin-console--admin)
12. [Webhook & API nội bộ](#12-webhook--api-nội-bộ)
13. [Realtime — WebSocket (STOMP)](#13-realtime--websocket-stomp)
14. [Bản đồ Màn hình → API](#14-bản-đồ-màn-hình--api)
15. [Danh mục mã lỗi](#15-danh-mục-mã-lỗi)
16. [Enum & mã lý do](#16-enum--mã-lý-do)
17. [Chênh lệch với ENTITY/LLD & quyết định thiết kế](#17-chênh-lệch-với-entitylld--quyết-định-thiết-kế)
18. [Chức năng bổ sung & độ phủ](#18-chức-năng-bổ-sung--độ-phủ)

---

## 0. Quy ước chung

### 0.1 Nhóm đường dẫn theo đối tượng gọi

| Tiền tố | Ai gọi | Xác thực |
|---|---|---|
| `/auth/**` | Khách vãng lai (đăng ký, đăng nhập, quên mật khẩu, OAuth) | Không (trừ `refresh`, `logout`) |
| `/public/**` | Mọi người — dữ liệu công khai, **cache được** ở CDN/Nginx | Không bắt buộc; nếu gửi token thì một số trường cá nhân xuất hiện (ghi rõ ở từng endpoint) |
| `/me/**` | Mọi người dùng đã đăng nhập (khách, chủ shop, nhân viên) — dữ liệu *của chính mình*. **Ngoại lệ:** giỏ hàng / đặt hàng / đơn mua `/me/cart/**`, `/me/checkout/**`, `/me/checkout-sessions/**`, `/me/orders/**` chỉ dành cho người mua — tài khoản nội bộ `STAFF` / `ADMIN` → `403 GNE-ORD-4031` (chặn ở tầng bảo mật) | `Bearer` |
| `/reviews/**`, `/uploads/**` | Người dùng đã đăng nhập, tài nguyên dùng chung giữa vai trò | `Bearer` |
| `/seller/**` | Chủ shop (`role = VENDOR`) | `Bearer` + **cổng KYC** (mục 0.9) |
| `/admin/**` | Nhân viên (`STAFF`) và `ADMIN` | `Bearer` + **mã quyền** (mục 0.10) |
| `/payments/**`, `/shipping/**` | VNPay, SePay, hãng vận chuyển (webhook) | Chữ ký / API key |
| `/internal/**` | AI Worker (KYC, PhoBERT) | Header `X-Internal-Token` |

Tên tài nguyên: danh từ số nhiều, `kebab-case` (`/category-proposals`). Hành động đặc biệt: động từ ở cuối (`/orders/{id}/cancel`). Tham số đường dẫn luôn là **`id` số (int64)**; mã hiển thị như `TR-20260608-000141`, `RFN-0231`, `PAYOUT-0012` trả trong trường `code`.

### 0.2 Header

| Header | Bắt buộc | Mô tả |
|---|---|---|
| `Authorization: Bearer <access_token>` | Với nhóm cần đăng nhập | JWT HS256, sống **15 phút** |
| `Accept-Language: vi \| en` | Không (mặc định `vi`) | Ngôn ngữ của `message`, nhãn trạng thái từ hãng vận chuyển, tên lý do |
| `Idempotency-Key: <UUIDv4>` | **Có** với API tiền / tồn kho (đánh dấu 🔁) | Redis `SET NX` 24 giờ; gửi lại cùng key → nhận lại đúng response cũ. Redis lỗi → `503 GNE-SYS-5030` |
| `X-OTP-Challenge-Id` + `X-OTP-Code` | **Có** với thao tác nhạy cảm (đánh dấu 🔐) | Xác thực bước 2 bằng OTP email — xem mục 0.7 |
| `X-Request-Id` | Không | Client tự sinh để dò log; server luôn trả lại trong `meta.request_id` |

Refresh token **không** đi trong body: server đặt cookie `genie_rt` (`HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`, 7 ngày, xoay vòng mỗi lần dùng).

### 0.3 Cấu trúc phản hồi

**Thành công — một đối tượng (`200`, `201`)**

```json
{
  "code": "SUCCESS",
  "status": 200,
  "message": "OK",
  "data": { "id": 141, "code": "TR-20260608-000141", "status": "PAID" },
  "meta": { "request_id": "req_01HP8S9W5Q8Y9K1M3B00000001", "timestamp": "2026-06-08T14:22:00.125+07:00", "server_version": "mvp-1.0" }
}
```

**Thành công — danh sách**: `data` là mảng, kèm `pagination` và (nếu màn hình cần đếm theo tab / tổng hợp) `summary`.

```json
{
  "code": "SUCCESS", "status": 200, "message": "OK",
  "data": [ { "...": "..." } ],
  "pagination": { "page": 1, "size": 20, "total_items": 240, "total_pages": 12 },
  "summary": { "counts": { "ALL": 48, "TO_PAY": 2 } },
  "meta": { "request_id": "...", "timestamp": "...", "server_version": "mvp-1.0" }
}
```

**`204 No Content`**: không có body (bật/tắt, xóa).

**Lỗi — RFC 7807 mở rộng (`4xx`, `5xx`)**

```json
{
  "code": "GNE-VAL-4220",
  "status": 422,
  "message": "Dữ liệu yêu cầu không hợp lệ.",
  "errors": [
    { "field": "phone_number", "code": "PATTERN_MISMATCH", "rejected_value": "012345", "message": "Số điện thoại phải gồm 10 chữ số." }
  ],
  "details": { "remaining_attempts": 3 },
  "meta": { "request_id": "...", "timestamp": "...", "path": "/api/v1/auth/registrations" }
}
```

`details` (tùy chọn) mang dữ liệu để màn hình hiển thị ngay mà không gọi thêm: số lần thử còn lại, thời điểm hết khóa, danh sách đơn đang chặn thao tác… Danh mục mã lỗi ở mục 15.

### 0.4 Phân trang

| Kiểu | Dùng khi | Tham số | Khối `pagination` |
|---|---|---|---|
| **Trang số** | Màn hình có nút số trang / "Trang 2/8" / tổng số kết quả (danh mục, tìm kiếm, Gợi ý hôm nay, bảng quản trị) | `page` (từ 1), `size` (mặc định 20, tối đa 60; tìm kiếm tối đa trang 100) | `{ page, size, total_items, total_pages }` |
| **Con trỏ (cursor)** | Danh sách dài nối tiếp "Xem thêm" / cuộn (thông báo, chat, lịch sử Điểm, sổ cái, nhật ký) | `limit` (mặc định 20, tối đa 100), `cursor` | `{ limit, has_more, next_cursor }` |

### 0.5 Kiểu dữ liệu

| Loại | Quy ước | Ví dụ |
|---|---|---|
| Tiền | Số nguyên VND, không phần lẻ | `389000` |
| Tỷ lệ % | Số thập phân 1 chữ số, đơn vị % | `5.0` (= 5%) |
| Thời điểm | ISO-8601 có múi giờ | `2026-06-08T14:22:00+07:00` |
| Ngày | `YYYY-MM-DD` | `1996-08-12` |
| Tháng báo cáo | `YYYY-MM` | `2026-06` |
| Khoảng thời gian | ISO-8601 duration | `P7D` |
| Enum | `UPPER_SNAKE_CASE`, đúng Phụ lục A ENTITY.md | `PENDING_PAYMENT` |
| URL ảnh | URL tuyệt đối CDN/Silo; ảnh riêng tư là Presigned GET 5 phút | `https://cdn.genie.vn/product-media/...webp` |
| Trường không có giá trị | Trả `null`, **không** bỏ khóa | `"vacation": null` |

### 0.6 Định danh giá trị hiển thị

Server **không** trả chuỗi đã định dạng kiểu `"-30k"`, `"Đơn từ 199.000₫"`, `"128k người theo dõi"`. Client tự định dạng từ số (`Intl.NumberFormat`) theo ngôn ngữ đang chọn. Ngoại lệ: nhãn trạng thái thô của hãng vận chuyển (`carrier_status_text`) và lý do do người dùng tự nhập.

### 0.7 OTP bước 2 (step-up) cho thao tác nhạy cảm 🔐

Các thao tác: đổi/thiết lập mật khẩu, xóa tài khoản, rút tiền, thêm/đổi/xóa tài khoản nhận tiền. (Đăng ký mở shop cũng xác minh email bằng OTP nhưng theo luồng riêng ở mục 9 — không dùng header `X-OTP-*`.)

1. Gửi mã: `POST /me/otp-challenges` `{ "purpose": "WITHDRAWAL" }` → `202` `$OtpChallenge`.
2. Gọi thao tác chính kèm header `X-OTP-Challenge-Id` và `X-OTP-Code`.
3. Sai mã → `422 GNE-AUTH-4222` (`details.remaining_attempts`); sai 5 lần → `422 GNE-AUTH-4221` (challenge bị hủy); hết 5 phút → `410 GNE-AUTH-4101`. Gửi lại: `POST /me/otp-challenges/{id}/resend` (sau 60 giây, tối đa 5 lần/giờ).

Luồng khách vãng lai (đăng ký, đăng nhập OTP, quên mật khẩu) dùng `/auth/otp-challenges` ở mục 2 với cùng luật.

### 0.8 Tải tệp

Không upload qua Spring. Client xin Presigned PUT (`POST /uploads/presigned-urls`) → `PUT` thẳng lên Silo → gửi `object_key` trong chính request nghiệp vụ (tạo sản phẩm, gửi đánh giá…). Server kiểm tra MIME/kích thước bằng `statObject` và chuyển tệp từ `tmp/` sang khóa chính thức **trong cùng request đó** — không có bước `confirm` riêng (bớt 1 round-trip so với LLD 8.4).

### 0.9 Cổng KYC của Seller Center

Mọi endpoint `/seller/**` trả `403 GNE-VND-4031` khi `kyc_status ≠ VERIFIED`, **trừ**: `GET /seller/me`, nhóm `/seller/kyc/**`, `GET|PATCH /seller/settings`, `PUT /seller/pickup-address`, nhóm `/seller/payout-account/**`, nhóm vacation. Khớp luật nav: "chưa VERIFIED thì khóa mọi mục trừ KYC và Cài đặt".

### 0.10 Phân quyền Admin

Mỗi endpoint `/admin/**` ghi mã quyền cần có (13 mã của `StaffPermissionEnum`). `ADMIN` có toàn quyền. Thiếu quyền → `403 GNE-SEC-4030` và ghi `system_logs ACCESS_DENIED`. Trường tiền trên Tổng quan chỉ trả khi có `VIEW_FINANCE`.

### 0.11 Giới hạn tần suất

| Endpoint | Giới hạn |
|---|---|
| `POST /auth/sessions` | 10 / phút / IP |
| Gửi / gửi lại OTP | 1 / 60 giây / email, 5 / giờ / email |
| `GET /public/products`, `GET /public/search/suggestions` | 60 / phút / IP |
| `POST /me/password/verify` | 10 / phút / tài khoản |

Vượt → `429 GNE-RAT-4290`, header `Retry-After`.

**"IP" là địa chỉ của khách, kể cả khi web gọi thay khách lúc dựng trang (SSR).** nginx ghi `X-Forwarded-For`; web gửi tiếp nguyên chuỗi, không tự chọn địa chỉ. Backend chỉ đọc header này khi người gọi nằm trong mạng tin cậy (`genie.security.trusted-proxies`, mặc định là các dải mạng nội bộ), đọc từ phải sang và lấy địa chỉ đầu tiên không thuộc mạng đó, nên khách tự khai header cũng không né được hạn mức. Trang SSR gặp `429`, `5xx` hoặc mất kết nối thì trả HTTP `503` kèm `Retry-After`, không trả `404`.

### 0.12 Cache phía máy chủ / CDN

| Endpoint | Cache |
|---|---|
| `GET /public/categories` | 1 giờ |
| `GET /public/banners` | 60 giây |
| `GET /public/flash-sales/current` | 30 giây |
| `GET /public/products/{id}` | 5 phút phía máy chủ cho phần tĩnh; `stock` và việc shop còn được bán đọc DB mỗi request (khóa shop là trả `404` ngay); HTTP `no-cache` + ETag (giá, tồn kho đọc thẳng DB khi thêm giỏ / đặt hàng) |
| `GET /public/regions/**` | 24 giờ |

`ETag` + `If-None-Match` → `304` cho mọi `GET /public/**`.

---

## 1. Schema dùng chung

### `$OtpChallenge`
```json
{ "challenge_id": "otp_9f2c1a", "purpose": "WITHDRAWAL", "email_masked": "tr****@gmail.com", "expires_in": 300, "resend_after": 60 }
```
`purpose` ∈ `REGISTER, LOGIN, PASSWORD_RESET, PASSWORD_CHANGE, ACCOUNT_DELETION, WITHDRAWAL, PAYOUT_ACCOUNT_UPDATE, PAYOUT_ACCOUNT_DELETE, SHOP_REGISTRATION, EMAIL_CHANGE, ACCOUNT_UNLOCK, OAUTH_SIGNUP, STAFF_ACTIVATION`.

### `$AuthTokens`
```json
{
  "access_token": "eyJhbGciOi...",
  "token_type": "Bearer",
  "expires_in": 900,
  "user": { "id": 20411, "role": "CUSTOMER", "full_name": "Trần Thị Mai", "avatar_url": null }
}
```
`user.role` để client chuyển hướng: `CUSTOMER/VENDOR` → Storefront, `STAFF/ADMIN` → Admin Console.

### `$ShopMini`
```json
{ "id": 15, "name": "TechZone Official", "logo_url": "https://cdn.genie.vn/avatar-assets/shop/15/logo.webp", "is_mall": true }
```

### `$ProductCard` — thẻ sản phẩm ở mọi lưới (trang chủ, danh mục, tìm kiếm, shop, tương tự, Flash Sale)
```json
{
  "id": 1,
  "slug": "tai-nghe-bluetooth-chong-on-anc-pro-5",
  "name": "Tai nghe Bluetooth chống ồn ANC Pro 5 — Pin 40 giờ",
  "image_url": "https://cdn.genie.vn/product-media/vendor/15/product/1/main.webp",
  "price": 389000,
  "original_price": 799000,
  "discount_percent": 51,
  "rating_avg": 4.8,
  "sold_count": 2100,
  "shop": { "id": 15, "name": "TechZone Official", "is_mall": true },
  "is_free_shipping": true,
  "is_pre_order": false,
  "is_shop_on_vacation": false,
  "flash_sale": { "sold_count": 45, "total_count": 50 }
}
```
- `price` = giá thấp nhất trong các biến thể đang bán (hoặc giá Flash Sale khi đang chạy); `original_price` có thể `null`.
- `flash_sale` chỉ khác `null` khi sản phẩm ở trong chiến dịch đang `ACTIVE`. Thanh "Đã bán 45/50" / "Đã hết suất" vẽ từ hai số này.
- **Không** có cờ "đã thích" — client so với `GET /me/wishlist/product-ids` (mục 3.10).

### `$Region`
```json
{ "id": 79, "name": "Thành phố Hồ Chí Minh" }
```
Phường/xã/đặc khu dùng `code` (chuỗi) thay cho `id`: `{ "code": "26740", "name": "Phường Sài Gòn" }`.
**Địa giới 2 cấp** từ 01/07/2025 (Nghị quyết 202/2025/QH15): Tỉnh / thành (34) → Phường / xã / đặc khu (3.321), **không còn quận / huyện** (plan AUTH D25, migration `V16`). Mã theo danh mục GHN v3 khi cấu hình `GHN_TOKEN` + `GHN_SHOP_ID`; chưa cấu hình → mã ĐVHC theo Quyết định 19/2025/QĐ-TTg (`regions.json`).

### `$Address`
```json
{
  "id": 1,
  "recipient_name": "Trần Thị Mai",
  "phone_number": "0901234567",
  "province": { "id": 79, "name": "Thành phố Hồ Chí Minh" },
  "ward": { "code": "26740", "name": "Phường Sài Gòn" },
  "address_line": "25 Nguyễn Huệ, Căn hộ 12A",
  "delivery_note": "Gửi phòng bảo vệ tòa B",
  "label": "HOME",
  "is_default": true
}
```
`label` ∈ `HOME` (Nhà riêng), `OFFICE` (Văn phòng), `SCHOOL` (Trường học), `APARTMENT` (Chung cư), `OTHER` (Khác) — 3 loại sau thêm 2026-11-18 (plan AUTH D24, migration `V15`).

### `$AddressSnapshot` — địa chỉ đã chụp trên đơn (chỉ hiển thị)
```json
{ "recipient_name": "Trần Thị Mai", "phone_number": "0901234567", "full_address": "25 Nguyễn Huệ, Căn hộ 12A, Phường Sài Gòn, Thành phố Hồ Chí Minh" }
```

### `$Voucher` — voucher phía khách (kho voucher, picker, vé "Lưu" ở trang chủ / shop / chiến dịch)
```json
{
  "id": 3,
  "code": "TECH15",
  "title": "Giảm 15% tối đa 50k",
  "type": "SHOP",
  "discount_type": "PERCENTAGE",
  "discount_value": 15,
  "max_discount": 50000,
  "min_order_value": 250000,
  "shop": { "id": 15, "name": "TechZone Official" },
  "scope": "ALL",
  "included_categories": [],
  "excluded_categories": [],
  "valid_from": "2026-06-01T00:00:00+07:00",
  "valid_to": "2026-06-20T23:59:59+07:00",
  "state": "AVAILABLE",
  "usage": { "used": 412, "limit": 800 },
  "funded_by": "VENDOR",
  "description": "Chỉ áp dụng cho sản phẩm của TechZone Official.",
  "is_saved": true,
  "included_shops": [],
  "excluded_shops": []
}
```
- `included_shops` / `excluded_shops`: tên shop được áp / bị loại của voucher freeship chỉ dành cho một số shop (`vendor_scope`, 11.14); rỗng = mọi shop.
- `type` ∈ `PLATFORM, SHOP, FREESHIP`; `discount_type` ∈ `PERCENTAGE, FIXED_AMOUNT, FREESHIP`.
- `shop` = `null` với voucher sàn; `shop.id` là **`shop_id`** (`vendor_profiles.id`, dùng cho `/shop/{id}`), không phải `users.id` chủ shop. `included_categories` / `excluded_categories` là mảng **tên** danh mục (để hiện "Chỉ áp dụng: Điện tử" / "Ngoại trừ: Điện tử").
- `state` ∈ `AVAILABLE` (dùng được), `UPCOMING` (chưa tới giờ), `USED`, `EXPIRED` — suy từ trạng thái quản lý (10.7): `SCHEDULED` → `UPCOMING`, `ACTIVE` → `AVAILABLE`, `ENDED` / `DISABLED` → `EXPIRED`; người dùng đã dùng đủ `usage_per_user` lượt → `USED`.
- Freeship Voucher (mã freeship) chỉ do sàn phát hành (`type = FREESHIP`). Voucher shop kiểu freeship cũ đã bị tắt, chỉ còn trong lịch sử.
- `is_saved` chỉ có khi gọi kèm token; `used_order_code` có thêm khi `state = USED`.

### `$OrderItem` — dòng hàng trên đơn
```json
{
  "id": 9001,
  "product_id": 1,
  "product_slug": "tai-nghe-bluetooth-chong-on-anc-pro-5",
  "variant_id": 101,
  "product_name": "Tai nghe Bluetooth chống ồn ANC Pro 5 — Pin 40 giờ",
  "image_url": "https://cdn.genie.vn/.../main.webp",
  "variant_name": "Đen",
  "quantity": 1,
  "unit_price": 389000
}
```

### `$MoneySummary` — khối tổng tiền
```json
{ "subtotal": 848000, "shipping_fee": 25000, "discount_total": 60000, "shop_discount": 40000, "platform_discount": 10000, "freeship_discount": 10000, "coin_discount": 0, "grand_total": 813000 }
```

### `$Media`
```json
{ "type": "IMAGE", "url": "https://cdn.genie.vn/review-media/.../1.webp" }
```
`type` ∈ `IMAGE, VIDEO`.

---

## 2. Xác thực — Auth

**Màn hình:** `auth/index.html` — Đăng nhập (tab *Mật khẩu* / *Mã OTP*), Đăng ký, Nhập OTP, Quên mật khẩu (email → OTP → đặt mật khẩu → xong / tạm khóa), Tài khoản tạm khóa (đếm ngược), Đăng nhập Google/Zalo.

### 2.1 `POST /auth/registrations` — Đăng ký người mua
UC-AUTH-01 · Không cần đăng nhập

```json
{
  "full_name": "Nguyễn Văn A",
  "email": "ban@email.com",
  "phone_number": "0901234567",
  "password": "Genie@123",
  "accept_terms": true
}
```
Luật: mật khẩu ≥ 8 ký tự, có hoa, thường, số, ký tự đặc biệt; `accept_terms = true`.

`202` → `$OtpChallenge` (`purpose = REGISTER`). **Chưa tạo bản ghi `users`**: dữ liệu đăng ký (mật khẩu đã băm Argon2id) giữ tạm ở Redis `register:temp:{email}` 15 phút; chỉ khi OTP đúng mới tạo `users` (`ACTIVE`) + `customer_profiles` (plan AUTH D2, D3). `UNVERIFIED` chỉ dùng cho nhân viên được mời chưa kích hoạt. Email chuẩn hóa `trim` + chữ thường; `phone_number` khớp `^0\d{9,10}$`.

| Lỗi | Khi nào |
|---|---|
| `409 GNE-AUTH-4091` | Email đã có tài khoản (mọi trạng thái trừ `ANONYMIZED`) → giao diện mở hộp thoại "Email này đã được đăng ký" + nút Đi tới đăng nhập |
| `422 GNE-VAL-4220` | Sai định dạng từng trường; mật khẩu yếu → `errors[].code = PASSWORD_TOO_WEAK` |

### 2.2 `POST /auth/otp-challenges` — Gửi OTP đăng nhập / quên mật khẩu
UC-AUTH-02 (luồng OTP), UC-AUTH-04

```json
{ "purpose": "LOGIN", "email": "ban@email.com" }
```
`purpose` ∈ `LOGIN, PASSWORD_RESET, ACCOUNT_UNLOCK`. `202` → `$OtpChallenge`.
`ACCOUNT_UNLOCK`: nút **"Xác minh qua email"** trên màn "Tài khoản tạm khoá" — chỉ gửi được khi tài khoản đang bị khóa tạm do sai mật khẩu / OTP 5 lần (`409 GNE-AUTH-4096` nếu không bị khóa; tài khoản bị Admin đình chỉ dùng "Liên hệ hỗ trợ" — trang tĩnh).
Với `PASSWORD_RESET` và `LOGIN` luôn trả `202` dù email không tồn tại / không hoạt động (không gửi thư — chống dò email; màn hình ghi "Nếu email … tồn tại, mã OTP đã được gửi"). Tài khoản chỉ có Google **vẫn nhận mã** `PASSWORD_RESET` — đó là đường "Thiết lập mật khẩu" khi chưa đăng nhập. Email đang bị khóa khôi phục (sai OTP quên mật khẩu 5 lần, 30 phút) → `202` nhưng không gửi.
Giới hạn: gửi lại sau 60 giây, tối đa 5 mã / giờ / email (`429 GNE-RAT-4290` + `Retry-After`). Mỗi email / mục đích chỉ một mã còn sống — mã mới hủy mã cũ.

### 2.3 `POST /auth/otp-challenges/{challenge_id}/resend` — Gửi lại OTP
`202` → `$OtpChallenge` mới (`expires_in` đặt lại 300). `429 GNE-RAT-4290` (kèm `Retry-After`) nếu chưa đủ 60 giây hoặc quá 5 lần / giờ.

### 2.4 `POST /auth/otp-challenges/{challenge_id}/verify` — Xác nhận OTP
```json
{ "otp": "123456" }
```
Kết quả theo `purpose` của challenge:

| `purpose` | Phản hồi | Màn hình kế tiếp |
|---|---|---|
| `REGISTER` | `201` `$AuthTokens` (kích hoạt tài khoản và đăng nhập luôn) | Storefront |
| `LOGIN` | `200` `$AuthTokens` | Storefront |
| `PASSWORD_RESET` | `200` `{ "reset_token": "rst_7c1e...", "expires_in": 600 }` | Đặt mật khẩu mới |
| `ACCOUNT_UNLOCK` | `200` `$AuthTokens` — xóa `locked_until`, đặt lại số lần sai, đăng nhập luôn; ghi `system_logs ACCOUNT_REACTIVATED` | Storefront |

| Lỗi | Khi nào | Giao diện |
|---|---|---|
| `422 GNE-AUTH-4222` | Sai mã, `details.remaining_attempts` | "Mã không đúng. Còn 3 lần thử" |
| `422 GNE-AUTH-4221` | Sai lần thứ 5. `REGISTER` → hủy đăng ký; `LOGIN` → khóa 15 phút (`details.locked_until`); `PASSWORD_RESET` → khóa khôi phục 30 phút | "Đăng ký thất bại" / màn tạm khóa |
| `410 GNE-AUTH-4101` | Quá 5 phút | "Mã OTP đã hết hiệu lực" |

### 2.5 `POST /auth/sessions` — Đăng nhập bằng mật khẩu
UC-AUTH-02

```json
{ "email": "ban@email.com", "password": "Genie@123" }
```
`201` → `$AuthTokens` + `Set-Cookie: genie_rt=…`

| Lỗi | Khi nào | `details` |
|---|---|---|
| `401 GNE-AUTH-4011` | Sai email/mật khẩu (email không tồn tại trả cùng mã, không kèm `remaining_attempts`) | `{ "remaining_attempts": 4 }` |
| `401 GNE-AUTH-4012` | Tài khoản chỉ có Google / Zalo (`password = NULL`) — **không** tính là một lần sai; giao diện gợi ý Đăng nhập bằng Google / bằng mã email / Thiết lập mật khẩu | `{ "reason": "PASSWORD_NOT_SET", "provider": "google" }` |
| `423 GNE-AUTH-4230` | Sai 5 lần hoặc đang bị khóa | `{ "locked_until": "2026-06-08T14:37:00+07:00", "locked_by": "PASSWORD" }` (`locked_by` ∈ `PASSWORD, OTP`) — màn "Tài khoản tạm khoá" đếm ngược |
| `403 GNE-AUTH-4031` | Tài khoản bị đình chỉ (đình chỉ đã hết hạn thì tự mở lại) | `{ "reason": "...", "until": "..." }` |
| `429 GNE-RAT-4290` | Quá 10 lần / phút / IP | `Retry-After` |

Cookie: `genie_rt` — `HttpOnly; SameSite=Strict; Path=/api/v1/auth; Max-Age=604800`, `Secure` ở prod. Access token JWT HS256 15 phút, claim `sub`, `role`, `sid` (= mã phiên `family_id`), `jti`. Đăng nhập từ thiết bị / mạng lạ (90 ngày chưa thấy cùng trình duyệt + hệ điều hành và cùng dải IP /24) → email cảnh báo `NEW_DEVICE_LOGIN`.

### 2.6 `POST /auth/sessions/refresh` — Làm mới access token
Dùng cookie `genie_rt`. `200` → `$AuthTokens` **kèm `user`** (web tải lại trang chỉ còn cookie, cần biết ai đang đăng nhập — đã đổi so với bản trước) + cookie mới; token mới giữ cùng `family_id`, cập nhật `last_used_at`. Thiếu cookie / token hết hạn → `401 GNE-SEC-4010`. Token đã xoay vòng bị dùng lại: trong 10 giây ân hạn (hai tab cùng làm mới, hoặc trang tải lại khi chưa nhận cookie mới) vẫn `200` với token mới của **cùng phiên**, trừ khi phiên đã đăng xuất (`401`); quá 10 giây → thu hồi **mọi** phiên của người dùng (`REUSE_DETECTED`) + chặn access token cũ (`auth:revoked_before`), xóa cookie, `401 GNE-SEC-4010`.

### 2.7 `DELETE /auth/sessions/current` — Đăng xuất
UC-AUTH-11 · `Bearer` (access token hết hạn vẫn đăng xuất được bằng cookie). Thu hồi cả phiên theo `sid` (`USER_LOGOUT`), đưa `jti` vào `auth:denylist`, `204`, xóa cookie.

### 2.8 `POST /auth/password-resets` — Đặt mật khẩu mới
UC-AUTH-04

```json
{ "reset_token": "rst_7c1e...", "new_password": "NewPass@2026" }
```
`204`. Gỡ khóa đăng nhập tạm (nếu có), thu hồi mọi phiên đăng nhập cũ và chặn ngay access token cũ; ghi `PASSWORD_RESET` (tài khoản chưa có mật khẩu: `method = SETUP`); gửi email "Mật khẩu Genie Shop của bạn vừa được thay đổi". `reset_token` dùng một lần.

| Lỗi | Khi nào |
|---|---|
| `422 GNE-AUTH-4223` | Mật khẩu mới trùng mật khẩu gần nhất |
| `410 GNE-AUTH-4102` | `reset_token` hết hạn |

### 2.9 `GET /auth/oauth/{provider}/authorize` — Bắt đầu đăng nhập Google / Zalo
UC-AUTH-03 · `provider` ∈ `google, zalo`

Query: `next` (trang cần quay về sau khi đăng nhập, chỉ đường dẫn nội bộ). Callback **cố định** của web: `<web>/auth/oauth-callback` (trùng "Authorized redirect URI" khai ở Google Cloud Console) — không nhận `redirect_uri` từ client (chống open redirect). `302` tới trang đăng nhập của nhà cung cấp (Authorization Code + PKCE S256, có `state`, `nonce`; `state` lưu Redis 10 phút kèm `next`). Chưa cấu hình Google → `302` về callback `?error=GNE-SYS-5030`. Zalo dùng OAuth v4 (PKCE), không có `nonce` và `id_token`; chưa cấu hình `ZALO_APP_ID` thì trả lỗi như Google.

### 2.10 `POST /auth/oauth/{provider}/token` — Hoàn tất đăng nhập mạng xã hội
Web nhận `code` ở trang callback rồi gọi:

```json
{ "code": "4/0AX4XfW...", "state": "st_91ab" }
```
`200` + cookie `genie_rt`:
```json
{ "result": "LINKED", "tokens": { "...$AuthTokens": "..." }, "next": "/cart" }
```
`redirect_uri` (≤ 2048) nhận thêm cho tương thích, server **không dùng**: địa chỉ callback lấy từ `state` đã lưu.

Zalo không trả email, nên lần đầu đăng nhập trả `SIGNUP_REQUIRED`, **chưa** cấp phiên và không có cookie:
```json
{ "result": "SIGNUP_REQUIRED", "next": "/cart", "signup": { "token": "sgn_4c1f…", "provider": "ZALO", "name": "Trần Mai", "expires_in": 900 } }
```
Web hỏi email rồi gọi 2.10a.

`result` theo luồng `account-linking-google-login.md`: `LOGGED_IN` (đã liên kết từ trước — tìm theo `sub`), `LINKED` (gắn vào tài khoản cùng email), `CREATED` (tạo tài khoản mới, chưa có mật khẩu). Ảnh đại diện Google được tải về lưu Silo (`avatar-assets`); tên / ảnh chỉ điền khi hồ sơ đang trống. `state` dùng một lần.

| Lỗi | Khi nào |
|---|---|
| `403 GNE-AUTH-4032` | `email_verified = false` → không liên kết, tránh chiếm tài khoản |
| `403 GNE-AUTH-4031` | Tài khoản (đã liên kết / cùng email) đang bị đình chỉ |
| `403 GNE-AUTH-4033` | Tài khoản đã liên kết / cùng email là tài khoản nội bộ `STAFF` / `ADMIN` (kể cả nhân viên chờ kích hoạt — UC-ADM-01) → không gắn, không mở phiên; `details.provider` = `"Google"` / `"Zalo"`; câu báo chung "Tài khoản này hiện không thể tiếp tục với Google, vui lòng chọn tài khoản khác hoặc thử đăng nhập bằng mật khẩu." để không lộ tài khoản nội bộ; ghi `LOGIN_FAILED` lý do `INTERNAL_ACCOUNT` / `PENDING_STAFF_ACTIVATION`. `POST /me/identities/{provider}/authorize` và `POST /me/identities/{provider}` cũng trả mã này cho tài khoản nội bộ (thêm 2026-11-20, plan B1 D17) |
| `423 GNE-AUTH-4230` | Tài khoản đang bị khóa tạm |
| `409 GNE-AUTH-4092` | Tài khoản cùng email đã gắn một nhà cung cấp khác (mỗi tài khoản tối đa 1 nhà cung cấp) |
| `400 GNE-AUTH-4001` | `state` không có / hết hạn / là state liên kết; `nonce` / chữ ký `id_token` không hợp lệ |

### 2.10a `POST /auth/oauth/{provider}/signup` — Nhập email cho đăng ký bằng Zalo
UC-AUTH-03 · công khai · **Màn hình:** bước nhập email sau khi đăng nhập Zalo lần đầu

```json
{ "signup_token": "sgn_4c1f…", "email": "mai.tran@gmail.com" }
```
`signup_token` ≤ 200 ký tự, sống 15 phút; `email` ≤ 255. `202` → `$OtpChallenge` (`purpose = OAUTH_SIGNUP`), xác minh ở 2.3. Mã đúng → tạo tài khoản đã gắn Zalo, `201 $AuthTokens` + cookie `genie_rt`. Sai 5 lần thì hủy cả phiên đăng ký, phải đăng nhập Zalo lại. Không ghi gì vào PostgreSQL trước khi mã đúng.

| Lỗi | Khi nào |
|---|---|
| `400 GNE-AUTH-4001` | `signup_token` hết hạn / không đúng nhà cung cấp |
| `409 GNE-AUTH-4091` | Email đã có tài khoản Genie, `details { next_step: "LINK_FROM_ACCOUNT", provider }`. Không tự gộp vì Zalo không chứng minh được chủ email |
| `409 GNE-AUTH-4092` | Zalo này vừa được gắn vào tài khoản khác |
| `422 GNE-VAL-4220` | Email sai định dạng |

### 2.11 `POST /auth/staff-activations` — Nhân viên kích hoạt lời mời
UC-ADM-01 · Mở từ link trong email mời `{web}/auth/staff-activation?token=inv_…` (màn hình kích hoạt chưa có trong prototype nhưng bắt buộc để luồng "Mời nhân viên" chạy được). Mã lời mời dùng một lần, hạn 48 giờ, server chỉ lưu bản băm SHA-256 ở Redis `auth:staff_invite:{sha256}` (LUU_TRU).

**Bước 1 — xin OTP** (trang tự gọi khi mở link): `POST /auth/staff-activations/otp-challenges`
```json
{ "invitation_token": "inv_5d2a..." }
```
`202` → `$OtpChallenge` (`purpose = STAFF_ACTIVATION`, `masked_email` là email được mời). Gửi lại mã: `POST /auth/otp-challenges/{challenge_id}/resend` như 2.2. `410 GNE-AUTH-4103` khi mã lời mời sai / hết hạn / tài khoản không còn chờ kích hoạt.

**Bước 2 — kích hoạt:**
```json
{ "invitation_token": "inv_5d2a...", "challenge_id": "otp_8f3a...", "otp": "123456", "password": "Staff@2026" }
```
`201` → `$AuthTokens` (cookie refresh như đăng nhập); tài khoản `UNVERIFIED → ACTIVE`, mã lời mời bị xóa. `410 GNE-AUTH-4103` lời mời hết hạn; lỗi OTP như 2.3 (`GNE-AUTH-4101`, `4221`, `4222`); mật khẩu yếu `422 GNE-VAL-4220`.

---

## 3. Tài khoản của tôi — `/me`

Dùng chung cho khách, chủ shop (tài khoản shop chính là tài khoản người mua của chủ shop) và nhân viên.

### 3.1 `GET /me` — Ngữ cảnh phiên (header + sidebar)
**Màn hình:** Header Storefront (avatar, tên, badge chuông, badge giỏ, nút chat nổi), menu người dùng ("Chuyển đổi tài khoản" sang shop), sidebar Tài khoản (badge Thông báo / Kho Voucher / Shop theo dõi, dòng "Email và Google").

`200`:
```json
{
  "id": 20411,
  "role": "CUSTOMER",
  "full_name": "Trần Thị Mai",
  "avatar_url": null,
  "email": "mai.tran@gmail.com",
  "login_methods": { "password": true, "google": true, "zalo": false },
  "shop": { "id": 15, "name": "TechZone Official", "logo_url": null, "kyc_status": "VERIFIED" },
  "counters": {
    "cart_items": 11,
    "unread_notifications": 3,
    "unread_chats": 3,
    "available_vouchers": 12,
    "following_shops": 3
  }
}
```
`shop` = `null` khi chưa mở shop (ẩn mục chuyển tài khoản). Gọi một lần khi tải trang và ngay sau đăng nhập / làm mới token (web dựng `SessionUser` — plan AUTH D18); các bộ đếm cập nhật qua WebSocket (mục 13). Dữ liệu `shop`, `counters` do phân hệ khác cung cấp qua cổng đảo ngược (`AccountShopProvider`, `AccountCounterContributor`), mỗi số dùng lại câu đếm của màn tương ứng: `cart_items` = số dòng trong giỏ; `unread_notifications` = `summary.unread_count` của 9.1; `unread_chats` = `summary.unread_total` phía người mua; `available_vouchers` = tab "Tất cả" của Kho Voucher; `following_shops` = `summary.total` của trang theo dõi. Một nguồn lỗi thì số đó về `0`, các số khác vẫn trả. *(Đã hiện thực 2026-11-17 — `MeController`; `login_methods.zalo` thêm theo plan AUTH D23.)*

### 3.2 Hồ sơ cá nhân
UC-AUTH-08 · **Màn hình:** Tài khoản › Hồ sơ

#### `GET /me/profile`
```json
{
  "full_name": "Trần Thị Mai",
  "email": "mai.tran@gmail.com",
  "email_verified": true,
  "phone_number": "0901234567",
  "gender": "FEMALE",
  "date_of_birth": "1996-08-12",
  "bio": "Thích săn deal đồ công nghệ & mỹ phẩm",
  "preferred_language": "vi",
  "avatar_url": null,
  "deletion_request": null
}
```
`gender` ∈ `MALE, FEMALE, OTHER, PREFER_NOT_TO_SAY`. `deletion_request` khác `null` khi đang chờ xóa → hiện băng đỏ "Tài khoản sẽ được ẩn danh sau 30 ngày": `{ "requested_at": "...", "anonymize_at": "..." }`.

#### `PATCH /me/profile`
Gửi trường nào cập nhật trường đó.
```json
{
  "full_name": "Trần Thị Mai",
  "phone_number": "0901234567",
  "gender": "FEMALE",
  "date_of_birth": "1996-08-12",
  "bio": "...",
  "preferred_language": "en",
  "avatar_object_key": "tmp/user/20411/9c1f2a7e-….png"
}
```
`200` → hồ sơ đầy đủ như `GET`. `null` / không gửi = giữ nguyên; chuỗi rỗng ở `phone_number`, `bio` = xóa. Ảnh đại diện: JPG/PNG ≤ 1 MB (`422 GNE-VAL-4220` nếu vượt); `avatar_object_key` phải là khóa tạm của chính người gọi đã tải lên — server chuyển sang `user/{id}/{uuid}.{ext}` trong bucket `avatar-assets`, lưu URL công khai, xóa ảnh cũ sau khi commit. `full_name` rỗng, `date_of_birth` sau hôm nay, `preferred_language` ∉ `vi, en` → `422`.

#### `POST /me/email-change-requests` — Đổi email đăng nhập
**Màn hình:** Hồ sơ › Email › "Thay đổi" → modal "Đổi email đăng nhập" (email mới → mã gửi tới email mới → Xác nhận)
```json
{ "new_email": "mai.tran.work@gmail.com" }
```
`202` → `$OtpChallenge` (`purpose = EMAIL_CHANGE`, mã gửi tới **email mới**).

| Lỗi | Khi nào |
|---|---|
| `422 GNE-VAL-4220` | Email rỗng hoặc sai định dạng |
| `409 GNE-AUTH-4094` | Email mới đã thuộc tài khoản khác |
| `422 GNE-AUTH-4224` | Email mới trùng email hiện tại |
| `409 GNE-AUTH-4095` | Tài khoản chỉ có Google, chưa có mật khẩu → phải "Thiết lập mật khẩu" trước (giao diện hiện gợi ý thay vì mở modal) |
| `403 GNE-SEC-4030` | Tài khoản nội bộ (STAFF / ADMIN): email do quản trị viên cấp (mục 11.18), không tự đổi |

#### `POST /me/email-change-requests/{challenge_id}/confirm`
`{ "otp": "123456" }` → `200` `{ "email": "mai.tran.work@gmail.com", "email_verified": true }`. Email lưu dạng chữ thường. Trong cùng transaction: ghi `EMAIL_CHANGED` (địa chỉ cũ và mới đều che bớt), **thu hồi mọi phiên khác, giữ phiên đang dùng**. Sau commit: gửi email báo tới địa chỉ cũ. Hai người cùng xác nhận một email thì người sau nhận `409 GNE-AUTH-4094`. Liên kết Google giữ nguyên (nhận diện bằng `sub` — `users.oauth_provider_id`). Sai mã theo luật mục 0.7.

### 3.3 Liên kết đăng nhập
UC-AUTH-03 · **Màn hình:** Tài khoản › Liên kết đăng nhập; Seller › Cài đặt › Bảo mật (chip "Đăng nhập bằng")

#### `GET /me/login-methods`
```json
{
  "email": "mai.tran@gmail.com",
  "password": { "enabled": true },
  "identities": [ { "provider": "google", "email": "mai.tran@gmail.com", "display_name": "Mai Trần", "linked_at": "2026-03-02T10:00:00+07:00" } ]
}
```
`display_name` có với Zalo (không trả email), có thể `null`. `email`, `linked_at` của Google lấy từ bản ghi `OAUTH_LINKED` gần nhất trong `system_logs` (bảng `users` không lưu email Google). Mỗi tài khoản TLCN tối đa **một** nhà cung cấp.

#### `POST /me/identities/{provider}/authorize` — Bắt đầu liên kết *(bổ sung khi hiện thực)*
`Bearer` · gọi bằng XHR (trình duyệt chuyển hướng thẳng không mang access token). `200` `{ "authorize_url": "https://accounts.google.com/o/oauth2/v2/auth?..." }` — web chuyển trình duyệt tới URL này; `state` ghi kèm người đang đăng nhập nên chỉ đúng người đó hoàn tất được. Google quay về callback chung `/auth/oauth-callback`, web nhận ra ý định "liên kết" rồi gọi endpoint dưới.

#### `POST /me/identities/{provider}` — Liên kết Google
`provider` viết thường (`google`, `zalo`).
```json
{ "code": "4/0AX4XfW...", "state": "st_91ab" }
```
`201` → `GET /me/login-methods`; web quay về `/account/logins?linked=google`. Đã gắn đúng Google này → coi như thành công.

| Lỗi | Khi nào |
|---|---|
| `409 GNE-AUTH-4098` | **Email Google khác email tài khoản Genie** — một người = một tài khoản = một email (`details.account_email`); giao diện nhắc chọn đúng tài khoản Google |
| `409 GNE-AUTH-4092` | Tài khoản Google này đã gắn với người dùng khác, hoặc tài khoản đã gắn nhà cung cấp khác (`details.reason`) |
| `403 GNE-AUTH-4032` | Google trả `email_verified = false` |
| `400 GNE-AUTH-4001` | `state` không phải state liên kết của chính người gọi / hết hạn |

#### `DELETE /me/identities/{provider}` — Gỡ liên kết
Body bắt buộc nhập lại mật khẩu hiện tại (thao tác nhạy cảm — người mượn máy đang đăng nhập không gỡ được):
```json
{ "current_password": "Genie@123" }
```
`204`, ghi `OAUTH_UNLINKED`. `409 GNE-AUTH-4093` nếu đây là cách đăng nhập duy nhất (chưa có mật khẩu) — nút "Gỡ liên kết" bị khóa trên giao diện; `401 GNE-AUTH-4011` sai mật khẩu; tối đa 10 lần / phút (dùng chung bộ đếm với `POST /me/password/verify`, `429`). Chưa gắn provider này → coi như đã gỡ.

### 3.4 Mật khẩu
UC-AUTH-06 · **Màn hình:** Tài khoản › Đổi / Thiết lập mật khẩu; Seller › Cài đặt › Bảo mật; Admin › Tài khoản

#### `POST /me/password/verify` — Kiểm tra mật khẩu hiện tại khi đang gõ
```json
{ "password": "Genie@123" }
```
`200` `{ "valid": true }` — dòng "Chính xác / Không chính xác". Giới hạn 10 lần/phút.

#### `PUT /me/password` 🔐 `purpose = PASSWORD_CHANGE`
```json
{ "current_password": "Genie@123", "new_password": "NewPass@2026" }
```
- `current_password` **bắt buộc** khi `login_methods.password = true`; bỏ trống khi tài khoản chỉ có Google (Thiết lập mật khẩu lần đầu).
- Header OTP bước 2 (`X-OTP-Challenge-Id`, `X-OTP-Code`) được kiểm **sau** khi body hợp lệ (body sai không làm tiêu mã).
- `204`. Thu hồi mọi phiên **khác** phiên hiện tại (`revoked_reason = PASSWORD_CHANGED`), giữ phiên đang dùng; ghi `PASSWORD_CHANGED` (`method = CHANGE` / `SETUP`), gửi email cảnh báo.

| Lỗi | Khi nào |
|---|---|
| `401 GNE-AUTH-4011` | Mật khẩu hiện tại sai |
| `422 GNE-AUTH-4223` | Mật khẩu mới trùng mật khẩu hiện tại |
| `422 GNE-VAL-4220` | Không đủ độ mạnh |

### 3.5 OTP bước 2
#### `POST /me/otp-challenges`
```json
{ "purpose": "ACCOUNT_DELETION" }
```
`202` → `$OtpChallenge`. Một số `purpose` kiểm tra điều kiện **trước khi gửi mã**, để màn hình báo lỗi ngay:

| `purpose` | Điều kiện | Lỗi |
|---|---|---|
| `ACCOUNT_DELETION` | Không còn đơn đang xử lý; chủ shop: ví và ký quỹ không còn tiền | `409 GNE-USR-4091`, `details` có một hay nhiều khóa: `active_order_codes: ["TR-20260608-000044", …]`, `wallet_balance: 250000` (gồm phần đang chờ rút), `escrow_held: 190000` |
| `PAYOUT_ACCOUNT_DELETE` | Không có lệnh rút đang chờ | `409 GNE-WAL-4091` |
| `WITHDRAWAL` | Đã có tài khoản nhận tiền xác minh | `403 GNE-WAL-4032` |

#### `POST /me/otp-challenges/{challenge_id}/resend`
`202` → `$OtpChallenge`.

### 3.6 Thiết bị đăng nhập
UC-AUTH-11 · **Màn hình:** Tài khoản › Thiết bị đăng nhập; Admin › Tài khoản › Phiên đăng nhập

#### `GET /me/sessions`
```json
[
  { "id": 501, "device_name": "Windows PC · Chrome 126", "device_type": "DESKTOP", "location": "TP. Hồ Chí Minh, VN", "ip_address": "113.161.40.12", "last_active_at": "2026-06-22T09:40:00+07:00", "is_current": true },
  { "id": 498, "device_name": "iPhone 15 · Genie App", "device_type": "MOBILE", "location": "TP. Hồ Chí Minh, VN", "ip_address": "171.244.10.5", "last_active_at": "2026-06-22T07:40:00+07:00", "is_current": false }
]
```
`device_type` ∈ `DESKTOP, MOBILE, TABLET`. Nguồn: bảng `refresh_tokens` còn hiệu lực — mỗi phiên (`family_id`) một dòng, lấy token mới nhất; `id` = `family_id` (ổn định qua các lần xoay vòng); `device_name` / `device_type` suy từ User-Agent; `last_active_at` = `last_used_at` (hoặc `created_at`); `location` hiện trả `null` (chưa có GeoIP — DATN); phiên hiện tại đứng đầu.

#### `DELETE /me/sessions/{id}` — Đăng xuất một thiết bị
`204`. `409 GNE-AUTH-4097` nếu `id` là phiên hiện tại (dùng `DELETE /auth/sessions/current`) — giao diện không hiện nút này ở dòng "Thiết bị hiện tại".

#### `DELETE /me/sessions?scope=others` — Đăng xuất tất cả thiết bị khác
`204`. Chỉ thu hồi refresh token của các phiên khác (ghi `SESSION_REVOKED`); access token đã cấp trên máy khác tự hết hạn trong ≤ 15 phút.

### 3.7 Xóa tài khoản
UC-AUTH-10 · **Màn hình:** Tài khoản › Hồ sơ › "Xóa tài khoản"

Luồng: `POST /me/otp-challenges {purpose: ACCOUNT_DELETION}` (nếu còn đơn đang xử lý → `409` kèm danh sách đơn, modal hiện danh sách) → nhập OTP →

#### `PUT /me/deletion-request` 🔐 `purpose = ACCOUNT_DELETION`
Không body. `200`:
```json
{ "requested_at": "2026-06-22T09:45:00+07:00", "anonymize_at": "2026-07-22T09:45:00+07:00" }
```
Kiểm lại điều kiện chặn (đơn phát sinh trong lúc nhập mã vẫn bị chặn `409 GNE-USR-4091`); ghi `users.deletion_requested_at`, `ACCOUNT_DELETION_REQUESTED`; **đăng xuất các thiết bị khác, giữ phiên hiện tại** (để khách thấy băng đỏ và nút hủy); email "Tài khoản sẽ được ẩn danh vào ngày …" kèm nút Giữ lại tài khoản. Đã có yêu cầu → trả lại yêu cầu cũ (không tính lại 30 ngày). Trong 30 ngày vẫn đăng nhập được. Cron 02:30 hằng ngày ẩn danh tài khoản quá hạn (LLD 10).

#### `DELETE /me/deletion-request` — Hủy yêu cầu xóa (trong 30 ngày)
`204`, ghi `ACCOUNT_DELETION_CANCELLED`. Không có yêu cầu → vẫn `204`.

### 3.8 Sổ địa chỉ
UC-AUTH-09 · **Màn hình:** Tài khoản › Địa chỉ; modal "Địa chỉ của tôi" ở Thanh toán

| Method & Path | Mô tả | Body | Phản hồi |
|---|---|---|---|
| `GET /me/addresses` | Danh sách, mặc định đứng đầu | — | `200` `$Address[]` |
| `POST /me/addresses` | Thêm | `$AddressInput` | `201` `$Address` |
| `PUT /me/addresses/{id}` | Sửa toàn bộ | `$AddressInput` | `200` `$Address` |
| `PATCH /me/addresses/{id}` | Đặt mặc định | `{ "is_default": true }` | `200` `$Address` |
| `DELETE /me/addresses/{id}` | Xóa (mềm) | — | `204`; `409 GNE-USR-4092` nếu là địa chỉ mặc định |

`$AddressInput`:
```json
{
  "recipient_name": "Nguyễn Văn A",
  "phone_number": "0901234567",
  "province_id": 79,
  "ward_code": "26740",
  "address_line": "25 Nguyễn Huệ",
  "delivery_note": "Gần cổng ĐH NEU, gửi phòng bảo vệ",
  "label": "HOME",
  "is_default": false
}
```
Luật: SĐT `^0\d{9,10}$`; đủ tỉnh + phường và phường phải thuộc tỉnh (sai → `422 GNE-VAL-4220`, `details.field = ward_code`); `address_line` không rỗng. Địa chỉ đầu tiên tự thành mặc định.
`delivery_note` (không bắt buộc, ≤ 200 ký tự, plan AUTH D27): ghi chú cho người giao hàng — server cắt / gộp khoảng trắng, rỗng → `null`; chụp vào địa chỉ của đơn và gửi vào `note` khi tạo vận đơn GHN. Khác `buyer_note` (lời nhắn cho shop theo từng đơn).
**Không lưu trùng** (plan AUTH D26): đã có địa chỉ khác (chưa xóa) cùng `province_id` + `ward_code` + `phone_number` + `address_line` (so sau khi bỏ dấu, chữ thường, bỏ dấu câu, gộp khoảng trắng) → `409 GNE-USR-4093`, `details.existing_address_id`. Tên người nhận và `label` không tính; `PUT` giữ nguyên chính nó vẫn lưu được.

### 3.9 Đơn vị hành chính (2 cấp) & định vị
**Màn hình:** bộ chọn Tỉnh → Phường (2 tab + ô tìm nhanh) ở form địa chỉ khách, địa chỉ lấy hàng của shop, nút "Dùng vị trí hiện tại (GPS)".

| Method & Path | Phản hồi |
|---|---|
| `GET /public/regions/provinces` | `$Region[]` |
| `GET /public/regions/provinces/{province_id}/wards` | `[{ "code": "26740", "name": "Phường Sài Gòn" }]` |
| `GET /public/regions/reverse-geocode?lat=10.7769&lng=106.7009` | `{ "province": $Region, "ward": {code,name}, "address_line": "72 Lê Thánh Tôn" }` — cấp không khớp được thì `null` |

Ô "Tìm nhanh" lọc phía client, không phân biệt dấu (danh sách nhỏ, cache 24 giờ). Nguồn GHN: `GET /v3/master-data/province/all`, `GET /v3/master-data/ward/all-by-province-id` (header `Token` + `ShopId`).

### 3.10 Sản phẩm yêu thích
UC-CAT-08 · **Màn hình:** nút tim trên `$ProductCard` và trang chi tiết; Tài khoản › Sản phẩm yêu thích

#### `GET /me/wishlist/product-ids` — Tập ID để tô tim
`200` `[2, 13]`. Gọi một lần khi tải trang, client giữ trong bộ nhớ.

#### `GET /me/wishlist?cursor&limit=20`
```json
[
  { "product_id": 2, "name": "Đồng hồ thông minh Watch S2 màn AMOLED, đo SpO2", "image_url": "...", "price": 690000, "default_variant_id": 201, "is_purchasable": true }
]
```
`summary.total` cho tiêu đề "Sản phẩm yêu thích (2)". `is_purchasable = false` khi shop đang nghỉ, shop bị đình chỉ hoặc chưa xác minh, sản phẩm hết bán → khóa nút "Thêm vào giỏ" (nút gọi `POST /me/cart/items` với `default_variant_id`).
- `price` = giá thấp nhất trong các SKU chưa xóa (không có SKU → `base_price`); `default_variant_id` = SKU **còn tồn** rẻ nhất (hết hàng → SKU đầu tiên; không có SKU → `null`); `image_url` = ảnh chính của gallery chung.
- `is_purchasable` = sản phẩm `PUBLISHED` **và** còn ít nhất một SKU có tồn **và** shop không nghỉ **và** shop còn bán (chủ shop `ACTIVE`, hồ sơ `VERIFIED`). Sản phẩm đã thích rồi mới bị ẩn / khóa vẫn hiện trong danh sách (để bỏ thích).
- `product_slug` (bổ sung): slug sinh từ tên — web dựng link `/p/{slug}-{id}` (cùng quy tắc `slugify` của web).
- `PUT` sản phẩm không tồn tại / không `PUBLISHED` → `404 GNE-CAT-4042`. `product-ids` trả tối đa 1.000 ID mới nhất; `limit` của danh sách 1–50.

#### `PUT /me/wishlist/{product_id}` — Thích (idempotent) · `204`
#### `DELETE /me/wishlist/{product_id}` — Bỏ thích · `204`

### 3.11 Shop đang theo dõi
UC-SOC-06 · **Màn hình:** nút Theo dõi ở trang Shop & trang chi tiết; Tài khoản › Shop đang theo dõi

#### `GET /me/following/shop-ids` → `200` `[15, 17, 12]`
#### `GET /me/following?cursor&limit=20`
```json
[ { "shop": { "id": 15, "name": "TechZone Official", "logo_url": null, "is_mall": true }, "rating_avg": 4.9, "follower_count": 128000 } ]
```
`summary.total` cho "Shop đang theo dõi (3)".
- `shop_id` = `vendor_profiles.id` (cùng id trả ở 9.2 sau khi mở shop) — không phải `users.id` của chủ shop.
- Theo dõi được khi shop `kyc_status = VERIFIED` **và** tài khoản chủ shop `ACTIVE`, ngược lại `404 GNE-SYS-4040`; theo dõi shop của chính mình → `409 GNE-SOC-4095`. Shop đã theo dõi rồi mới bị khóa vẫn hủy được và **không** hiện trong danh sách / `shop-ids` / `summary.total`.
- `PUT` / `DELETE` idempotent; `follower_count` chỉ cộng / trừ khi dòng theo dõi thật sự được thêm / xóa (cùng transaction, không âm). `limit` 1–50; `shop-ids` tối đa 1.000.

#### `PUT /me/following/{shop_id}` · `204` — cộng `follower_count`
#### `DELETE /me/following/{shop_id}` · `204`

### 3.12 Thông báo
UC-NOT-01, UC-NOT-05 · **Màn hình:** chuông + panel 5 tin ở header Storefront / Seller / Admin; Tài khoản › Thông báo (tab Tất cả / Đơn hàng / Khuyến mãi / Hệ thống / Chat, "Xem thêm"); modal "Chi tiết thông báo"

Một endpoint cho mọi vai trò: khách nhận thông báo cá nhân + thông báo sàn; chủ shop nhận thêm thông báo của shop; nhân viên nhận `admin_notifications`.

#### `GET /me/notifications?category=ORDER&cursor&limit=5`
`category` ∈ `ORDER, PROMOTION, SYSTEM, CHAT` (bỏ trống = tất cả).
```json
[
  {
    "id": "ntf_884",
    "category": "ORDER",
    "type": "ORDER_STATUS_CHANGED",
    "title": "Đơn TR-20260608-000044 đang giao",
    "body": "GHN đang trung chuyển đến kho HCM, dự kiến giao 11/06.",
    "created_at": "2026-06-22T08:00:00+07:00",
    "is_read": false,
    "link": { "type": "ORDER", "id": 44 }
  },
  {
    "id": "pn_1047",
    "category": "SYSTEM",
    "type": "PLATFORM_ANNOUNCEMENT",
    "title": "Genie nâng cấp hệ thống 02:00 – 04:00",
    "body": "Một số dịch vụ có thể gián đoạn…",
    "created_at": "2026-06-18T09:00:00+07:00",
    "is_read": true,
    "link": { "type": "PLATFORM_NOTIFICATION", "id": 1047 }
  }
]
```
- `id` có tiền tố nguồn: `ntf_` (bảng `notifications`), `pn_` (`platform_notifications`), `an_` (`admin_notifications`).
- `type` là chuỗi: dòng `ntf_` dùng `NotificationType`, dòng `pn_` là `PLATFORM_ANNOUNCEMENT`, dòng `an_` của nhân viên dùng `AdminNotificationType` (`SYSTEM_ALERT, NEW_ORDER, USER_APPROVAL, WITHDRAW_REQUEST, ESCROW_DISCREPANCY` — ENTITY.md Phụ lục A).
- `category` cố định theo `type` (server tính, không lưu): **ORDER** = `ORDER_STATUS_CHANGED, PAYMENT_SUCCESS, PAYMENT_FAILED, REFUND_PROCESSED, NEW_ORDER_FOR_VENDOR, ESCROW_RELEASED, WALLET_CREDITED, REVIEW_REPLIED` (shop phản hồi đánh giá — `link.type = PRODUCT`, v1.13) · **PROMOTION** = `NEW_PLATFORM_VOUCHER, NEW_VENDOR_VOUCHER, FLASH_SALE_REMINDER` · **CHAT** = `CHAT_MESSAGE` (tin nhắn mới khi người nhận không trực tuyến — một thông báo chưa đọc / hội thoại) · **SYSTEM** = `SYSTEM_ALERT, KYC_APPROVED, KYC_REJECTED, NEW_DEVICE_LOGIN, PRODUCT_APPROVED, PRODUCT_REJECTED` + mọi dòng `pn_`, `an_`.
- Mỗi phần tử có thêm `image_url` (ảnh banner của thông báo sàn / ảnh minh họa, có thể `null`). Thông báo sàn có thêm `content_html` (HTML **đã lọc** phía server) cho modal chi tiết.
- `link.type` ∈ `ORDER, VOUCHER_WALLET, SECURITY, HOME, PLATFORM_NOTIFICATION, PRODUCT, SELLER_PRODUCT, SELLER_CATALOG, KYC, WITHDRAWAL, CONVERSATION, ADMIN_KYC_QUEUE, ADMIN_PRODUCT_QUEUE, ADMIN_WITHDRAWALS` — client đổi thành route (`SELLER_PRODUCT` = form sửa sản phẩm `id` ở kênh người bán, `SELLER_CATALOG` = Danh mục toàn sàn, `CONVERSATION` = mở khung chat hội thoại `id`). `link` = `null` thì chỉ mở modal chi tiết.
- **Phân trang cursor gộp 3 nguồn**: sắp `(thời điểm DESC, nguồn, id DESC)` — thời điểm = `created_at` (`ntf_`, `an_`) hoặc lúc phát (`pn_`); `limit` 1–50 (mặc định 20); `pagination.next_cursor` chuỗi mờ, cursor hỏng → `422 GNE-VAL-4220`.
- `summary.unread_count` = tổng chưa đọc của cả 3 nguồn (không phụ thuộc `category`) cho chuông + dòng "Bạn có 3 thông báo chưa đọc".
- Thông báo sàn (`pn_`) chỉ hiện cho tài khoản `CUSTOMER` / `VENDOR` thuộc đối tượng (`ALL` = cả hai; `CUSTOMER`; `VENDOR`; `SPECIFIC_USERS`), đã phát, phát **sau** lúc tài khoản được tạo. STAFF / ADMIN không nhận `pn_`.
- Dòng `an_` (hộp thư chung của đội vận hành) chỉ hiện cho STAFF / ADMIN có quyền tương ứng: `USER_APPROVAL` ↔ `REVIEW_KYC`, `WITHDRAW_REQUEST` ↔ `PROCESS_PAYOUT`, `NEW_ORDER` / `ESCROW_DISCREPANCY` ↔ `VIEW_FINANCE`, `SYSTEM_ALERT` ↔ mọi nhân viên. Trạng thái đọc của `an_` **dùng chung**: một người đọc thì cả đội thấy đã đọc.

#### `PATCH /me/notifications/{id}` — Đánh dấu đã đọc
`{ "is_read": true }` → `204` (gọi lại vẫn `204`). `{ "is_read": false }` → `422 GNE-VAL-4220` (không hỗ trợ đánh dấu chưa đọc). `id` sai định dạng, của người khác, `pn_` không thuộc đối tượng hoặc `an_` không đủ quyền → `404 GNE-SYS-4040`. Sau khi đánh dấu, server gửi `NOTIFICATIONS_READ` (mục 13) cho chính người đó để các tab / thiết bị khác cập nhật chuông.

#### `POST /me/notifications/mark-all-read`
`{ "category": null }` → `204` — `category` ∈ `ORDER, PROMOTION, SYSTEM, CHAT` hoặc `null` (tất cả); chỉ đánh dấu các thông báo thuộc nhóm đó (gồm `pn_` khi nhóm `SYSTEM` / `null`).

### 3.13 Điểm Genie
UC-PRO-08, UC-PRO-09 · **Màn hình:** Tài khoản › Điểm Genie (số dư, "150 Điểm sắp hết hạn trong 30 ngày", điểm danh 7 ngày, lịch sử, "Đổi quà")

#### `GET /me/coins`
```json
{
  "balance": 1250,
  "expiring_soon": { "amount": 150, "within_days": 30 },
  "check_in": {
    "streak_days": 3,
    "checked_in_today": false,
    "next_check_in_at": "2026-06-23T00:00:00+07:00",
    "rewards": [100, 100, 100, 100, 100, 100, 1000]
  }
}
```
`rewards[i]` = số Điểm của ngày thứ `i+1` trong chuỗi 7 ngày. `streak_days` = `((chuỗi liên tiếp − 1) mod 7) + 1` khi hôm nay hoặc hôm qua có điểm danh, ngược lại `0` (sau ngày thứ 7 quay về ô 1). "Ngày" theo giờ Việt Nam; `next_check_in_at` = 00:00 hôm sau. `expiring_soon` = phần còn lại (FEFO) của các lô hết hạn trong 30 ngày tới, `null` khi không có.

#### `POST /me/coins/check-ins` — Điểm danh
`201` `{ "reward": 100, "balance": 1350, "streak_days": 4 }`. `409 GNE-PRO-4091` đã điểm danh hôm nay.

#### `GET /me/coins/transactions?cursor&limit=20`
```json
[ { "id": 7781, "type": "ORDER_CASHBACK", "description": "Hoàn điểm đơn TR-20260608-000041", "amount": 120, "created_at": "2026-06-08T10:00:00+07:00" } ]
```
`type` ∈ `CHECK_IN, ORDER_CASHBACK, REVIEW_BONUS, USED_AT_CHECKOUT, ORDER_REFUND, VOUCHER_REDEEM, EXPIRED` (`EXPIRED` = Điểm của lô quá 12 tháng bị trừ — cron 00:15 hằng ngày); `amount` âm khi tiêu.

#### `GET /public/coin-rewards` — Danh mục quà đổi Điểm
```json
[ { "id": 1, "coin_cost": 500, "voucher_value": 5000, "min_order_value": 50000 } ]
```

#### `POST /me/coins/redemptions` — Đổi Điểm lấy voucher
`{ "reward_id": 1 }` → `201` `{ "voucher": $Voucher, "balance": 750 }`. `422 GNE-PRO-4222` không đủ Điểm (`details: {balance, required, missing}`); `409 GNE-PRO-4092` voucher đang có trong Kho (hoặc đã dùng hết lượt / người — `details.reason = "USAGE_LIMIT_REACHED"`); `404` quà không tồn tại. Danh mục quà là cấu hình `genie.coin.rewards` (`{id, coin-cost, voucher-code}`) trỏ tới voucher sàn — quà có voucher đã tắt / hết hạn tự ẩn.

### 3.14 Kho voucher
UC-PRO-03 · **Màn hình:** Tài khoản › Kho Voucher (tab Tất cả / Voucher Sàn / Voucher Shop / Freeship; "Xem lịch sử voucher" với tab Hết hiệu lực / Đã sử dụng; nhập mã để lưu; xóa; modal chi tiết)

#### `GET /me/vouchers?state=AVAILABLE&type=SHOP&page&size=20`
- `state` ∈ `AVAILABLE` (gồm cả `UPCOMING`), `USED`, `EXPIRED`; `type` ∈ `PLATFORM, SHOP, FREESHIP`; bỏ `type` = tất cả.
- `200` `$Voucher[]` + `summary.counts: { "ALL": 13, "PLATFORM": 7, "SHOP": 5, "FREESHIP": 2 }` (đếm theo `state` đang xem). Sắp: dùng được trước, sắp hết hạn trước. `state = USED` kèm `used_order_code`.
- Modal chi tiết dùng luôn dữ liệu trong danh sách (không có endpoint chi tiết riêng).

#### `POST /me/vouchers` — Lưu voucher
Từ nút "Lưu" (trang chủ, trang shop, chiến dịch) hoặc ô nhập mã:
```json
{ "code": "GENIE30K" }
```
hoặc `{ "voucher_id": 1 }`. `201` `$Voucher` (`is_saved = true`). Mã không phân biệt hoa thường. Lưu được cả voucher **sắp diễn ra**.

| Lỗi | Khi nào |
|---|---|
| `404 GNE-VCH-4041` | "Mã voucher không tồn tại hoặc đã hết hạn." — cả khi voucher đã kết thúc / đã tắt, là **quà đổi Điểm** (chỉ nhận qua 3.13), hoặc shop của voucher không còn hoạt động |
| `409 GNE-VCH-4091` | "Voucher đã được lưu trước đó"; đã dùng đủ lượt / người → `details.reason = "USAGE_LIMIT_REACHED"` |
| `403 GNE-ORD-4031` | Tài khoản nội bộ (STAFF / ADMIN) — Kho voucher là chức năng mua hàng |

#### `DELETE /me/vouchers/{voucher_id}` — Xóa khỏi kho · `204` (idempotent — không có trong kho vẫn `204`)

---

## 4. Tải tệp — Uploads

### 4.1 `POST /uploads/presigned-urls`
**Dùng ở:** ảnh đại diện, ảnh/video/giấy tờ sản phẩm, ảnh phân loại, ảnh trong mô tả, logo/ảnh bìa shop, ảnh/video đánh giá, bằng chứng trả hàng, ảnh chat, hồ sơ KYC, banner, ảnh thông báo sàn.

```json
{ "purpose": "PRODUCT_IMAGE", "file_name": "tai-nghe.webp", "content_type": "image/webp", "content_length": 482113 }
```
`201`:
```json
{ "upload_url": "https://s3.genie.vn/product-media/tmp/...?X-Amz-Signature=...", "method": "PUT", "headers": { "Content-Type": "image/webp" }, "object_key": "tmp/product-media/vendor/15/2f1c.webp", "expires_at": "2026-06-08T14:37:00+07:00" }
```

| `purpose` | Bucket | MIME | Tối đa | Ai được xin |
|---|---|---|---|---|
| `AVATAR` | `avatar-assets` | jpeg, png | 1 MB | mọi người dùng |
| `SHOP_LOGO` / `SHOP_COVER` | `avatar-assets` | jpeg, png | 1 MB / 2 MB | VENDOR |
| `PRODUCT_IMAGE`, `VARIANT_IMAGE`, `DESCRIPTION_IMAGE` | `product-media` | jpeg, png, webp | 5 MB | VENDOR |
| `PRODUCT_VIDEO` | `product-media` | mp4 | 30 MB | VENDOR |
| `PRODUCT_DOCUMENT` | `product-docs` (riêng tư) | pdf, doc(x), xls(x) — **không nhận ảnh** | 10 MB | VENDOR |
| `REVIEW_IMAGE` / `REVIEW_VIDEO` | `review-media` | jpeg, png / mp4 | 5 MB / 30 MB | mọi người đăng nhập — quyền thật kiểm ở `POST /me/reviews` (chỉ nhận `tmp/` của chính người gửi; hiện thực plan C7) |
| `REFUND_EVIDENCE` | `refund-evidence` (riêng tư) | jpeg, png, webp, mp4 | 10 MB | CUSTOMER, VENDOR (v1.14 hiện thực — khóa chính thức `refund/{id}/{customer\|vendor}/…`, xem qua link ký 10 phút) |
| `CHAT_IMAGE` | `chat-media` (riêng tư) | image/* | 5 MB | CUSTOMER, VENDOR |
| `KYC_DOCUMENT` | `kyc-dossiers` (mã hóa) | pdf, jpeg, png | 10 MB, ảnh ≥ 20 KB | VENDOR |
| `BANNER_IMAGE`, `NOTIFICATION_IMAGE` | `content-assets` | jpeg, png, webp | 5 MB | STAFF (`MANAGE_VOUCHER` / `MANAGE_PLATFORM_NOTIFICATION`) |

Sai MIME/kích thước → `422 GNE-VAL-4220` ngay khi xin URL; server kiểm tra lại khi nhận `object_key` (`statObject`). URL hết hạn sau 15 phút (KYC 10 phút) → `GNE-MINIO-5003` khi PUT, xin URL mới. URL được ký theo tên miền công khai `PUBLIC_S3_URL` (`https://s3.genie.vn`, Nginx → Silo).

**Hiện thực (2026-11-16):** đã có `purpose = AVATAR` (bucket `avatar-assets`, `image/jpeg`, `image/png`, 1 MB); khóa tạm thật dạng `tmp/user/{userId}/{uuid}.{ext}` → khóa chính thức `user/{userId}/{uuid}.{ext}`. Các `purpose` khác do từng phân hệ thêm vào `UploadPurpose` khi làm. **2026-11-18 (Mở shop & KYC):** `KYC_DOCUMENT` (`kyc-dossiers` riêng tư, ảnh ≥ 20 KB — nhỏ hơn → `422 {min_bytes}`, link 10 phút, chỉ VENDOR; backend mã hóa AES-256-GCM khi nộp hồ sơ, bản rõ không ở khóa chính thức — ADR 0011), `SHOP_LOGO` / `SHOP_COVER` (`avatar-assets`, chỉ VENDOR, lưu vào `vendor/{shop_id}/{logo|cover}/…`). **2026-11-27 (Chat):** `CHAT_IMAGE` (`chat-media` riêng tư, JPEG / PNG / WebP ≤ 5 MB, mọi người đã đăng nhập; khóa chính thức `conversation/{id}/{uuid}.{ext}`, chỉ đọc qua link ký 10 phút). **2026-11-26 (Thông báo sàn):** `NOTIFICATION_IMAGE` (`content-assets` công khai, JPEG / PNG / WebP ≤ 5 MB, quyền `MANAGE_PLATFORM_NOTIFICATION`; khóa chính thức `notice/{id}/{uuid}.{ext}`). Kho tệp là **Silo** (`pgsty/silo`, fork cộng đồng của MinIO, cùng API S3 — ADR 0009); tên mã lỗi `GNE-MINIO-5003` giữ nguyên để không đổi hợp đồng.

---

## 5. Danh mục, sản phẩm, shop, trang chủ — `/public`

### 5.1 `GET /public/categories` — Cây danh mục
UC-CAT-01 · **Màn hình:** hàng danh mục dưới header, bộ lọc "Theo danh mục", chip danh mục con ở trang danh mục, ô chọn ngành hàng (Mở shop), bộ chọn danh mục 3 cấp ở form sản phẩm (Seller)

```json
[
  {
    "id": 1, "name": "Điện tử", "slug": "dien-tu", "icon": "zap",
    "children": [
      { "id": 11, "name": "Máy tính & Laptop", "slug": "may-tinh-laptop", "icon": "laptop",
        "children": [ { "id": 111, "name": "Bàn phím", "slug": "ban-phim", "icon": null, "children": [] } ] }
    ]
  }
]
```
Chỉ danh mục đang hiển thị; ẩn danh mục cha thì cả nhánh con bị ẩn theo. Sắp theo `display_order` (trống xếp cuối) → tên → `id`. `icon` luôn có mặt (`null` khi chưa đặt). Cache Redis 1 giờ (`catalog:categories:all`), xóa ngay sau khi Admin đổi cây (sau commit); header `Cache-Control: public, max-age=300`. Không cần đăng nhập. *(hiện thực plan B2, 2026-11-22)*

### 5.2 `GET /public/categories/{slug}` — Đầu trang danh mục
**Màn hình:** trang danh mục (tiêu đề, mô tả, tổng số sản phẩm, chip danh mục con, breadcrumb)

```json
{
  "id": 1, "name": "Điện tử", "slug": "dien-tu", "icon": "zap",
  "description": "Smartphone, laptop, tai nghe, camera và phụ kiện công nghệ chính hãng.",
  "parent_id": null,
  "breadcrumb": [ { "id": 1, "name": "Điện tử", "slug": "dien-tu" } ],
  "children": [ { "id": 11, "name": "Máy tính & Laptop", "slug": "may-tinh-laptop" } ],
  "product_count": 1284
}
```
`breadcrumb` đi từ gốc tới chính danh mục; `children` chỉ gồm con đang hiển thị; `product_count` = số sản phẩm `PUBLISHED` của cả nhánh (cache 10 phút). `description`, `parent_id` luôn có mặt (có thể `null`). `404 GNE-CAT-4041` nếu slug không có / đã ẩn / thuộc nhánh bị ẩn.

### 5.3 `GET /public/products` — Tìm kiếm & lọc sản phẩm
UC-CAT-02, UC-CAT-05, UC-CAT-16 · **Màn hình:** Kết quả tìm kiếm (toàn sàn / trong shop), lưới trang danh mục, lưới & tab trang Shop (Tất cả / Mới nhất / Bán chạy / theo danh mục), "Có thể bạn quan tâm" khi không có kết quả, sản phẩm của trang chiến dịch, ô chọn sản phẩm làm đích banner (Admin)

| Query | Kiểu | Mô tả |
|---|---|---|
| `q` | string | Từ khóa (tên, thương hiệu, mô tả — `tsvector` + `unaccent`) |
| `shop_id` | int64 | Tìm trong shop |
| `category_id` | int64 | Gồm cả danh mục con |
| `brand_ids` | int64[] | `brand_ids=3,7` |
| `province_ids` | int[] | "Nơi bán" (tỉnh kho lấy hàng của shop) |
| `price_min`, `price_max` | int | VND |
| `rating_min` | int | 3, 4, 5 |
| `is_mall` | bool | "Shop Chính Hãng" |
| `free_shipping` | bool | "Miễn phí vận chuyển" |
| `has_shop_voucher` | bool | "Shop có voucher" — shop có ít nhất một voucher `SHOP` đang dùng được: `is_active`, `valid_from ≤ now < valid_to`, `used_count < usage_limit`, chưa hết ngân sách (`budget` NULL hoặc `total_discount_used < budget`); voucher `PLATFORM` / `FREESHIP` không tính, không xét đơn tối thiểu (plan 2026-11-24 D5). Danh sách shop cache 60 giây → voucher mới / vừa hết hạn phản ánh trong ≤ 60 giây (D6) |
| `attr.{code}` | string[] | Lọc thuộc tính có `is_filterable` — chỉ khi đã chọn đúng 1 danh mục, vd. `attr.warranty=12 tháng` |
| `discount_min` | int | % giảm tối thiểu (trang chiến dịch cấu hình ở frontend) |
| `sort` | enum | `RELEVANCE` (mặc định khi có `q`), `NEWEST`, `BEST_SELLING`, `PRICE_ASC`, `PRICE_DESC` |
| `include_facets` | bool | Trả thêm khối `facets` cho sidebar bộ lọc |
| `page`, `size` | int | Mặc định `size=20` |

`200` → `$ProductCard[]` + `pagination` (dùng `total_items` cho "**12** sản phẩm" / "Xem 12 sản phẩm"), và khi `include_facets=true`:
```json
"summary": {
  "facets": {
    "brands": [ { "id": 3, "name": "Sony", "count": 2 } ],
    "locations": [ { "province_id": 202, "name": "TP. HCM", "count": 9 } ],
    "attribute": { "code": "warranty", "name": "Bảo hành", "values": [ { "value": "12 tháng", "count": 4 } ] }
  }
}
```
`facets.attribute` = `null` khi chưa chọn đúng một danh mục.
- `facets.attribute` = thuộc tính `is_filterable` đầu tiên (theo `display_order`) của danh mục đang chọn; danh mục đó không khai thì lấy của **ngành cha gần nhất**; `facets.has_shop_voucher_supported = false` khi chưa có voucher shop (bộ lọc `has_shop_voucher` bị bỏ qua). **Hiện thực 2026-11-24:** module promotion đã cài cổng → luôn `true`; không shop nào có voucher thì lọc ra 0 sản phẩm. Web chỉ hiện ô "Shop có voucher" khi cờ này `true` (D7).
- Facet đếm theo kiểu *disjunctive* (facet thương hiệu không áp chính bộ lọc thương hiệu); khi từ khóa phải bù gõ sai (tầng trigram) thì facet đếm trên đúng tập kết quả.
- `original_price` = `base_price` khi lớn hơn giá thấp nhất của SKU, ngược lại `null`; `discount_min` lọc theo công thức này.
- Tìm theo chữ: full-text tiền tố (`tsvector` có trọng số + `unaccent`), dưới 5 kết quả thì bù bằng trigram `word_similarity ≥ 0,4` (ngưỡng 0,4 — đo 2026-11-19: lỗi gõ thật ≥ 0,42, mức 0,30 là khớp nhầm "ao thun" ↔ "…thể thao…"); `sort` khác `RELEVANCE` vẫn áp lên tập kết quả này. "Xu hướng" (5.4b) gộp biến thể chỉ khác dấu, hiển thị bản có dấu. Trang tối đa 100, `size` tối đa 60.

### 5.4 `GET /public/search/suggestions?q=tai` — Gợi ý khi gõ
UC-CAT-04 · **Màn hình:** dropdown ô tìm kiếm header (từ 2 ký tự, debounce 250 ms)

```json
{
  "categories": [ { "id": 13, "name": "Thiết bị âm thanh", "slug": "thiet-bi-am-thanh", "icon": "headphones" } ],
  "shops": [ { "id": 15, "name": "TechZone Official" } ],
  "products": [ { "id": 1, "name": "Tai nghe Bluetooth chống ồn ANC Pro 5", "image_url": "..." } ]
}
```
Tối đa 2 danh mục, 2 shop, 5 sản phẩm.

### 5.4b `GET /public/search/trending?limit=5` — Từ khóa xu hướng
UC-CAT-04 · **Màn hình:** dropdown ô tìm kiếm khi ô còn trống (dòng có icon xu hướng + nhãn "Xu hướng")
```json
[ { "keyword": "tai nghe chống ồn" }, { "keyword": "serum vitamin c" } ]
```
Top từ khóa 24 giờ qua từ `search_keyword_stats` (đã lọc từ cấm). Cache 10 phút. Bấm một dòng → `GET /public/products?q=…`.

### 5.5 `GET /public/recommendations?page&size` — Gợi ý cho bạn / Gợi ý hôm nay
UC-CAT-07 · **Màn hình:** Trang chủ "Gợi ý cho bạn" (36 thẻ, `size=36`) và kệ 6 sản phẩm ở hero (dùng lại 6 thẻ đầu), trang "Gợi ý hôm nay" (30 thẻ/trang, "Trang 2/8", "240 sản phẩm")

`200` → `$ProductCard[]` + `pagination`. Có token → ưu tiên danh mục khách xem gần đây; không có → bán chạy + mới.

### 5.6 `GET /public/products/{id}` — Chi tiết sản phẩm
UC-CAT-06 · **Màn hình:** trang sản phẩm (gallery + video, huy hiệu, giá, Flash Sale, đặt trước, shop nghỉ, chọn phân loại + tồn kho, khung shop, "Chi tiết sản phẩm", "Mô tả sản phẩm")

```json
{
  "id": 1,
  "slug": "tai-nghe-bluetooth-chong-on-anc-pro-5",
  "name": "Tai nghe Bluetooth chống ồn ANC Pro 5 — Pin 40 giờ",
  "category_path": [ { "id": 1, "name": "Điện tử", "slug": "dien-tu" }, { "id": 13, "name": "Thiết bị âm thanh", "slug": "thiet-bi-am-thanh" } ],
  "brand": { "id": 3, "name": "Sony", "is_verified": true },
  "images": [ "https://cdn.genie.vn/.../1.webp", "https://cdn.genie.vn/.../2.webp" ],
  "video_url": null,
  "price": 389000,
  "original_price": 799000,
  "discount_percent": 51,
  "rating_avg": 4.8,
  "rating_count": 2100,
  "sold_count": 2100,
  "is_pre_order": false,
  "pre_order_days": null,
  "flash_sale": { "flash_price": 389000, "sold_count": 45, "total_count": 50, "ends_at": "2026-06-08T23:59:59+07:00", "per_user_limit": 1 },
  "option_groups": [
    { "name": "Màu sắc", "values": [ { "value": "Đen", "image_url": "..." }, { "value": "Trắng", "image_url": null } ] },
    { "name": "Phiên bản", "values": [ { "value": "Tiêu chuẩn", "image_url": null }, { "value": "Bản Pro", "image_url": null } ] }
  ],
  "variants": [
    { "id": 101, "options": ["Đen", "Tiêu chuẩn"], "price": 389000, "stock": 38 },
    { "id": 102, "options": ["Đen", "Bản Pro"], "price": 539000, "stock": 20 }
  ],
  "specs": [ { "name": "Bảo hành", "value": "12 tháng chính hãng" }, { "name": "Kết nối", "value": "Bluetooth 5.3, USB-C" } ],
  "condition": "NEW",
  "origin": "Trung Quốc",
  "ships_from": "TP. Hồ Chí Minh",
  "description_html": "<p>…</p>",
  "shop": {
    "id": 15, "name": "TechZone Official", "logo_url": null, "is_mall": true, "is_favorite": false,
    "rating_avg": 4.9, "follower_count": 128000, "province_name": "TP. HCM", "joined_year": 2021,
    "is_online": true, "vacation": null
  }
}
```
- `stock` = `stock_count − reserved_count` (khả dụng). Nút phân loại `stock = 0` bị khóa; ≤ 5 hiện "Sắp hết".
- `shop.vacation` = `{ "until": "2026-07-15", "message": "…" }` → khóa nút mua, hiện băng "Shop đang tạm nghỉ".
- `shop.is_favorite` = huy hiệu "Shop Yêu Thích".
- Bảng "Chi tiết sản phẩm" ghép từ `category_path`, `brand`, `shop`, `specs`, `condition`, `origin`, `ships_from`.
- **Đã thích / đang theo dõi**: so với `GET /me/wishlist/product-ids`, `GET /me/following/shop-ids`.
- Chia sẻ: client tự dựng deeplink `https://genie.vn/p/{slug}-{id}?v={variant_id}&src=share` (trang SSR có Open Graph — UC-CAT-18), không cần API.
- `404 GNE-CAT-4042` khi sản phẩm không còn bán → màn "Sản phẩm không còn bán" + gọi 5.9.

### 5.7 `POST /public/products/{id}/views` — Ghi lượt xem
**Màn hình:** mở trang sản phẩm (nguồn dữ liệu cho "Lượt truy cập", "Nguồn truy cập" ở Phân tích của shop)

```json
{ "source": "SEARCH" }
```
`source` ∈ `SEARCH, HOME_FEED, PROMOTION, SHOP_PAGE, EXTERNAL_LINK` (`src=share` → `EXTERNAL_LINK`). `204`. Đếm trong Redis, ghi gộp 5 phút.

### 5.8 `GET /public/products/{id}/reviews` — Đánh giá sản phẩm
UC-SOC-03 · **Màn hình:** khối "Đánh giá sản phẩm" (điểm TB, chip lọc 5 Sao / 4 Sao / 3 Sao / Có hình ảnh / Đã mua hàng kèm số đếm)

Query: `rating` (1–5), `has_media` (bool), `sort` ∈ `HELPFUL` (mặc định — lượt Hữu ích giảm dần, rồi mới nhất) | `NEWEST`, `page` (từ 1), `size` (1–50, mặc định 10). **Phân trang số trang** (§0.4 — thay cursor từ v1.13: trang sản phẩm SSR có link `?review_page=n`).
```json
[
  {
    "id": 5512,
    "reviewer": { "display_name": "L***g", "avatar_url": null },
    "is_anonymous": true,
    "rating": 5,
    "variant_name": "Đen / Tiêu chuẩn",
    "content": "Chống ồn tốt, đeo êm tai. Đáng tiền!",
    "media": [ { "type": "IMAGE", "url": "..." } ],
    "created_at": "2026-05-15T20:11:00+07:00",
    "helpful_count": 21,
    "is_helpful_by_me": false,
    "shop_reply": { "content": "Cảm ơn bạn đã tin tưởng TechZone!", "replied_at": "2026-05-16T09:00:00+07:00" }
  }
]
```
`summary`: `{ "rating_avg": 4.8, "rating_count": 2100, "counts": { "ALL": 2100, "5": 1600, "4": 300, "3": 120, "2": 50, "1": 30, "WITH_MEDIA": 640 } }` — chip "Đã mua hàng" dùng `ALL` (mọi đánh giá đều từ đơn đã mua). `is_helpful_by_me` chỉ có khi gửi token (không token → `null`). Đánh giá bị ẩn không trả, không tính vào `summary`. `media[].type` ∈ `IMAGE, VIDEO`; ẩn tên → `display_name` = ký tự đầu + `***` + ký tự cuối, `avatar_url = null`. Không có nhãn cảm xúc (UC-AI-07 — chỉ shop / kiểm duyệt). Sản phẩm không tồn tại → `404 GNE-SYS-4040`.

### 5.9 `GET /public/products/{id}/similar?limit=6` — Sản phẩm tương tự
UC-CAT-07 · `$ProductCard[]` (cùng danh mục lá, loại sản phẩm hiện tại). `limit` 1–12, mặc định 6. Ứng viên: đang bán, còn hàng, shop không nghỉ, giá ±50%; điểm = 0,5·độ giống tên (trigram) + 0,3·log(đã bán) chuẩn hóa + 0,2·đánh giá/5; thiếu thì bổ sung từ danh mục cha + anh em. Chạy cả khi sản phẩm gốc đã ẩn (màn "Sản phẩm không còn bán"). Cache 30 phút.

### 5.10 `GET /public/products/{id}/variants` — Phân loại để đổi trong giỏ
**Màn hình:** modal "Chọn phân loại" ở Giỏ hàng

```json
{ "option_groups": [ { "name": "Màu sắc", "values": ["Đen", "Trắng"] } ], "variants": [ { "id": 101, "options": ["Đen"], "price": 389000, "stock": 38, "image_url": null } ], "image_url": "..." }
```
Nhẹ hơn 5.6 (không mô tả, không shop).

### 5.11 `GET /public/shops/{id}` — Trang Shop
UC-CAT-16 · **Màn hình:** ảnh bìa + 4 chỉ số (Đánh giá, Người theo dõi, Sản phẩm, Phản hồi chat), thẻ nhận diện, băng tạm nghỉ, tab danh mục của shop

```json
{
  "id": 15,
  "name": "TechZone Official",
  "logo_url": null,
  "cover_url": "https://cdn.genie.vn/avatar-assets/shop/15/cover.webp",
  "description": "Thiết bị công nghệ chính hãng — bảo hành 12 tháng.",
  "is_mall": true,
  "is_favorite": false,
  "rating_avg": 4.9,
  "follower_count": 128000,
  "product_count": 9,
  "province_name": "TP. Hồ Chí Minh",
  "chat_response_rate": 98.0,
  "avg_response_minutes": 4,
  "joined_at": "2021-03-02",
  "is_online": true,
  "vacation": null,
  "categories": [ { "id": 1, "name": "Điện tử" } ]
}
```
Khi shop tạm nghỉ: `"vacation": { "until": "2026-06-20", "message": "Shop nghỉ hè, mở lại 20/06." }`.
`is_online` (cả ở `shop` của 5.6) = chủ shop đang có ít nhất một kết nối WebSocket, tính lúc trả nên không trễ theo cache. Giao diện chỉ ghi "Đang hoạt động" khi `true` và shop không nghỉ; vắng mặt thì không ghi gì. `chat_response_rate`, `avg_response_minutes` là `null` khi shop chưa đủ dữ liệu.
Lưới sản phẩm: `GET /public/products?shop_id=15&sort=…&category_id=…`. Voucher của shop: 5.13. Tìm trong shop: 5.3 với `shop_id`.

### 5.12 `GET /public/shops?featured=true&limit=6` — Shop đã xác minh (trang chủ)
```json
[ { "id": 15, "name": "TechZone Official", "rating_avg": 4.9, "follower_count": 128000, "province_name": "TP. HCM" } ]
```

### 5.13 `GET /public/vouchers` — Voucher công khai để "Lưu"
UC-PRO-03 · **Màn hình:** 4 vé "Lưu voucher" ở khu Flash Sale trang chủ, hàng voucher ở trang Shop, voucher của trang chiến dịch

| Query | Mô tả |
|---|---|
| `shop_id` | Voucher đang chạy / sắp diễn ra của shop (`vendor_profiles.id`; shop chưa `VERIFIED` hoặc chủ bị khóa → `[]`) |
| `code` | Một mã cụ thể (trang chiến dịch, vd. `SALE1212`) |
| `codes` | Nhiều mã, cách dấu phẩy, tối đa 20 (trang chiến dịch nhiều vé) |
| `featured=true&limit=4` | Voucher sàn / freeship nổi bật (`priority` giảm dần, hết hạn sớm trước) cho trang chủ; `limit` 1–12 |

`200` → `$Voucher[]` (gồm cả `UPCOMING` để lưu trước; **không** trả voucher đã kết thúc / đã tắt và quà đổi Điểm). Có token → kèm `is_saved` (nút "Lưu" thành dấu ✓). Phải có đúng một trong `shop_id` / `code` / `codes` / `featured` (`422`). Danh sách cache Redis 60 giây, xóa ngay khi voucher thay đổi.

### 5.14 `GET /public/banners?positions=…&category_id=…` — Banner
UC-ADM-12 · **Màn hình:** băng chuyền đầu trang chủ, 2 ô cạnh băng chuyền, banner giữa trang, banner khu Flash Sale, popup xếp chồng (1 lần/phiên), banner đầu trang danh mục

`positions` ∈ `HOME_TOP_CAROUSEL, HOME_TOP_SIDE, HOME_MIDDLE, FLASH_SALE_TOP, POPUP, CATEGORY_TOP` (nhiều giá trị cách bằng dấu phẩy). `category_id` bắt buộc khi có `CATEGORY_TOP`.

```json
{
  "HOME_TOP_CAROUSEL": [ { "id": 101, "title": "Nhận hàng rồi, tiền mới đến shop", "image_url": "...", "mobile_image_url": null, "target_url": "/goi-y-hom-nay" } ],
  "HOME_TOP_SIDE": [],
  "POPUP": []
}
```
Chỉ banner đang `LIVE` (bật, trong khung giờ), sắp theo `sort_order`. Cache 60 giây.

### 5.15 `POST /public/banner-events` — Ghi lượt hiển thị / bấm (gộp lô)
```json
{ "events": [ { "banner_id": 101, "type": "IMPRESSION" }, { "banner_id": 108, "type": "CLICK" } ] }
```
`type` ∈ `IMPRESSION, CLICK`. `204`. Client gom 5 giây / khi rời trang (`navigator.sendBeacon` — server nhận cả `text/plain`). Tối đa **50 sự kiện / request** (vượt → `422 GNE-VAL-4220`), **60 request / phút / IP** (`429 GNE-RAT-4290`); sự kiện của banner không còn hiển thị bị bỏ qua (vẫn `204`). Số liệu cộng vào `impressions` / `clicks` sau tối đa 5 phút.

### 5.16 `GET /public/flash-sales/current?limit=6` — Flash Sale đang chạy
UC-PRO-06 · **Màn hình:** khối Flash Sale trang chủ (đồng hồ "Kết thúc sau", lưới sản phẩm có thanh suất)

```json
{ "id": 2102, "name": "Khung giờ vàng 20h", "ends_at": "2026-06-20T22:00:00+07:00", "items": [ "$ProductCard (flash_sale khác null)" ] }
```
Không có chiến dịch `ACTIVE` → `data: null` (ẩn khối). Chỉ lấy sản phẩm `PUBLISHED` của shop còn bán; hàng vừa bị ẩn / khóa biến khỏi khối chậm nhất sau 30 giây (cache), suất đã duyệt giữ nguyên.

*Hiện thực (plan C6 D18, 2026-12-03):* chỉ chiến dịch **sàn**; không có chiến dịch đang chạy nhưng có chiến dịch `SCHEDULED` mở trong 24 giờ tới → trả chiến dịch đó với `upcoming = true` (đồng hồ đếm tới `starts_at`). Mỗi phần tử `items` là `$ProductCard` với `price` = giá Flash, `original_price` = giá thường, `flash_sale {sold_count, total_count}`; một sản phẩm nhiều biến thể trong chiến dịch → lấy giá Flash thấp nhất. Thêm `starts_at`, `upcoming`, `variants: { "<product_id>": { "variant_id", "flash_price", "sold_count", "total_count" } }`. `limit` 1–24 (mặc định 6). Cache Redis 30 giây, xóa khi lên lịch / mở / đóng.

### 5.17 Trang tĩnh
Các trang chính sách (Trung tâm trợ giúp, Điều khoản, Quy chế sàn, Bảng hoa hồng…) là **nội dung tĩnh ở frontend** — không có API (TLCN UC-ADM-12 bước 8, Document_Vi 1.6). Trang chiến dịch `/campaign/{slug}` ở giao diện đã dựng đọc dữ liệu qua 5.18 (thay cho cấu hình tĩnh).

### 5.18 Endpoint công khai bổ sung theo giao diện `web/` *(v1.4 — `docs/web-backend-handoff.md` mục 2)*
Giao diện đã gọi các endpoint dưới đây ở nhánh gọi thật; spec 1.3 chưa có. Tất cả không cần đăng nhập, cache được (mục 0.12).

| Endpoint | Dùng ở | Phản hồi `200` |
|---|---|---|
| `GET /public/campaigns/{slug}` | Trang chiến dịch `/campaign/{slug}` (UC-ADM-12, UC-PRO-02/05) | `{ "slug", "title", "colour": "#B3202E", "pictures": ["https://…"], "intro", "voucher": { "code": "SALE1212", "kind": "platform", "amount_label": "-12%", "label": "Đơn từ 300.000₫" }, "min_discount": 45, "starts_at": "2026-12-01", "ends_at": "2026-12-12" }` — nội dung khai ở `campaigns.yml` của backend (không có màn quản trị), `voucher` đọc từ CSDL và là `null` khi mã đã tắt / hết hạn / hết lượt; lưới sản phẩm vẫn lấy bằng `GET /public/products?…` theo `min_discount`. Chưa bắt đầu, đã kết thúc hoặc không có → `404 GNE-CMP-4041` |
| `GET /public/campaigns/slugs` | `sitemap.xml` | `["sieu-sale-12-12", "…"]` — chỉ chiến dịch đang chạy |
| ~~`GET /public/categories/{category_id}/attribute-filters`~~ | **Không hiện thực** — web đọc bộ lọc thuộc tính từ `summary.facets.attribute` của `GET /public/products?include_facets=true` (5.3) | |
| `GET /public/brands/verified` | Dấu tích "thương hiệu chính hãng" ở bộ lọc Thương hiệu | `[ { "id": 3, "name": "Logitech", "logo_url": "…" } ]` — thương hiệu `is_verified = true`, theo tên |
| `GET /public/variants?ids=1801,5012` | Giỏ của khách vãng lai (chỉ lưu `variant_id` + số lượng ở trình duyệt) cần dòng hiển thị | `[ { "variant_id", "product_id", "product_slug", "product_name", "variant_name", "category_name", "image_url", "unit_price", "original_price", "stock", "is_available", "unavailable_reason", "shop": $ShopMini } ]` — tối đa 50 id |
| ~~`GET /public/shops/shipping-policies?ids=15,22`~~ | **Không hiện thực** — giỏ và trang thanh toán đọc `free_ship_threshold`, `base_shipping_fee` trong khối shop của `POST /me/checkout/preview` (6.8) | |

---

## 6. Giỏ hàng và thanh toán

### 6.1 `GET /me/cart` — Giỏ hàng nhiều shop
UC-ORD-01 · **Màn hình:** Giỏ hàng (nhóm theo shop, chọn từng món, cảnh báo "Giá đã tăng/giảm so với lúc thêm", "Phân loại: …", ô số lượng giới hạn tồn kho)

```json
{
  "shops": [
    {
      "shop": { "id": 15, "name": "TechZone Official", "logo_url": null, "is_mall": true },
      "items": [
        {
          "id": 7001,
          "product_id": 18,
          "product_slug": "ban-phim-co-rgb-switch-blue",
          "variant_id": 1801,
          "product_name": "Bàn phím cơ RGB switch blue gaming chống ồn",
          "category_name": "Bàn phím",
          "image_url": "...",
          "variant_name": "Blue switch",
          "unit_price": 459000,
          "original_price": 890000,
          "price_at_add": 429000,
          "quantity": 1,
          "stock": 25,
          "is_available": true,
          "unavailable_reason": null
        }
      ]
    }
  ],
  "item_count": 11
}
```
`unavailable_reason` ∈ `OUT_OF_STOCK, SHOP_ON_VACATION, PRODUCT_UNAVAILABLE, FLASH_SALE_SOLD_OUT`. `product_slug` (thêm v1.4) để dựng liên kết chuẩn `/p/{slug}-{id}` mà không gọi thêm chi tiết sản phẩm. Giá, giảm giá, phí ship tính ở 6.8 (cùng một engine với trang Thanh toán).
`PRODUCT_UNAVAILABLE` gồm cả shop không còn bán: chủ shop bị đình chỉ hoặc hồ sơ không còn `VERIFIED` — cùng điều kiện với trang tìm kiếm; áp dụng cho 6.1, 6.3, 6.6, 6.7, 6.8, 6.10 và `/public/variants` *(2026-12-25)*.

### 6.2 `GET /me/cart/items?limit=5&sort=-added_at` — Mini cart ở header
`200` → `[{ "id", "product_id", "product_name", "image_url", "variant_name", "unit_price" }]` + `summary.total` cho dòng "Còn 6 sản phẩm trong giỏ".

### 6.3 `POST /me/cart/items` — Thêm vào giỏ / Mua ngay
UC-ORD-01 · **Màn hình:** trang sản phẩm (Thêm vào giỏ, Mua ngay, Đặt trước), Sản phẩm yêu thích (Thêm vào giỏ)

```json
{ "variant_id": 101, "quantity": 1 }
```
`201` → `{ "item": <dòng giỏ như 6.1>, "cart_item_count": 12 }` (cùng biến thể đã có → cộng dồn số lượng, trả `200`). `cart_item_count` để cập nhật badge; cấu trúc cùng kiểu với phản hồi 6.4 (`{ item, merged_from_id }`).

| Lỗi | Khi nào |
|---|---|
| `409 GNE-INV-4094` | Vượt tồn kho, `details.stock` |
| `409 GNE-INV-4091` | Hết suất Flash Sale (tối đa 1 suất / người / chiến dịch) |
| `409 GNE-ORD-4093` | Shop đang tạm nghỉ |
| `409 GNE-ORD-4094` | Sản phẩm của chính shop mình |
| `403 GNE-ORD-4031` | Tài khoản nội bộ (`STAFF` / `ADMIN`) — áp dụng cho mọi endpoint mục 6 |
| `404 GNE-CAT-4042` | Biến thể không tồn tại / sản phẩm không còn bán (khác `PUBLISHED`, biến thể đã bỏ) |
| `422 GNE-VAL-4220` | `quantity` ngoài 1–999 (`errors[].field = quantity`); giỏ đã đủ **100 dòng** (`errors[].code = CART_FULL`) |

Giới hạn giỏ *(plan C2 D9, 2026-11-26)*: tối đa **100 dòng / giỏ**, **999 / dòng** — áp cho 6.3, 6.4, 6.6, 6.7 (6.6, 6.7 không trả lỗi mà ghi vào `skipped` / `adjusted`).

### 6.4 `PATCH /me/cart/items/{id}` — Đổi số lượng / đổi phân loại
```json
{ "quantity": 2 }
```
hoặc `{ "variant_id": 1802 }` (modal "Chọn phân loại"). Đổi sang biến thể đã có trong giỏ → hai dòng gộp làm một, phản hồi `{ "item": {...}, "merged_from_id": 7001, "cart_item_count": 11 }` (`item` là dòng giỏ như 6.1). `409 GNE-INV-4094` vượt tồn ("Sản phẩm này chỉ còn 25 sản phẩm trong kho").

### 6.5 `DELETE /me/cart/items?ids=7001,7002` — Xóa một hoặc nhiều món
`204`. (Đưa số lượng về 0 → client hỏi xác nhận rồi gọi endpoint này.)

### 6.6 `POST /me/cart/items/batch` — Thêm nhiều món (Mua lại / Mua lại tất cả)
**Màn hình:** "Mua lại" ở thẻ đơn & trang theo dõi đơn, "Mua lại tất cả" ở nhóm đơn đã hủy

```json
{ "items": [ { "variant_id": 101, "quantity": 1 }, { "variant_id": 1801, "quantity": 1 } ] }
```
`200`:
```json
{ "added": 1, "skipped": [ { "variant_id": 1801, "reason": "SHOP_ON_VACATION" } ], "cart_item_count": 12 }
```
Toast "Đã thêm sản phẩm còn bán, bỏ qua sản phẩm của shop đang tạm nghỉ" dựa vào `skipped`.

### 6.7 `POST /me/cart/merge` — Gộp giỏ khách vãng lai sau đăng nhập
**Màn hình:** toast "Đã gộp giỏ hàng tạm vào tài khoản của bạn" (giỏ vãng lai lưu `localStorage` 30 ngày)

```json
{ "items": [ { "variant_id": 101, "quantity": 1 } ] }
```
`200`:
```json
{
  "merged": 1,
  "skipped": [ { "variant_id": 1801, "reason": "SHOP_ON_VACATION" } ],
  "adjusted": [ { "variant_id": 101, "quantity": 3 } ],
  "cart_item_count": 12
}
```
Cùng SKU cộng dồn, chặn ở tồn kho *(plan C2 D8, 2026-11-26)*: dòng không mua được → `skipped[].reason` ∈ `OUT_OF_STOCK, SHOP_ON_VACATION, PRODUCT_UNAVAILABLE, OWN_PRODUCT, CART_FULL`; dòng bị hạ số lượng cho vừa tồn khả dụng / 999 → `adjusted[].quantity` = số lượng cuối cùng trong giỏ. Toast "Đã gộp giỏ hàng tạm…" dựa vào ba trường này. 6.6 dùng cùng tập `reason` (thêm `OWN_PRODUCT`, `CART_FULL`).

### 6.8 `POST /me/checkout/preview` — Tính giá (Giỏ hàng & Thanh toán)
UC-ORD-04, UC-ORD-06, UC-PRO-04, UC-PRO-10 · **Màn hình:** thanh tổng của Giỏ hàng (tạm tính từng shop, Voucher Genie, "Dùng 1.250 Điểm", "Genie giữ … đến khi bạn nhận hàng", "2 đơn · gồm phí ship …"), toàn bộ trang Thanh toán (đơn con theo shop, phí ship, voucher shop / sàn phân bổ / freeship, "Có bộ mã tiết kiệm thêm …", Điểm, chi tiết thanh toán, đồng hồ giữ hàng)

```json
{
  "cart_item_ids": [7001, 7002, 7003],
  "address_id": 1,
  "vouchers": {
    "platform_voucher_id": 1,
    "freeship_voucher_id": 2,
    "shop_vouchers": [ { "shop_id": 15, "voucher_id": 3 } ]
  },
  "use_coins": true,
  "coin_limit": null,
  "carriers": [ { "shop_id": 15, "carrier": "GHN" } ]
}
```
- `address_id` bỏ trống → dùng địa chỉ mặc định (Giỏ hàng chưa chọn địa chỉ).
- `vouchers` bỏ trống → server **tự áp bộ mã giảm nhiều nhất** trong kho voucher của khách (giống trạng thái mặc định của giao diện).

`200`:
```json
{
  "address": "$Address",
  "shops": [
    {
      "shop": "$ShopMini",
      "items": [
        { "cart_item_id": 7001, "variant_id": 101, "product_name": "...", "image_url": "...", "variant_name": "Đen", "unit_price": 389000, "quantity": 1, "platform_discount": 22000, "is_available": true, "unavailable_reason": null }
      ],
      "subtotal": 848000,
      "shipping_fee": 25000,
      "is_free_shipping_by_shop": false,
      "shop_voucher": { "id": 3, "code": "TECH15", "discount": 50000 },
      "freeship_discount": 25000,
      "platform_discount": 38000,
      "total": 760000
    }
  ],
  "vouchers_applied": {
    "platform": { "id": 1, "code": "GENIE30K", "discount": 30000 },
    "freeship": { "id": 2, "code": "FREESHIP30", "discount": 30000 }
  },
  "best_selection": { "is_current_best": false, "extra_saving": 20000, "vouchers": { "platform_voucher_id": 5, "freeship_voucher_id": 2, "shop_vouchers": [ { "shop_id": 15, "voucher_id": 3 } ] } },
  "coins": { "balance": 1250, "max_usable": 312000, "applied": 1250 },
  "summary": { "subtotal": 1261000, "shipping_total": 41000, "platform_discount": 30000, "freeship_discount": 30000, "shop_discount": 50000, "coin_discount": 1250, "grand_total": 1190750, "order_count": 2, "item_count": 3 },
  "payment_methods": [ { "method": "VNPAY", "is_available": true, "reason": null, "min_amount": 5000, "coin_reduction_needed": null }, { "method": "VIETQR", "is_available": true, "reason": null, "min_amount": 1000, "coin_reduction_needed": null }, { "method": "COD", "is_available": true, "reason": null, "min_amount": null, "coin_reduction_needed": null } ]
}
```
- Thứ tự tính ([Policy_Voucher_Commission_Escrow_Refund.md](../kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md), mục 4 đến 6): **(1)** shop tự miễn ship, xét trên `subtotal` của shop **trước voucher** → (2) Shop Voucher → (3) Platform Voucher, tính trên tiền còn lại sau bước 2 → (4) Freeship Voucher trên phí ship còn lại → (5) Điểm (≤ 50% tiền hàng còn lại, 1 Điểm = 1₫) → (6) mức tối thiểu của phương thức. Shop + Platform ≤ 85% tiền gốc từng dòng; tiền hàng còn lại của cả phiên ≥ 1.000đ (không gồm ship). Phần dư khi chia cộng vào dòng có số tiền còn lại lớn nhất.
- `payment_methods[]` *(v1.20 — [Policy_Thanh_Toan_Toi_Thieu.md](../kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md))*: `[{ "method": "VNPAY", "is_available": false, "reason": "BELOW_MIN_AMOUNT", "min_amount": 5000, "coin_reduction_needed": 1000 }]`. `coin_reduction_needed` = số Điểm cần dùng bớt để mở phương thức; `null` khi đã dùng được hoặc bớt hết Điểm vẫn không đủ. COD không có mức (`min_amount = null`).
- Yêu cầu nhận thêm `coin_limit` (số Điểm tối đa muốn dùng; trống = theo mức cho phép) và `carriers: [{ "shop_id": 15, "carrier": "GHTK" }]`. Khối shop trả `selected_carrier` và `carriers[] { carrier, fee, base_fee, estimated_days, is_estimated, is_selected }`: `fee` khách trả, `base_fee` hãng thu. Không gửi thì chọn GHN, shop không bật GHN thì hãng rẻ nhất. Đổi hãng → gọi lại 6.8, phí ship, Freeship Voucher và `grand_total` tính lại.
- `is_free_shipping_by_shop = true` → "Shop miễn phí vận chuyển" khi `subtotal` đạt Freeship Threshold (ngưỡng miễn ship của shop), hoặc mọi món có `shipping_payer = SELLER`; `shipping_fee` khách trả = 0 với mọi hãng, Freeship Voucher không áp và không mất lượt. Kiện trộn: khách chỉ trả phí tính riêng cho phần món thường, shop bù phần chênh.
- `is_estimated_fee` *(plan C2 D4–D6, 2026-11-26)* — `true` khi phí lấy từ bảng dự phòng (15.000đ cùng tỉnh / 30.000đ khác tỉnh): shop chưa cấu hình kho lấy hàng hoặc chưa có mã shop GHN, GHN lỗi / quá 3 giây (phí thật tính theo địa giới 2 cấp qua GHN `POST /v2/shipping-order/preview` + `is_new_to_address` — spike D4, plan C2 O11.01) → web ghi "phí tạm tính". `GHN_MODE=stub` (máy dev) trả bảng phí như phí thật (`false`).
- GHN báo không phục vụ tuyến → các dòng của shop đó `is_available = false`, `unavailable_reason = "SHIPPING_UNAVAILABLE"` (chỉ ở 6.8 / 6.10, không phải enum CSDL); đặt hàng có dòng như vậy → `409 GNE-ORD-4093` `details.shop_ids`.
- Voucher đã chọn mà không còn hợp lệ → bị bỏ và có `warnings: [{ "voucher_id": 1, "code": "GNE-VCH-4221", "message": "..." }]` trong phản hồi (không trả lỗi, để giỏ vẫn hiển thị).
- Không cung cấp mã đơn trước khi đặt (xem mục 17).
- Khối shop có thêm *(plan C2, 2026-11-26)* `base_shipping_fee` (phí hãng trước freeship; `null` khi chưa có địa chỉ), `free_ship_threshold` (ngưỡng freeship của shop; `0` khi mọi món người bán trả ship; `null` = không có) — trang Giỏ tính lại phí khi khách bỏ chọn bớt món mà không gọi lại 6.8; và `is_estimated_fee` (xem trên). Không có địa chỉ nào → `address = null`, `shipping_fee = null`, `shipping_total` chỉ cộng phí đã biết.
- **Trước khi có voucher / Điểm (chuỗi C6 — plan C2 D2):** server nhận `vouchers`, `use_coins` nhưng bỏ qua; mọi khoản giảm = 0, `shop_voucher = null`, `vouchers_applied = null`, `best_selection = null`, `coins = null`. Web khi `PUBLIC_REAL_API` có `checkout` mà chưa có nhóm voucher thì ẩn ô Voucher / Điểm. Dòng của người khác / id lạ trong `cart_item_ids` bị bỏ qua; tối đa 100 id.
- **Hiện thực C6 (2026-12-03 — plan C6 D2–D9, D16):**
  - `vouchers` **bỏ trống** → server tự chọn bộ giảm nhiều nhất từ Kho của khách + voucher shop công khai của các shop trong giỏ + voucher sàn / freeship công khai đang chạy (quà đổi Điểm chỉ khi có trong Kho); gửi `vouchers` (kể cả `{}`) = khách chọn tay.
  - Tầng 1 Shop (≤ 1 mã / shop; chỉ `PERCENTAGE` / `FIXED_AMOUNT`, một mình cũng ≤ 85%); tầng 2 Sàn (≤ 1 mã, đơn tối thiểu tính trên tiền hàng **sau** tầng 1, phân bổ theo dòng, **Shop + Sàn ≤ 85% thành tiền mỗi dòng** — vượt thì cắt phần sàn, `capped = true`); tầng 3 Freeship sàn (chia theo phí ship từng shop, không vượt phí thật); Điểm `≤ ⌊50% × (tiền hàng − giảm Shop − giảm Sàn)⌋`, không vượt số dư. Phân bổ theo tỷ lệ, làm tròn xuống, phần dư dồn dòng lớn nhất — tổng phân bổ đúng bằng số giảm.
  - Khối shop thêm `shop_discount`, `coin_discount`; `shop_voucher = {id, code, discount}`. Dòng thêm `line_total`, `shop_discount`, `coin_discount`, `flash_sale {flash_price, quantity: 1, remaining, ends_at}` (một đơn vị đầu tính giá Flash — UC-PRO-06). `vouchers_applied = null` khi không có mã sàn / freeship nào. `coins = {balance, max_usable, applied}` luôn có. `warnings[]` có thêm `reason` (như 6.9). `best_selection.vouchers` cùng hình dạng `vouchers`.

### 6.9 `POST /me/checkout/applicable-vouchers` — Danh sách cho Voucher Picker
UC-PRO-03, UC-PRO-04 · **Màn hình:** modal "Chọn Voucher Genie" (nhóm Mã Giảm Giá / Miễn Phí Vận Chuyển) và "Chọn Voucher của Shop" — voucher không dùng được vẫn hiện, mờ, kèm lý do; ô "Nhập mã voucher"

```json
{ "cart_item_ids": [7001, 7002], "scope": "PLATFORM", "shop_id": null, "current_selection": { "platform_voucher_id": 1, "freeship_voucher_id": null, "shop_vouchers": [] }, "code": null }
```
`scope` ∈ `PLATFORM` (sàn + freeship), `SHOP` (cần `shop_id`). `code` khác `null` → chỉ trả voucher có mã đó (kể cả chưa lưu) để "Áp dụng".

`200`:
```json
[ { "voucher": "$Voucher", "is_eligible": false, "ineligible_reason": "MIN_ORDER_NOT_MET", "ineligible_message": "Chưa đạt giá trị tối thiểu 1.000.000₫", "estimated_discount": 0 } ]
```
`ineligible_reason` ∈ `NO_MATCHING_ITEMS, MIN_ORDER_NOT_MET, NOT_STARTED, OUT_OF_QUOTA, BUDGET_EXHAUSTED, STACKING_LIMIT`. Nhập mã không tồn tại → `404 GNE-VCH-4041`.

*v1.20:* thân nhận thêm `carriers` (như 6.8) để ước tính đúng phí ship của hãng đang chọn. Freeship Voucher có thêm lý do `SHOP_NOT_IN_SCOPE` (shop trong đơn ngoài phạm vi mã) và `SHOP_ALREADY_FREESHIP` (mọi shop hợp lệ đã tự miễn ship — không mất lượt). Tiền hàng của shop đã tự miễn ship không tính vào đơn tối thiểu của Freeship Voucher.

*Hiện thực (plan C6 D4, D7 — 2026-12-03):* controller ở module `promotion`, đọc dòng giỏ qua `CheckoutPricer.amounts` (cổng đọc của `order`). Thân có thêm `address_id` (trống = địa chỉ mặc định — để ước tính freeship). `current_selection` trống = bộ tốt nhất. Mỗi phần tử thêm `is_best` (thuộc bộ tốt nhất), `is_selected`; `estimated_discount` = số giảm nếu thay mã này vào bộ đang chọn. `ineligible_reason` mở rộng: `EXPIRED, DISABLED, USER_LIMIT_REACHED, NOT_IN_WALLET` (quà đổi Điểm chưa có trong Kho), `SHOP_MISMATCH`, `NO_SHIPPING_FEE`; `ineligible_message` ghép sẵn số tiền còn thiếu. Danh sách: mã trong Kho (mọi trạng thái) + mã công khai đang chạy / sắp chạy; `code` không phân biệt hoa thường.

### 6.10 `POST /me/checkout-sessions` 🔁 — Đặt hàng
UC-ORD-07, UC-PAY-01 · **Màn hình:** nút "Đặt hàng & thanh toán VNPAY" / "Đặt hàng & lấy mã QR" / "Đặt hàng" (COD)

```json
{
  "cart_item_ids": [7001, 7002, 7003],
  "address_id": 1,
  "vouchers": { "platform_voucher_id": 1, "freeship_voucher_id": 2, "shop_vouchers": [ { "shop_id": 15, "voucher_id": 3 } ] },
  "use_coins": true,
  "coin_limit": null,
  "carriers": [ { "shop_id": 15, "carrier": "GHN" } ],
  "notes": [ { "shop_id": 15, "note": "Giao giờ hành chính giúp mình nhé." } ],
  "payment_method": "VNPAY",
  "return_url": "https://genie.vn/checkout/result"
}
```
`payment_method` ∈ `VNPAY, VIETQR, COD`. Lời nhắn ≤ 500 ký tự. Server tính lại giá (không tin giá client), giữ chỗ tồn kho 15 phút, tách N đơn con theo shop, xóa các dòng đã đặt khỏi giỏ.

*Hiện thực trước cổng thanh toán (plan C2 D3, D10, D11 — 2026-11-26):*
- Header `Idempotency-Key` **bắt buộc** (thiếu → `422`, `errors[].field = Idempotency-Key`); gửi lại cùng khóa trong 24 giờ → `201` trả lại phiên đã tạo; yêu cầu trùng đang chạy dở → `503 GNE-SYS-5030` (thử lại cùng khóa).
- **COD** → phiên `COMPLETED` ngay, tồn kho bị trừ, đơn con `PENDING_PAYMENT` (chờ shop xác nhận). **VNPAY / VIETQR** → phiên `PAYMENT_PENDING`, tồn giữ chỗ 15 phút; khối `payment` lấy từ cổng thanh toán — chưa có chuỗi C3 thì `payment_url = null` / `vietqr = null`.
- `code` phiên = `CS-` + id ở base32 (5 ký tự trở lên); mã đơn `TR-yyyyMMdd-######` theo ngày giờ Việt Nam.
- `address_id` bắt buộc; `cart_item_ids` có id không còn trong giỏ của người gọi → `422 GNE-VAL-4220` (`errors[].code = NOT_FOUND`); dòng là sản phẩm của chính shop mình → `409 GNE-ORD-4094`; GHN không phục vụ tuyến (`SHIPPING_UNAVAILABLE` ở 6.8) → `409 GNE-ORD-4093 {shop_ids}`.

*Hiện thực C6 (2026-12-03 — plan C6 D1, D8–D11, D16–D17):* server tính lại bằng cùng bộ tính 6.8 trong transaction đặt hàng. **Không gửi `vouchers` = không dùng mã** (web luôn gửi bộ mã khách đang thấy). Mã khách chọn không còn áp được (hết lượt / ngân sách / hạn / lượt của khách) → `422 GNE-VCH-4221 details{voucher_id, reason}` và rollback cả phiên. Ghi trong cùng transaction: khóa voucher `FOR UPDATE` theo id tăng dần → `used_count`, `total_discount_used` (hết ngân sách tự tắt), `voucher_usages` (1 dòng / mã / phiên; voucher shop có `order_id`), `order_discounts` (mỗi đơn con 1 dòng / mã + 1 dòng Điểm `voucher_type = NULL`), `order_items.shop_discount / platform_discount / coin_discount / prorated_discount`, `gross_amount = line_total − shop_discount`, `orders.coin_used_count / coin_discount_amount`; trừ Điểm 1 dòng `USED_AT_CHECKOUT` (`reference_id = checkout:{phiên}`, FEFO) — số dư lệch băm → `422 GNE-PRO-4225`, thiếu Điểm → `422 GNE-PRO-4222`. Dòng có suất Flash Sale tách 2 dòng đơn (1 × giá Flash + phần còn lại giá thường) và giữ suất: hết suất → `409 GNE-INV-4091`, đã giữ / mua suất này → `409 GNE-PRO-4093`; COD chốt suất ngay, online chốt khi IPN báo đã trả. Phiên hết hạn / khách hủy nhóm đơn → hoàn mọi lượt voucher, Điểm, suất; hủy một đơn con → hoàn voucher shop + Điểm (giữ hạn lô gốc) + suất của đơn đó, voucher sàn / freeship chỉ khi mọi đơn con của phiên đã hủy.

`201` → `$CheckoutSession` (6.11) có thêm khối `payment` theo phương thức:
```json
"payment": { "method": "VNPAY", "payment_url": "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?..." }
```
```json
"payment": {
  "method": "VIETQR",
  "vietqr": { "bank_name": "MB Bank", "account_number": "000088662024", "account_name": "GENIE GIU TIEN", "amount": 1190750, "transfer_content": "TR20260608000201", "qr_payload": "00020101021238...", "expires_at": "2026-06-08T14:37:00+07:00" }
}
```
```json
"payment": { "method": "COD" }
```

| Lỗi | Khi nào | `details` |
|---|---|---|
| `404 GNE-CAT-4042` | Có món không còn bán: sản phẩm bị ẩn / khóa, shop bị đình chỉ hoặc mất xác minh | `{ "unavailable_cart_item_ids": [7003] }` → client gỡ dòng, giữ nguyên địa chỉ, voucher, ghi chú |
| `409 GNE-INV-4090` | Hết hàng lúc giữ chỗ | `{ "out_of_stock_cart_item_ids": [7001] }` → client gỡ dòng ("Sản phẩm vừa hết hàng — đã gỡ khỏi đơn") và gọi lại 6.8 |
| `409 GNE-INV-4091` | Hết suất Flash Sale | |
| `409 GNE-ORD-4093` | Shop tạm nghỉ | `{ "shop_ids": [19] }` |
| `403 GNE-ORD-4031` | Tài khoản nội bộ (`STAFF` / `ADMIN`) không đặt hàng | |
| `422 GNE-VCH-4221` | Voucher hết hiệu lực giữa chừng | `{ "voucher_id": 1 }` |
| `422 GNE-PAY-4221` | Tổng khách trả dưới mức tối thiểu của phương thức (VNPay 5.000đ, VietQR 1.000đ) — kiểm **trước** khi giữ hàng, không tạo phiên | `{ "method": "VNPAY", "amount": 4000, "min_amount": 5000 }` |
| `503 GNE-SYS-5030` | Không kiểm được Idempotency-Key | Thử lại với **cùng** key |

*Hiện thực cổng thanh toán (plan C3 — 2026-11-29):*
- Mỗi lần khởi tạo là một bản ghi `payment_transactions` gắn **phiên** (không gắn đơn con); **mã thanh toán** `TR{id}` dùng làm `vnp_TxnRef` của VNPay và nội dung chuyển khoản VietQR (`transfer_content`). Gửi lại 6.10 cùng `Idempotency-Key` → trả lại **đúng** giao dịch đang chờ (không tạo giao dịch mới).
- Khối `payment` thêm `status` (`PENDING`, `SUCCESS`, `FAILED`, `CANCELLED`, `EXPIRED`); VietQR thêm `qr_image_url` (ảnh QR do `qr.sepay.vn` dựng — web hiện ảnh này), `qr_payload` là chuỗi VietQR chuẩn EMVCo (có CRC) để app ngân hàng quét được. Thêm `simulated` (boolean): `true` khi SePay đang giả lập (`SEPAY_MODE=stub`), lúc đó `qr_image_url = null`, `qr_payload` không phải mã ngân hàng và web hiện nút giả lập thay cho mã QR.
- `return_url` phải cùng origin với web của sàn (`genie.security.cors-origins`) — khác origin / trống → dùng trang kết quả mặc định `{PUBLIC_WEB_URL}/checkout/result` (chống chuyển hướng mở; không chặn đặt hàng vì đơn đã được tạo trước khi dựng khối `payment`).
- Giả lập VNPay (`VNPAY_MODE=stub`, mặc định theo `PAYMENT_MODE`): `payment_url` trỏ tới trang **giả lập VNPay** của backend (`/api/v1/dev/payments/vnpay/pay?…` — tham số và chữ ký đúng chuẩn VNPay); trang đó gọi đúng đường IPN + Return như cổng thật. `http` → URL sandbox / thật của VNPay.

### 6.11 `GET /me/checkout-sessions/{id}` — Kết quả đặt hàng / trạng thái thanh toán
UC-ORD-07, UC-PAY-03 · **Màn hình:** "Thanh toán thành công / Đặt hàng thành công" (mã giao dịch, ngày đặt, từng đơn con + "Theo dõi", tổng tiền), "Thanh toán thất bại" (mã đơn, "Tồn kho vẫn được giữ thêm 13:54"), ô VietQR tự chuyển trang khi SePay báo đã nhận (poll 3 giây hoặc WebSocket)

`$CheckoutSession`:
```json
{
  "id": 8821,
  "code": "CS-8F21A",
  "status": "COMPLETED",
  "payment_method": "VNPAY",
  "created_at": "2026-06-08T14:22:00+07:00",
  "reservation_expires_at": "2026-06-08T14:37:00+07:00",
  "orders": [ { "id": 201, "code": "TR-20260608-000201", "shop": { "id": 15, "name": "TechZone Official" }, "grand_total": 760000 } ],
  "summary": { "subtotal": 1261000, "shipping_total": 41000, "discount_total": 110000, "coin_discount": 1250, "grand_total": 1190750 }
}
```
`status` ∈ `INITIATED, PAYMENT_PENDING, COMPLETED, FAILED, EXPIRED, CANCELLED`. `payment_methods[] { method, is_available, reason, min_amount, coin_reduction_needed }` như 6.8: phương thức chọn được khi thanh toán lại (6.12).

*Plan C3:* phiên `PAYMENT_PENDING` có khối `payment` của **giao dịch mới nhất** (để vẽ lại QR / mở lại cổng; không tạo giao dịch mới) kèm `payment.status` — `FAILED` nghĩa là lần trả vừa rồi thất bại, khách bấm "Thanh toán lại" (6.12). Phiên `COMPLETED` (online) có `payment.status = SUCCESS`; COD chỉ `{ "method": "COD" }`. Web hỏi lại mỗi 3 giây và nghe `/user/queue/payments`.

### 6.12 `POST /me/checkout-sessions/{id}/payments` 🔁 — Thanh toán lại / đổi phương thức
UC-PAY-01 · **Màn hình:** "Thử thanh toán lại", "Đổi phương thức" (trang thất bại), "Thanh toán ngay" ở đơn / nhóm đơn chờ thanh toán (modal chọn VNPAY / VietQR / COD)

```json
{ "payment_method": "VIETQR", "return_url": "https://genie.vn/checkout/result" }
```
`200` → cả phiên như 6.11 (có khối `payment` mới như 6.10; plan C3 — web chỉ đọc `data.payment` vẫn chạy). Chọn `COD` → các đơn chuyển sang chờ shop xác nhận. `409 GNE-INV-4093` khi giữ chỗ đã hết 15 phút. `422 GNE-PAY-4221` khi phương thức mới có mức tối thiểu cao hơn tổng khách trả (như 6.10), giao dịch cũ giữ nguyên.

*Plan C3 (2026-11-29):* header `Idempotency-Key` bắt buộc. Phiên phải của người gọi (`404 GNE-PAY-4041`) và còn `PAYMENT_PENDING` (`409 GNE-PAY-4094` khi đã `COMPLETED` / `EXPIRED`); quá `reservation_expires_at` → `409 GNE-INV-4093`. Giao dịch `PENDING` cũ → `CANCELLED`, tạo giao dịch mới (mã `TR` mới); riêng chọn lại `VIETQR` khi đang chờ `VIETQR` thì giữ mã cũ vì khách có thể đã lưu ảnh QR. IPN thành công của mã VNPay cũ khi đơn vẫn chờ VNPay → tính cho đơn, mã mới bị hủy. Một lần thanh toán **thất bại không nhả giữ chỗ** — khách còn trả lại được tới hết 15 phút; hết hạn thì cron UC-ORD-08 nhả. Chọn `COD` → mọi đơn con đổi `payment_method = COD`, chốt tồn kho, phiên `COMPLETED`, ký quỹ `PENDING_FUNDING`, báo shop như đơn COD mới.

### 6.13 `POST /me/checkout-sessions/{id}/cancel` — Hủy nhóm đơn
UC-ORD-10 · **Màn hình:** "Huỷ nhóm đơn" ở nhóm đơn chờ thanh toán

```json
{ "reason_code": "CHANGE_OF_MIND", "note": null }
```
`200` `{ "cancelled_order_ids": [29, 30] }`. Nhả tồn kho, hoàn voucher và Điểm.
- Chỉ phiên của người gọi (khác → `404 GNE-PAY-4041`) đang `INITIATED` / `PAYMENT_PENDING` và chưa có giữ chỗ nào được chốt (IPN vừa thành công) — khác → `409 GNE-PAY-4094`.
- Phiên → `CANCELLED`; mọi đơn con `PENDING_PAYMENT` → `CANCELLED` (`cancelled_by = CUSTOMER`), `payment_status = CANCELLED`; giữ chỗ `RELEASED`; giao dịch cổng đang chờ bị hủy. Tiền tới muộn sau khi hủy đi nhánh "thanh toán muộn" của 12.1 (sàn ghi nợ hoàn tiền cho khách).
- `reason_code` theo 16.4 (nhóm *Hủy đơn — khách*); `note` ≤ 500 ký tự, bắt buộc khi `OTHER` → thiếu `422 GNE-VAL-4220`.

---

## 7. Đơn mua, trả hàng, đánh giá (khách)

### 7.1 `GET /me/orders` — Đơn mua
UC-ORD-09 · **Màn hình:** Tài khoản › Đơn mua (tab Tất cả / Chờ thanh toán / Vận chuyển / Chờ giao hàng / Hoàn thành / Trả hàng-Hoàn tiền / Đã huỷ; thẻ đơn; nhóm đơn cùng phiên), menu "Gửi đơn hàng" trong chat

| Query | Mô tả |
|---|---|
| `status_group` | `TO_PAY, SHIPPING, TO_RECEIVE, COMPLETED, RETURN, CANCELLED` (bỏ trống = tất cả) — ánh xạ ở mục 16.3 |
| `shop_id` | Lọc đơn với một shop (menu chọn đơn trong chat) |
| `cursor`, `limit` | Keyset `(created_at, id)` giảm dần; `limit` mặc định 10, tối đa 50. `cursor` hỏng → `422 GNE-VAL-4220` |

Phong bì danh sách (0.3): `data` là mảng dưới đây, `pagination { limit, has_more, next_cursor }`, `summary.counts` = số đơn theo **từng** `status_group` trên toàn bộ đơn của người gọi (không phụ thuộc bộ lọc đang chọn) — `{ "TO_PAY": 1, "SHIPPING": 2, "TO_RECEIVE": 1, "COMPLETED": 5, "RETURN": 0, "CANCELLED": 3 }`.

```json
[
  {
    "id": 44,
    "code": "TR-20260608-000044",
    "checkout_session_id": 8811,
    "status": "DELIVERING",
    "payment_method": "VNPAY",
    "shop": "$ShopMini",
    "items": [ "$OrderItem" ],
    "subtotal": 848000,
    "shipping_fee": 25000,
    "discount_total": 60000,
    "grand_total": 813000,
    "payment_expires_at": null,
    "delivered_at": null,
    "customer_confirmed_at": null,
    "is_reviewed": false,
    "allowed_actions": ["TRACK", "CHAT"]
  }
]
```
- `allowed_actions` ⊆ `PAY, CANCEL, TRACK, CHAT, CONFIRM_RECEIPT, REQUEST_RETURN, VIEW_RETURN, REVIEW, BUY_AGAIN, REFUND_RETURNED` — nút trên thẻ đơn vẽ đúng theo mảng này. `REFUND_RETURNED` (v1.19): đơn `RETURNED_AWAITING_ACTION` — nút "Hủy và nhận lại tiền" (7.4a).
- Đơn online `PENDING_PAYMENT` / `CANCELLED` cùng `checkout_session_id` được client gộp thành "Nhóm đơn hàng" (tổng tiền nhóm cộng từ các đơn con).
- `summary.counts` theo `status_group` (server đếm).
- `shop.id` = `vendor_profiles.id`; `discount_total` = giảm của shop + sàn + freeship + Điểm; `payment_expires_at` = hạn giữ chỗ của phiên khi đơn online `PENDING_PAYMENT`, còn lại `null`.
- Luật `allowed_actions` (bảng đầy đủ ở `plan/2026-11-30/c5.md` mục 3.2): `CANCEL` chỉ trước khi có vận đơn chiều đi (online `PENDING_PAYMENT` → client gọi 6.13); `CONFIRM_RECEIPT` với `DELIVERED` / `PAID` của COD đã giao, chưa xác nhận, không có yêu cầu trả hàng đang mở; `REQUEST_RETURN` trong 7 ngày từ `delivered_at`; `REVIEW` khi còn dòng chưa đánh giá và đơn `COMPLETED`, hoặc đơn đã giao có xác nhận của khách và không có yêu cầu trả hàng đang mở (7.9).

### 7.2 `GET /me/orders/{id}` — Theo dõi đơn
UC-ORD-09 · **Màn hình:** trang theo dõi đơn (stepper 7 bước, thẻ hãng vận chuyển + mã vận đơn, ghi chú giữ tiền / ngày giải ngân, hành trình, địa chỉ, sản phẩm, tổng tiền, khối yêu cầu trả hàng, các nút)

```json
{
  "id": 41,
  "code": "TR-20260608-000041",
  "status": "DELIVERED",
  "payment_method": "VIETQR",
  "placed_at": "2026-06-06T09:10:00+07:00",
  "shop": "$ShopMini",
  "items": [ { "...$OrderItem": "...", "paid_unit_price": 148000 } ],
  "money": "$MoneySummary",
  "shipping_address": "$AddressSnapshot",
  "shipment": {
    "carrier": "GHTK",
    "tracking_code": "GHTK8841200",
    "estimated_delivery_at": "2026-06-08T00:00:00+07:00",
    "delivered_at": "2026-06-08T11:32:00+07:00",
    "events": [
      { "status": "DELIVERED", "description": "Giao hàng thành công — người nhận đã ký nhận", "location": "Q.1, TP. HCM", "occurred_at": "2026-06-08T11:32:00+07:00" }
    ]
  },
  "milestones": [
    { "status": "DELIVERED", "source": "ORDER", "description": null, "location": null, "occurred_at": "2026-06-08T11:32:00+07:00" },
    { "status": "PAID", "source": "ORDER", "description": null, "location": null, "occurred_at": "2026-06-06T09:11:00+07:00" },
    { "status": "PLACED", "source": "ORDER", "description": null, "location": null, "occurred_at": "2026-06-06T09:10:00+07:00" }
  ],
  "escrow_release_at": "2026-06-15T11:32:00+07:00",
  "return_window_closed": false,
  "refund_request": null,
  "handover": null,
  "cancel_reason": null,
  "cancelled_by": null,
  "cancelled_at": null,
  "note": null,
  "customer_confirmed_at": null,
  "completed_at": null,
  "allowed_actions": ["CONFIRM_RECEIPT", "REQUEST_RETURN", "CHAT"]
}
```
- Có đủ các trường của thẻ đơn 7.1 (`checkout_session_id`, `subtotal`, `shipping_fee`, `discount_total`, `grand_total`, `payment_expires_at`, `is_reviewed`…), không lặp lại ở mẫu trên.
- `lost_parcel { status, reported_at, cod }`: có khi hãng báo thất lạc chiều đi (11.19); `cod = true` thì khách chưa trả tiền nên không có gì để hoàn.
- `items[].paid_unit_price` = đơn giá sau khi trừ giảm giá đã phân bổ → modal trả hàng tính "Số tiền hoàn dự kiến" ngay trên client.
- `shipment` = `null` khi chưa bàn giao ĐVVC; `carrier` ∈ `GHN, GHTK, VIETTEL_POST, JNT_EXPRESS, GENIE_EXPRESS`; `events[]` mới nhất trước, gồm cả mốc của đơn trên sàn.
- `milestones[]` (mới nhất trước) — mốc của đơn trên sàn, luôn có kể cả khi `shipment = null`: `status` ∈ `PLACED, PAID, CONFIRMED, READY_FOR_PICKUP, DELIVERED, CUSTOMER_CONFIRMED, COMPLETED, CANCELLED`; `source = "ORDER"`, `description = null` (client dịch theo `status`). Sự kiện của hãng có `source = "CARRIER"`. Khi có `shipment`, `shipment.events` = sự kiện hãng trộn với `milestones` theo thời gian.
- `cancel_reason` (mã 16.4), `cancelled_by` ∈ `CUSTOMER, VENDOR, SYSTEM`; `note` = lời nhắn cho shop lúc đặt hàng.
- `handover` (v1.25) chỉ có khi đơn `CONFIRMED` / `PREPARING`: `{ "due_at", "overdue", "auto_cancel_at" }` = hạn shop bàn giao, đã trễ chưa, lúc đơn tự hủy nếu vẫn chưa bàn giao (policy 10.7).
- `return_decision_due_at` (v1.19) = hạn shop giao lại hàng bị hãng hoàn về; chỉ có khi `status = RETURNED_AWAITING_ACTION`, quá hạn Genie tự hủy đơn và hoàn tiền (12.2).
- `escrow_release_at` = mốc giải ngân dự kiến khi ký quỹ còn giữ, còn lại `null`. `404 GNE-ORD-4041` khi đơn không tồn tại hoặc không phải của người gọi.
- `refund_request` khi đã có yêu cầu:
```json
{ "id": 233, "code": "RFN-0233", "status": "AWAITING_EVIDENCE", "request_type": "RETURN_AND_REFUND", "reason_code": "DAMAGED_IN_TRANSIT", "refund_amount": 459000, "shop_message": "Vui lòng quay rõ phần sản phẩm bị lỗi", "message_from": "SHOP", "close_reason": null, "deadline_at": "2026-06-10T10:00:00+07:00", "refund_bank_masked": "Vietcombank ••4471", "resolved_at": null }
```
  - `message_from` ∈ `SHOP, PLATFORM, null`: người viết `shop_message`. Yêu cầu do hệ thống tự đóng khi quá hạn không có lời nhắn (cả hai trường `null`).
  - `close_reason` chỉ có khi `status = REJECTED`: `PLATFORM_DENIED` (sàn bác khiếu nại) · `EVIDENCE_TIMEOUT` (khách không bổ sung bằng chứng trong 48 giờ) · `COMPLAINT_TIMEOUT` (khách không khiếu nại trong 48 giờ sau khi shop từ chối) · `ACCEPTED_REJECTION` (khách chấp nhận shop từ chối).
`deadline_at` là hạn của bước hiện tại (48 giờ shop phản hồi / 48 giờ khách bổ sung hoặc khiếu nại / 7 ngày gửi hàng hoàn).

### 7.3 `POST /me/orders/{id}/cancel` — Hủy đơn
UC-ORD-10 · **Màn hình:** modal "Xác nhận huỷ đơn hàng" + chọn lý do

```json
{ "reason_code": "CHANGE_ADDRESS", "note": null }
```
`200` `{ "status": "CANCELLED", "refund_initiated": true, "cancelled_order_ids": [41] }` — `refund_initiated = true` khi đơn đã trả tiền online ("Tiền được hoàn về phương thức đã thanh toán").
- Hủy được: online `PAID` / `CONFIRMED` / `PREPARING`, COD `PENDING_PAYMENT` / `CONFIRMED` / `PREPARING` — **chưa có vận đơn chiều đi đang chạy** (vận đơn đã hoàn về shop không tính, nên đơn shop đang giao lại vẫn hủy được; tiền hoàn theo policy 10.5). Online `PENDING_PAYMENT` là hủy cả phiên: phiên một đơn → server tự hủy phiên (`cancelled_order_ids` = mọi đơn của phiên); phiên nhiều đơn → `409 GNE-ORD-4092` `details.hint = "CANCEL_SESSION"` (client gọi 6.13).
- `409 GNE-ORD-4092` kèm `details.hint`: `RETURN_AFTER_DELIVERY` (đã bàn giao vận chuyển / đã giao — dùng trả hàng sau khi nhận), `CANCEL_SESSION`, `ALREADY_CANCELLED`. `404 GNE-ORD-4041`. `note` bắt buộc khi `reason_code = OTHER` → `422 GNE-VAL-4220`.

### 7.4 `POST /me/orders/{id}/confirm-receipt` — Đã nhận hàng
UC-ORD-11 · **Màn hình:** modal "Xác nhận đã nhận hàng?" (… Genie sẽ chuyển tiền cho shop)

`200` `{ "status": "COMPLETED", "completed_at": "...", "escrow_released": true, "message": null }`.
- Nhận từ `DELIVERED` hoặc `PAID` của đơn COD đã giao. Ký quỹ đã đủ tiền (`HELD`) → đơn `COMPLETED` và giải ngân cho shop ngay trong cùng giao dịch.
- Đơn COD sàn chưa đối soát tiền thu hộ → chỉ ghi nhận xác nhận: `{ "status": "DELIVERED", "completed_at": null, "escrow_released": false, "message": "COD_AWAITING_REMITTANCE" }`; đơn tự hoàn tất ngay khi đối soát xong.
- Gọi lại khi đã `COMPLETED` → `200` như lần đầu (không giải ngân lần hai).
- `409 GNE-ORD-4095` nếu đơn chưa giao; kèm `details.hint = "RETURN_IN_PROGRESS"` khi đơn có yêu cầu trả hàng đang mở. `404 GNE-ORD-4041`.

### 7.4a `POST /me/orders/{id}/refund-returned` — Hủy đơn hàng bị hoàn về và nhận lại tiền
UC-ORD-10 (v1.19 — plan 2026-12-18) · **Màn hình:** trang theo dõi đơn / thẻ đơn có `REFUND_RETURNED` → modal "Hủy đơn hàng đã hoàn về shop?"

`200` (envelope thành công, `data: null`).
- Chỉ khi `RETURNED_AWAITING_ACTION` (hãng đã hoàn hàng về shop, shop chưa giao lại): đơn → `RETURNED_TO_VENDOR`, hàng trả về kho; đơn đã trả online → yêu cầu hoàn tiền hệ thống `REFUND_ONLY` lý do `DELIVERY_FAILED_RETURNED` (hoàn cả phí ship, đơn → `REFUNDED` khi cổng hoàn xong); COD → đóng ký quỹ chưa thu, khách không bị thu tiền. Shop nhận thông báo.
- Sai trạng thái (shop đã giao lại / đã kết thúc) → `409 GNE-ORD-4092`; không phải đơn của người gọi → `404 GNE-ORD-4041`.

### 7.5 `POST /me/refund-requests` 🔁 — Yêu cầu trả hàng / hoàn tiền
UC-SUP-01 · **Màn hình:** modal "Yêu cầu Trả hàng / Hoàn tiền" (phương án, chọn món + số lượng, lý do, bằng chứng ≥ 1 ảnh + 1 video ≤ 10 MB, tài khoản nhận tiền hoàn cho đơn VietQR/COD)

```json
{
  "order_id": 41,
  "request_type": "RETURN_AND_REFUND",
  "reason_code": "WRONG_SIZE_COLOR",
  "items": [ { "order_item_id": 9001, "quantity": 1 } ],
  "evidence": [ { "object_key": "tmp/refund-evidence/...jpg", "media_type": "IMAGE" }, { "object_key": "tmp/refund-evidence/...mp4", "media_type": "VIDEO" } ],
  "refund_bank": { "bank_code": "VCB", "account_number": "0071000006712", "account_holder": "TRAN THI MAI" }
}
```
`refund_bank` bắt buộc khi `payment_method ≠ VNPAY` (đơn VietQR / COD hoàn bằng chuyển khoản tay); danh sách ngân hàng: `GET /public/banks` (mục 10.11). `201` → khối `refund_request` như 7.2.

Hiện thực (v1.14 — plan C8 D1–D5, D9): đơn của người gọi đã giao ≤ 7 ngày, `status ∈ DELIVERED, PAID (COD đã đối soát), PARTIALLY_REFUNDED`, không có yêu cầu đang mở; đơn `COMPLETED` (đã xác nhận / tự hoàn tất) không trả được. `object_key` là khóa tạm `tmp/user/{id}/…` của `POST /uploads/presigned-urls` (`purpose = REFUND_EVIDENCE`, JPEG / PNG / WebP / MP4 ≤ 10 MB); server suy ảnh / video từ khóa. `reason_code = NOT_RECEIVED` không cần bằng chứng và chỉ đi với `REFUND_ONLY`. Thêm `note` (≤ 500, tùy chọn). Số tiền do server tính: `(line_total − prorated_discount) × q / số lượng mua` (cộng dồn nhiều lần không lệch), cộng phí ship khách đã trả khi lần này trả nốt toàn bộ đơn. Đơn đổi `RETURN_REQUESTED`, ký quỹ `DISPUTED`; shop có 48 giờ.

| Lỗi | Khi nào |
|---|---|
| `422 GNE-SUP-4221` | Thiếu ảnh hoặc video bằng chứng |
| `409 GNE-SUP-4092` | Quá 7 ngày kể từ khi giao / đơn đã có yêu cầu đang mở |
| `422 GNE-SUP-4222` | Số lượng vượt phần còn lại của dòng / tổng tiền vượt số khách còn trả ở đơn |
| `404 GNE-ORD-4041` | Đơn không tồn tại hoặc không phải của người gọi |

**Ship khi trả hàng** ([Policy_Voucher_Commission_Escrow_Refund.md](../kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md), mục 11.4): khách không trả ship chiều về. Trả hết đơn (kể cả nhiều lần, tính ở lần cuối) thì hoàn cả ship khách đã trả; trả một phần thì không. Bên có lỗi (`at_fault_party`, 10.4) chịu phí. Phần trả chỉ gồm Điểm (tiền mặt 0đ) → hoàn Điểm rồi đóng, không tạo lệnh hoàn tiền. Không nhận yêu cầu sau khi ký quỹ đã giải ngân.

### 7.5a `GET /me/refund-requests?page&size` · `GET /me/refund-requests/{id}` — Yêu cầu trả hàng của tôi
UC-SUP-01 (v1.14 — plan C8 D19) · danh sách phân trang số, mới nhất trước, mỗi dòng là khối `refund_request` (7.2: `request_type`, `reason_code`, `refund_amount`, `shop_message`, `message_from`, `close_reason`, `deadline_at`, `refund_bank_masked`, `resolved_at`…) kèm `order_id`; gồm cả yêu cầu hệ thống khi đơn đã trả bị hủy. Chi tiết thêm `order_code`, `note`, `shipping_refund_amount`, `coin_refund_amount`, `requested_at`, `items[] {order_item_id, product_name, variant_name, sku, quantity, amount}`, `evidence[] {url (ký tạm 10 phút), media_type, name, uploaded_by, round}`, `allowed_actions ⊆ ADD_EVIDENCE, ESCALATE, ACCEPT_REJECTION`. Không phải của người gọi → `404 GNE-SUP-4041`.
### 7.6 `POST /me/refund-requests/{id}/evidence` — Bổ sung bằng chứng
UC-SUP-01 · **Màn hình:** "Tải thêm ảnh/video" → "Gửi bổ sung" (khi `AWAITING_EVIDENCE`)

`{ "evidence": [ { "object_key": "...", "media_type": "IMAGE" } ] }` → `200` khối `refund_request` như 7.2 (trạng thái về `REQUESTED`, shop có lại đủ 48 giờ). Chỉ khi `AWAITING_EVIDENCE`, khác → `409 GNE-SUP-4093`.

### 7.7 `POST /me/refund-requests/{id}/escalate` — Khiếu nại lên Sàn
UC-SUP-03 · **Màn hình:** "Khiếu nại lên Sàn" (khi shop từ chối / yêu cầu bổ sung) → `200` `{ "id": 233, "status": "DISPUTED" }`. `SHOP_REJECTED` quá 48 giờ / bước khác → `409 GNE-SUP-4093`.

### 7.8 `POST /me/refund-requests/{id}/accept-rejection` — Chấp nhận shop từ chối
**Màn hình:** nút "Chấp nhận" khi `SHOP_REJECTED` → `200` `{ "id": 233, "status": "REJECTED" }`, đóng yêu cầu, đơn về `COMPLETED`, ký quỹ về `HELD` (giải ngân khi tới hạn).

### 7.9 `POST /me/reviews` — Đánh giá sản phẩm
UC-SOC-03 · **Màn hình:** modal "Đánh giá sản phẩm" (từng sản phẩm trong đơn, 1–5 sao, nhận xét, ≤ 5 ảnh, 1 video ≤ 30 MB, ẩn tên; "Gửi và đánh giá sản phẩm tiếp theo")

```json
{ "order_item_id": 9001, "rating": 5, "content": "Âm thanh hay…", "image_object_keys": ["tmp/review-media/...jpg"], "video_object_key": null, "is_anonymous": false }
```
`201` `{ "id": 5513, "coins_awarded": 50 }` (+50 Điểm khi có ≥ 1 ảnh hoặc video — `REVIEW_BONUS`, không thu hồi khi đánh giá bị ẩn). `409 GNE-SOC-4091` đã đánh giá dòng hàng này; `409 GNE-SOC-4092` chưa đánh giá được. Đánh giá được khi đơn `COMPLETED`, **hoặc** đơn đã giao, khách đã bấm "Đã nhận hàng" và không có yêu cầu trả hàng đang mở (đơn COD chờ đối soát); `404 GNE-ORD-4041` dòng hàng không thuộc người gọi.

Luật (plan C7 D1–D8): `rating` 1–5; `content` ≤ 1.000 ký tự, thẻ HTML bị bỏ (lưu chữ thuần, rỗng → `null`); `image_object_keys` ≤ 5 (`REVIEW_IMAGE`), `video_object_key` ≤ 1 (`REVIEW_VIDEO`) — chỉ nhận khóa `tmp/user/{id_người_gọi}/…`, server chuyển sang `review/{id}/…`; sai → `422 GNE-VAL-4220` trường `object_key`. Không giới hạn thời gian sau khi hoàn tất; không sửa / xóa. Trong cùng transaction: tính lại `products.rating`, điểm shop, `orders.is_reviewed` (khi mọi dòng đã đánh giá → nút "Đánh giá" tắt). Sau commit: gửi nội dung (chỉ `review_id` + chữ) cho PhoBERT (12.1).

### 7.10 Hữu ích & báo cáo đánh giá
UC-SOC-03, UC-SOC-05 · **Màn hình:** nút "Hữu ích (n)" và "Báo cáo" ở từng đánh giá (trang sản phẩm); "Báo cáo" ở Seller › Đánh giá

| Method & Path | Body | Phản hồi |
|---|---|---|
| `PUT /reviews/{id}/helpful-vote` | — | `200` `{ "helpful_count": 22, "is_helpful_by_me": true }` (idempotent) |
| `DELETE /reviews/{id}/helpful-vote` | — | `200` `{ "helpful_count": 21, "is_helpful_by_me": false }` (idempotent) |
| `POST /reviews/{id}/reports` | `{ "reason": "SPAM", "note": "..." }` | `201` `{ "id": 71, "review_id": 5512, "reason": "SPAM", "status": "PENDING" }`; `409 GNE-SOC-4093` đã báo cáo |

`reason` ∈ `SPAM, OFFENSIVE, FAKE_PURCHASE`; `note` ≤ 300 ký tự. Người đăng nhập bất kỳ (khách; chủ shop — VENDOR ⊃ CUSTOMER, gồm cả đánh giá của shop mình) báo cáo / bấm Hữu ích được đánh giá **đang hiện**; đánh giá của chính mình → `422 GNE-VAL-4220` trường `review_id`; đánh giá đã ẩn / không có → `404 GNE-SYS-4040`; tài khoản nhân viên báo cáo → `403 GNE-SEC-4030`. `helpful_count` chỉ đổi khi lượt bấm thật sự được thêm / xóa.

---

## 8. Chat Khách ↔ Shop

UC-SOC-01, UC-SOC-02 · **Màn hình:** khung chat nổi Storefront (hộp thư nhiều shop, luồng tin, tin nhanh, gửi ảnh, gửi đơn, thẻ sản phẩm, trạng thái Đang gửi / Đã nhận / Đã xem); Seller › Chat

Hai nhóm đường dẫn cùng DTO: khách dùng `/me/conversations/**`, shop dùng `/seller/conversations/**` với đúng các endpoint 8.1, 8.3, 8.4, 8.5 (`GET /seller/conversations`, `GET /seller/conversations/{id}/messages`, `POST /seller/conversations/{id}/messages`, `POST /seller/conversations/{id}/read`); 8.2 (mở hội thoại) chỉ có phía khách. Gửi tin thời gian thực qua WebSocket (mục 13); REST dưới đây là đường chính để tải dữ liệu và là đường dự phòng để gửi.

### 8.1 `GET /me/conversations?cursor&limit=20` (shop: `GET /seller/conversations`)
```json
[
  {
    "id": 3301,
    "counterpart": { "type": "SHOP", "id": 15, "name": "TechZone Official", "avatar_url": null, "is_mall": true, "is_online": true, "last_active_at": "2026-06-08T14:32:00+07:00" },
    "last_message": { "type": "TEXT", "preview": "Dạ còn đủ màu đen bạn nhé!", "sent_at": "2026-06-08T14:32:00+07:00" },
    "unread_count": 1
  }
]
```
Phía shop `counterpart.type = CUSTOMER`. Ảnh / thẻ sản phẩm / thẻ đơn có `preview` = `null`, client hiện "[Hình ảnh]", "[Sản phẩm]", "[Đơn hàng]".
Phân trang cursor (`pagination.next_cursor`), `limit` 1–50; chỉ liệt kê hội thoại **đã có ít nhất một tin**, mới nhất trước. `summary.unread_total` = tổng chưa đọc phía người gọi (badge nút chat / nav Chat). Phía khách `counterpart.id` = `shop_id` (`vendor_profiles.id`); `is_online` = chủ shop đang có kết nối WebSocket; `last_active_at` = lần ngắt kết nối gần nhất.

### 8.2 `POST /me/conversations` — Mở (hoặc lấy) hội thoại với shop
**Màn hình:** "Chat ngay" (trang sản phẩm, trang shop), "Chat" (giỏ hàng, theo dõi đơn), "Liên hệ Shop"

```json
{ "shop_id": 15 }
```
`200` (đã có) / `201` (mới):
```json
{ "id": 3301, "counterpart": { "type": "SHOP", "id": 15, "name": "TechZone Official", "avatar_url": null, "is_mall": true, "is_online": true, "last_active_at": null }, "shop_stats": { "chat_response_rate": 98.0, "avg_response_minutes": 4 }, "unread_count": 0 }
```
`shop_stats` cho dòng "Phản hồi 98% · trong vài phút" (`chat_response_rate` = % hội thoại khách mở trong 30 ngày được shop trả lời **không tự động** trong 24 giờ — job hằng ngày; `avg_response_minutes` = trung vị phút tới tin trả lời đầu; cả hai `null` khi chưa đủ dữ liệu). Thẻ sản phẩm / đơn được gửi tự động khi mở từ trang sản phẩm / đơn: client gửi tiếp một tin `PRODUCT_CARD` / `ORDER_CARD` (8.4).

| Lỗi | Khi nào |
|---|---|
| `403 GNE-SEC-4030` | Tài khoản nhân viên / Admin (chỉ xem storefront) |
| `404 GNE-VND-4041` | Shop không tồn tại, chưa `VERIFIED` hoặc chủ shop không hoạt động |
| `409 GNE-SOC-4096` | Nhắn tin với shop của chính mình |

Shop bật tự trả lời và có lời chào → hội thoại **mới tạo** (hoặc mở lại sau ≥ 24 giờ không có tin) nhận ngay một tin lời chào `is_auto`.

### 8.3 `GET /me/conversations/{id}/messages?before=<cursor>&limit=30`
```json
[
  { "id": 99012, "sender": "THEM", "type": "TEXT", "text": "Dạ còn đủ màu đen bạn nhé!", "sent_at": "2026-06-08T14:32:00+07:00", "status": "SEEN" },
  { "id": 99010, "sender": "ME", "type": "PRODUCT_CARD", "product": { "id": 1, "name": "Tai nghe Bluetooth ANC Pro 5", "image_url": "...", "price": 389000 }, "sent_at": "...", "status": "SEEN" },
  { "id": 99011, "sender": "ME", "type": "ORDER_CARD", "order": { "id": 44, "code": "TR-20260608-000044" }, "sent_at": "...", "status": "DELIVERED" },
  { "id": 99013, "sender": "THEM", "type": "IMAGE", "image_url": "https://s3.genie.vn/chat-media/...?X-Amz-...", "sent_at": "...", "status": "SEEN" }
]
```
`sender` ∈ `ME, THEM`; `status` (chỉ ý nghĩa với tin của mình): server trả `DELIVERED` (đã lưu — "Đã nhận") hoặc `SEEN` (bên kia đã mở hội thoại — "Đã xem"); `SENT` / "Đang gửi…" chỉ tồn tại phía client tới khi có ack. Mới nhất trước; cuộn lên dùng `before=<next_cursor>` (cursor mờ), `limit` 1–50 (mặc định 30).
- `is_auto = true` với tin tự động của shop (lời chào / vắng mặt / tạm nghỉ — UC-VND-06): đứng tên shop, không tính tỉ lệ phản hồi.
- Thẻ sản phẩm trả thông tin **hiện tại** `{ id, variant_id, slug, name, image_url, price, is_available }` — sản phẩm đã ẩn / xóa → `is_available = false`, `price = null`. Thẻ đơn `{ id, code, status }`.
- Ảnh trong chat nằm bucket riêng tư `chat-media`: `image_url` là link ký tạm 10 phút, tạo lại mỗi lần đọc.
Mỗi tin có đủ các khóa `text`, `product`, `order`, `image_url`, `client_message_id` (khóa không dùng theo `type` là `null`, §0.5); `client_message_id` là UUID client gửi ở 8.4, trả lại để khớp bong bóng "Đang gửi…" (`null` với tin cũ / tin của bên kia).

### 8.4 `POST /me/conversations/{id}/messages` — Gửi tin
```json
{ "type": "TEXT", "text": "Sản phẩm còn hàng không?" }
```
Các dạng khác: `{ "type": "IMAGE", "image_object_key": "tmp/user/{id}/…" }` (khóa tạm của **chính người gửi**, `purpose = CHAT_IMAGE`), `{ "type": "PRODUCT_CARD", "product_id": 1, "variant_id": 25 }` (`variant_id` tùy chọn — mặc định biến thể còn bán giá thấp nhất), `{ "type": "ORDER_CARD", "order_id": 44 }`. Thêm `client_message_id` (UUID) để client khớp bong bóng "Đang gửi…" khi nhận lại; gửi lại cùng `client_message_id` trong 24 giờ → trả lại đúng tin đã lưu (`200`, không tạo tin mới). `201` → tin như 8.3. Chữ 1–2.000 ký tự (cắt khoảng trắng, bỏ ký tự điều khiển). Tối đa 20 tin / 10 giây / người (`429 GNE-RAT-4290`). Khách gửi tin lúc shop **vắng** (ngoài 08:00–22:00 giờ VN hoặc chủ shop không trực tuyến) → server gửi tin vắng mặt `is_auto` (tối đa 1 lần / hội thoại / 60 phút); shop đang tạm nghỉ → dùng tin tạm nghỉ (UC-VND-06, UC-VND-19). Người nhận không trực tuyến → thông báo in-app `CHAT_MESSAGE` (gộp một thông báo chưa đọc / hội thoại).

| Lỗi | Khi nào |
|---|---|
| `403 GNE-SOC-4031` | Đơn / sản phẩm không thuộc hội thoại này (sản phẩm phải của shop trong hội thoại và đang bán; đơn phải đúng cặp khách – shop) |
| `404 GNE-SYS-4040` | Hội thoại không phải của người gọi |
| `404 GNE-VND-4041` | Shop đã ngừng hoạt động (hội thoại cũ chỉ còn đọc) |
| `422 GNE-VAL-4220` | Tin rỗng / quá dài, ảnh không phải khóa tạm của người gửi, biến thể không thuộc sản phẩm |
| `429 GNE-RAT-4290` | Gửi quá 20 tin / 10 giây |

### 8.5 `POST /me/conversations/{id}/read` — Đánh dấu đã xem
`204`. Đặt `unread_count = 0`, bắn sự kiện "Đã xem" cho bên kia; thông báo `CHAT_MESSAGE` chưa đọc của hội thoại cũng được đánh dấu đọc.

### 8.6 `GET /me/conversations/{id}/orders?limit=10` (shop: `GET /seller/conversations/{id}/orders`) — Chọn đơn để gửi thẻ
**Màn hình:** nút "Gửi đơn" trong khung chat (hai phía). Đơn gần nhất **giữa đúng hai bên** của hội thoại, mới nhất trước; `limit` 1–20.
```json
[ { "id": 44, "code": "TR-20260608-000044", "status": "PENDING_PAYMENT", "total": 389000, "created_at": "2026-06-08T10:00:00+07:00", "item_count": 2, "thumbnail_url": "https://…" } ]
```

---

## 9. Mở shop

UC-VND-01 · **Màn hình:** Trở thành Người bán (form Tên Shop, Họ tên chủ shop, SĐT, Email, Ngành hàng, Loại hình, đồng ý Điều khoản) → modal "Xác minh Email mở Shop" → chuyển sang Seller Center màn KYC

### 9.1 `POST /me/shop-registrations` — Gửi đăng ký
```json
{ "shop_name": "TechZone Official", "owner_name": "Đặng Quốc Huy", "phone_number": "0912345678", "email": "shop@techzone.vn", "main_category_id": 1, "business_type": "BUSINESS", "accept_terms": true }
```
`business_type` ∈ `INDIVIDUAL` (Cá nhân), `HOUSEHOLD` (Hộ kinh doanh), `BUSINESS` (Doanh nghiệp). `202` → `$OtpChallenge` (`purpose = SHOP_REGISTRATION`, gửi tới **email tài khoản**).
**Sửa 2026-11-22:** email liên hệ của shop **luôn là email tài khoản** — trường `email` (tùy chọn) bị bỏ qua; web hiện ô chỉ đọc.

| Lỗi | Khi nào |
|---|---|
| `409 GNE-VND-4093` | Tài khoản đã có shop |
| `409 GNE-VND-4094` | Tên shop đã được dùng |

### 9.2 `POST /me/shop-registrations/{challenge_id}/confirm`
`{ "otp": "123456" }` → `201` `{ "shop_id": 15, "kyc_status": "NOT_SUBMITTED" }` (`shop_id` = `vendor_profiles.id`). Phiên hiện tại **không** bị thu hồi. Tài khoản được nâng lên `role = VENDOR` (vẫn mua hàng bình thường — `CUSTOMER < VENDOR`); client làm mới token (`POST /auth/sessions/refresh`) để có quyền `/seller`.

---

## 10. Seller Center — `/seller`

Vai trò `VENDOR`. Mọi truy vấn tự giới hạn trong shop của người gọi (chống IDOR — không nhận `shop_id` từ client). Cổng KYC: mục 0.9.

### 10.1 `GET /seller/me` — Khung Seller Center
**Màn hình:** sidebar (tên shop, chip trạng thái KYC, badge "Đơn hàng", "Chat"), menu tài khoản, banner KYC ở Tổng quan

```json
{
  "shop": { "id": 15, "name": "TechZone Official", "logo_url": null, "is_mall": true },
  "kyc_status": "VERIFIED",
  "badges": { "orders_to_confirm": 2, "unread_chats": 5 }
}
```
`kyc_status` ∈ `NOT_SUBMITTED, PENDING, AI_PROCESSING, MANUAL_REVIEW, VERIFIED, REJECTED, SUPPLEMENT_REQUESTED` — client gom `PENDING / AI_PROCESSING / MANUAL_REVIEW` thành "KYC đang chờ". Thông báo của shop: `GET /me/notifications`.

### 10.1b `GET /seller/search?q=TR-2026&limit=5` — Tìm nhanh
**Màn hình:** ô "Tìm đơn, sản phẩm…" trên header Seller Center (dropdown 2 nhóm; bấm đơn → tab Đơn hàng lọc theo mã, bấm sản phẩm → mở form sản phẩm)
```json
{
  "orders": [ { "id": 141, "code": "TR-20260608-000141", "customer_name": "Trần Thị Mai", "status": "CONFIRMED" } ],
  "products": [ { "id": 1, "name": "Tai nghe Bluetooth ANC Pro 5", "image_url": "...", "status": "PUBLISHED" } ]
}
```
Tìm theo mã đơn, tên khách, tên sản phẩm, SKU — chỉ trong shop của người gọi. Từ 2 ký tự, debounce 250 ms. Bỏ qua cổng KYC (trả rỗng khi chưa `VERIFIED`).

### 10.2 Tổng quan
UC-VND-08 · **Màn hình:** Tổng quan (Việc cần làm, Doanh thu 7 ngày / 30 ngày / 12 tháng, Tiền của shop, Đơn hàng gần đây, Đơn 30 ngày qua, Sản phẩm)

#### `GET /seller/dashboard`
```json
{
  "as_of": "2026-06-08",
  "work_queue": {
    "orders_to_confirm": 2,
    "orders_to_prepare": 2,
    "orders_overdue": 0,
    "orders_delivery_failed": 1,
    "return_requests": { "count": 2, "nearest_deadline_at": "2026-06-09T02:00:00+07:00" },
    "unread_chats": 5
  },
  "money": { "available": 12450000, "held": 1907600, "pending_withdrawal": 5000000, "cod_pending": 1950000 },
  "orders_30d": {
    "count": 100, "previous_count": 92,
    "visits": 3120, "previous_visits": 2786,
    "outcomes": { "COMPLETED": 81, "CANCELLED_BY_CUSTOMER": 4, "REJECTED_BY_SHOP": 2, "REFUNDED": 2, "IN_PROGRESS": 11 }
  },
  "products": { "PUBLISHED": 3, "PENDING_APPROVAL": 1, "DRAFT": 2, "REJECTED": 1 }
}
```
Tỉ lệ chuyển đổi = `count / visits`, client tự chia. Bảng "Đơn hàng gần đây": `GET /seller/orders?size=5`.

Luật (plan C10 D5, D9 — mốc giờ Việt Nam):
- `work_queue`: `orders_to_confirm` = tab *Chờ xác nhận* của 10.3 (online `PAID` chưa giao + COD `PENDING_PAYMENT`); `orders_to_prepare` = `CONFIRMED` + `PREPARING`; `orders_overdue` = phần trong đó đã quá hạn bàn giao (`handover.overdue` của 10.3); `orders_delivery_failed` = `DELIVERY_FAILED`; `return_requests` = yêu cầu `REQUESTED` chờ shop phản hồi, `nearest_deadline_at` = hạn phản hồi sớm nhất; `unread_chats` = Σ tin chưa đọc phía shop.
- `money`: `available` = số dư ví − tiền đang rút; `held` = Σ tiền shop nhận (`net_amount`) của ký quỹ `HELD` / `DISPUTED` / `FROZEN`; `pending_withdrawal`; `cod_pending` = Σ `net_amount` ký quỹ COD `PENDING_FUNDING` (cùng công thức `GET /seller/wallet`).
- `orders_30d`: 30 ngày gần nhất (gồm hôm nay) so 30 ngày liền trước — đơn và `outcomes` theo định nghĩa ở 10.9.
- `products`: số sản phẩm theo trạng thái (không tính `DELETED`).
- `revenue`: điểm theo ngày (`7d`, `30d`) hoặc tháng (`12m`, gồm tháng hiện tại), đủ điểm (điền 0). Không dữ liệu → mọi số `0`.

#### `GET /seller/analytics/revenue?range=30d`
`range` ∈ `7d, 30d, 12m` (12 tháng = các tháng đã chốt).
```json
{ "total": 46500000, "previous_total": 38680000, "points": [ { "label": "2026-05-10", "value": 1000000 } ] }
```
`previous_total` = `null` với `12m`. Doanh thu = tiền hàng trước hoa hồng.

### 10.3 Đơn hàng của shop
UC-LOG-16, UC-LOG-01, UC-LOG-02, UC-LOG-15 · **Màn hình:** Đơn hàng (tab Tất cả / Mới / Chờ chuẩn bị / Đang giao / Đã giao / Trả hàng / Đã hủy + badge; ô tìm mã đơn/khách; sắp xếp Mới nhất/Cũ nhất; thẻ đơn có lời nhắn của khách)

#### `GET /seller/orders`
| Query | Mô tả |
|---|---|
| `tab` | `NEW, TO_PREPARE, SHIPPING (alias DELIVERING), DELIVERED, RETURNS, CANCELLED` (bỏ trống = tất cả). Ánh xạ trạng thái ở mục 16.3. Tab "Trả hàng" dùng 10.4 |
| `q` | Mã đơn hoặc tên khách |
| `customer_id` | Đơn của một khách (menu "Gửi đơn hàng" trong chat của shop) |
| `sort` | `NEWEST` (mặc định), `OLDEST` |
| `from`, `to` | Ngày đặt `yyyy-MM-dd` theo giờ Việt Nam, tính cả hai đầu; bỏ trống một đầu = không giới hạn đầu đó. Số trên các tab (`summary.counts`) tính trong cùng khoảng ngày. `to` trước `from` hoặc sai định dạng → `422 GNE-VAL-4220` |
| `page`, `size` | |

```json
[
  {
    "id": 138,
    "code": "TR-20260608-000138",
    "status": "DELIVERING",
    "payment_method": "VNPAY",
    "customer": { "id": 20377, "name": "Lê Hoàng Phúc", "avatar_url": null },
    "ship_to": "Hải Châu, Đà Nẵng",
    "items": [ { "product_name": "Bàn phím cơ RGB", "variant_name": "Đen/Blue", "sku": "KB-RGB-BLK-BLUE", "quantity": 1, "unit_price": 459000 } ],
    "grand_total": 459000,
    "buyer_note": null,
    "cancelled_by": null, "cancel_reason": null, "cancel_note": null,
    "handover": null,
    "shipment": { "carrier": "JNT_EXPRESS", "tracking_code": "VN931042771", "status": "IN_TRANSIT", "carrier_status_text": "Đang trung chuyển" },
    "created_at": "2026-06-07T10:00:00+07:00",
    "allowed_actions": ["PRINT_LABEL"]
  }
]
```
- `allowed_actions` ⊆ `CONFIRM, REJECT, PREPARE, HAND_OVER, PRINT_LABEL, REDELIVER, CONFIRM_RETURN_REFUND`.
- `handover` như 7.2; đơn trễ hạn bàn giao luôn xếp đầu danh sách. `cancelled_by` ∈ `CUSTOMER, VENDOR, SYSTEM` và `cancel_reason` (mã 16.4) để client dịch — không hiện mã.
- `items[].variant_name` là tên chụp lúc đặt (`order_items.variant_name_snapshot`), shop đổi tên biến thể sau đó không ảnh hưởng; không có tên thì trả SKU. `items[].sku` để tìm hàng trong kho.
- `status = RETURN_PENDING` (v1.19) khi đơn `RETURNED_AWAITING_ACTION` (hãng đã hoàn hàng về shop), kèm `return_decision_due_at`; `allowed_actions = ["REDELIVER", "CONFIRM_RETURN_REFUND"]`. Giao lại → đơn `PREPARING` với vận đơn cũ `RETURNED` còn trong `shipment` → `HAND_OVER, REJECT` (từ chối được tới khi tạo vận đơn mới, v1.25).
- Badge trạng thái: `status` cho `NEW/CONFIRMED/PREPARING`, `shipment.status` + `carrier_status_text` khi đã giao ĐVVC ("Giao thất bại", "Đơn gặp sự cố"…).
- `summary.counts` theo tab (badge "Mới", "Chờ chuẩn bị").

#### `GET /seller/orders/{id}` — Chi tiết đơn
**Màn hình:** nút "Chi tiết" trên thẻ đơn → modal (trạng thái, phương thức, thời gian đặt, người nhận + địa chỉ, sản phẩm × số lượng, tổng khách trả, lời nhắn, hãng + mã vận đơn + trạng thái hãng, lý do từ chối)
```json
{
  "id": 141, "code": "TR-20260608-000141", "status": "CONFIRMED", "payment_method": "VNPAY", "created_at": "2026-06-08T14:22:00+07:00",
  "shipping_address": "$AddressSnapshot",
  "items": [ { "product_name": "Tai nghe ANC Pro 5", "variant_name": "Đen / Pro", "sku": "ANC5-BLK-PRO", "quantity": 1, "unit_price": 389000 } ],
  "grand_total": 778000,
  "buyer_note": "Gói kỹ giúp mình, đồ làm quà.",
  "shipment": null,
  "reject_reason": null,
  "money": { "subtotal": 778000, "shop_discount": 0, "refunded": 0, "gross_amount": 778000, "commission": 27230, "shop_shipping": 30000, "return_shipping": 0, "net_amount": 720770, "escrow_status": "HELD" },
  "allowed_actions": ["PREPARE"]
}
```
`money` đọc từ ký quỹ của đơn (chưa có ký quỹ → `null`): `gross_amount = subtotal − shop_discount − refunded`, `net_amount = gross_amount − commission − shop_shipping − return_shipping` (không âm). Voucher sàn, freeship của sàn và Điểm không nằm trong khối này vì sàn chịu.
Địa chỉ đầy đủ chỉ trả ở chi tiết (danh sách chỉ có `ship_to` rút gọn). (v1.19) Thêm `previous_shipments[] {carrier, tracking_code, status}` — vận đơn chiều đi trước khi đơn được giao lại; `redelivery_fee` — tổng phí các vận đơn giao lại (shop chịu); `refund {status, amount, reason}` — yêu cầu hoàn tiền mới nhất (hoặc `null`); `restocked` — hàng hoàn về đã cộng lại kho. `404 GNE-ORD-4041` nếu đơn không tồn tại hoặc không thuộc shop.

#### `POST /seller/orders/{id}/confirm` — Xác nhận đơn
`200` (envelope thành công). Đơn chuyển sang `CONFIRMED`. Khách nhận thông báo "Shop đã xác nhận đơn".

#### `POST /seller/orders/{id}/reject` — Từ chối đơn
```json
{ "reason_code": "OUT_OF_STOCK", "note": null }
```
`note` bắt buộc khi `reason_code = OTHER`. `200` (envelope thành công). Đơn chuyển sang `CANCELLED_BY_VENDOR` — tự nhả tồn kho, hoàn Điểm, voucher; đơn online tạo cảnh báo cho nhân viên hoàn tiền qua cổng CancellationRefunds.

#### `POST /seller/orders/{id}/prepare` — Chuẩn bị hàng
`200` (envelope thành công). Đơn chuyển sang `PREPARING`.

#### `POST /seller/orders/{id}/redeliver` — Giao lại hàng bị hoàn về
UC-LOG-03 (v1.19 — plan 2026-12-18) · `200`. `RETURNED_AWAITING_ACTION` → `PREPARING`; shop tạo vận đơn mới như bình thường (`shipping-quotes` → `shipments`). Mã gửi hãng thêm hậu tố `-G<lần giao>`; **phí vận đơn mới shop chịu** (cộng vào `shop_shipping_subsidy` của ký quỹ, trừ khi giải ngân, không vượt tiền hàng − hoa hồng). Khách nhận thông báo "Shop sẽ giao lại đơn hàng". Sai trạng thái → `409 GNE-ORD-4092`.

#### `POST /seller/orders/{id}/confirm-return-refund` — Kết thúc đơn hàng hoàn về và hoàn tiền
UC-LOG-03 (v1.19) · `200`. `RETURNED_AWAITING_ACTION` → `RETURNED_TO_VENDOR`; trả hàng về kho; đơn online → hoàn tiền hệ thống (như 7.4a); COD → đóng ký quỹ chưa thu + bút toán phí thật của mọi lượt vận chuyển, sàn chịu (kể cả đơn shop tự miễn ship). Sai trạng thái → `409 GNE-ORD-4092`.

#### `GET /seller/orders/{id}/shipping-quotes` — Báo giá hãng vận chuyển
**Màn hình:** modal "Yêu cầu lấy hàng (3PL)" (các hãng shop đã bật, phí, thời gian, hãng được chọn)
```json
[ { "carrier": "GHN", "fee": 24000, "estimated_days": 2, "is_selected": false }, { "carrier": "GHTK", "fee": 22000, "estimated_days": 3, "is_selected": true } ]
```
Chọn phí thấp nhất trong nhóm ETA không quá hãng nhanh nhất + 1 ngày. Nếu mọi hãng lỗi và GHN đang bật, dùng phí checkout. Không có hãng phù hợp trả 409 GNE-LOG-4092.

#### `POST /seller/orders/{id}/shipments` 🔁 — Bàn giao cho ĐVVC
`201`:
```json
{ "carrier": "GHTK", "tracking_code": "VN931042841", "status": "AWAITING_PICKUP" }
```
Gửi `{carrier?}` và Idempotency-Key. Đơn chuyển `READY_FOR_PICKUP`. Đã có vận đơn trả 409 GNE-LOG-4091. Hãng lỗi → `502 GNE-LOG-5021` ("Tạo vận đơn thất bại, thử lại").

#### `GET /seller/orders/{id}/shipping-label` — Phiếu gửi hàng
**Màn hình:** modal "Phiếu gửi hàng" / "In lại vận đơn"
Phản hồi application/pdf, khổ 100 × 150 mm, Code128, điện thoại che giữa, số tiền thu hộ cho COD. Mỗi món: số lượng × tên hàng, dòng phụ là tên biến thể và SKU.

### 10.4 Trả hàng (phía shop)
UC-SUP-02 · **Màn hình:** Đơn hàng › tab "Trả hàng" (mã yêu cầu, mã đơn, trạng thái, hạn "còn 31 giờ", khách, sản phẩm, phương án, lý do, ảnh + video bằng chứng, số tiền; nút Yêu cầu bổ sung / Từ chối / Đồng ý nhận lại hàng / Đồng ý hoàn tiền / Đã nhận hàng hoàn / Nhờ Sàn phân xử)

#### `GET /seller/refund-requests?status&page&size`
```json
[
  {
    "id": 231, "code": "RFN-0231",
    "order": { "id": 129, "code": "TR-20260608-000129" },
    "customer_name": "Hoàng Thu Trang",
    "items": [ { "product_name": "Tai nghe ANC Pro 5", "variant_name": "Trắng", "sku": "ANC5-WHT", "quantity": 1 } ],
    "request_type": "RETURN_AND_REFUND",
    "reason_code": "WRONG_SIZE_COLOR",
    "evidence": [ "$Media" ],
    "refund_amount": 389000,
    "status": "REQUESTED",
    "deadline_at": "2026-06-09T21:00:00+07:00"
  }
]
```

| Method & Path | Body | Kết quả |
|---|---|---|
| `POST /seller/refund-requests/{id}/request-evidence` | `{ "message": "Vui lòng quay rõ phần lỗi" }` | `AWAITING_EVIDENCE`; chỉ 1 lần (`409 GNE-SUP-4091`) |
| `POST /seller/refund-requests/{id}/approve` | `{ "resolution": "APPROVE_REFUND_ONLY" }` hoặc `APPROVE_WITH_RETURN` | Hoàn ngay / tạo vận đơn chiều về (`AWAITING_RETURN_SHIPMENT`) |
| `POST /seller/refund-requests/{id}/reject` | `{ "reason": "..." }` | `SHOP_REJECTED`, khách có 48 giờ khiếu nại |
| `POST /seller/refund-requests/{id}/confirm-return-received` | — | Hàng hoàn về kho → hoàn tiền, `APPROVED → REFUNDED` |
| `POST /seller/refund-requests/{id}/escalate` | — | `DISPUTED` (Nhờ Sàn phân xử) |

Mọi action trả `200` với yêu cầu đã cập nhật.

Hiện thực (v1.14 — plan C8 D4, D6, D7): thêm `GET /seller/refund-requests/{id}`; `POST /seller/refund-requests/{id}/evidence` `{ "evidence": [ { "object_key": "..." } ] }` (shop gửi bằng chứng trước khi sàn phân xử — `uploaded_by = VENDOR`; mỗi phần tử nhận thêm `media_type` ∈ `IMAGE, VIDEO`). Phản hồi thêm `deadline_at` (hạn bước hiện tại), `shop_message`, `evidence_requested`; `evidence[] { url (ký tạm 10 phút), media_type, name, uploaded_by, round }`, `round` = lần nộp (1 = lúc gửi yêu cầu, 2 = bổ sung). `status` có thêm `APPROVED` (đang hoàn), `REJECTED` (đã đóng), `RETURN_FAILED` (khách không gửi hàng trong 7 ngày). `APPROVE_WITH_RETURN` cho yêu cầu `REFUND_ONLY` / sai bước → `409 GNE-SUP-4093`; không phải yêu cầu của shop → `404 GNE-SUP-4041`. Từ chối giữ đơn `RETURN_REQUESTED`. `APPROVE_WITH_RETURN` tạo vận đơn chiều về cùng hãng của vận đơn đi (sau commit — hãng lỗi thì báo Staff tạo tay); webhook vận đơn `RETURN` `PICKED_UP` → ghi nhận đã gửi, `DELIVERED` → hoàn tiền. Yêu cầu hệ thống (hủy đơn đã trả) không hiện ở shop.

Bên có lỗi và phí ship (policy 11.4, `V40`): phần tử thêm `at_fault_party` ∈ `VENDOR, CARRIER` và `shipping_charge`:
```json
{ "at_fault_party": "VENDOR", "shipping_charge": { "return_fee": 30000, "outbound_fee": 30000, "total": 60000, "estimated": true } }
```
`return_fee` là phí chiều về, `outbound_fee` là phí chiều đi (chỉ khi lần này trả hết đơn). `estimated = true` khi chưa hoàn xong. Chọn `APPROVE_REFUND_ONLY` thì shop chỉ chịu `outbound_fee`. `shipping_charge = null` khi lỗi hãng hoặc yêu cầu bị đóng. Lý do lỗi hãng (`DAMAGED_IN_TRANSIT`, `NOT_RECEIVED`): `approve` trả về `DISPUTED` và chờ sàn xác nhận; shop im lặng 48 giờ cũng vậy (`escalated_by = SYSTEM`).

### 10.5 Sản phẩm
UC-CAT-09, UC-CAT-10, UC-CAT-11 · **Màn hình:** Sản phẩm (tab Tất cả / Đang bán / Bản nháp / Chờ duyệt / Không hợp lệ / Đã ẩn + số đếm; bảng Sản phẩm, SKU, Giá, Kho, Đã bán, Trạng thái; Sửa / Xem / Ẩn / Hiện / Xóa); Form 7 khối (Hình ảnh + video, Giấy tờ chứng thực, Thông tin cơ bản, Thông số kỹ thuật, Mô tả, Phân loại & Giá, Vận chuyển)

#### `GET /seller/products?status&q&page&size`
`status` ∈ `PUBLISHED, DRAFT, PENDING_APPROVAL, REJECTED, HIDDEN` (bỏ trống = tất cả).
```json
[ { "id": 1, "name": "Tai nghe Bluetooth ANC Pro 5", "image_url": "...", "variant_count": 4, "price_min": 389000, "stock_total": 38, "sold_count": 2100, "status": "PUBLISHED", "reject_reason": null, "is_locked": false } ]
```
`is_locked = true`: sàn đang khóa (11.11), shop không bật lại được. Sản phẩm `FLAGGED` (Gemini nghi ngờ) trả `status = PENDING_APPROVAL` cho shop — không lộ kết quả sàng lọc. `summary.counts` theo `status`.

#### `GET /seller/products/{id}` — Mở form sửa / xem
```json
{
  "id": 6,
  "status": "DRAFT",
  "reject_reason": null,
  "is_locked": false,
  "is_requeued": false,
  "images": [ { "object_key": "product-media/vendor/15/product/6/1.webp", "url": "..." } ],
  "video": null,
  "documents": [ { "id": 31, "file_name": "hoa-don-nhap-hang.pdf", "url": "https://s3.genie.vn/product-docs/...?X-Amz-..." } ],
  "name": "Bàn phím cơ RGB switch blue Full-size",
  "category_path": [ { "id": 1, "name": "Điện tử" }, { "id": 11, "name": "Máy tính & Laptop" }, { "id": 111, "name": "Bàn phím" } ],
  "brand": { "id": 9, "name": "Logitech" },
  "condition": "NEW",
  "origin": "Việt Nam",
  "specs": [ { "name": "Loại switch", "value": "Cherry MX Blue" } ],
  "description_html": "<p>…</p>",
  "option_groups": [ { "name": "Màu sắc", "values": [ { "value": "Đen", "image_object_key": null, "image_url": null } ] }, { "name": "Switch", "values": [ { "value": "Blue" }, { "value": "Red" } ] } ],
  "variant_image_group": "Màu sắc",
  "variants": [ { "id": 601, "options": ["Đen", "Blue"], "sku": "KB-BLK-BLU", "price": 459000, "stock": 54 } ],
  "weight_grams": 850,
  "dimensions_cm": { "length": 30, "width": 20, "height": 10 },
  "ships_from_province": { "id": 202, "name": "TP. Hồ Chí Minh" },
  "shipping_payer": "BUYER",
  "is_pre_order": false,
  "pre_order_days": null
}
```
`PENDING_APPROVAL` → chỉ xem ("Sản phẩm đang chờ duyệt. Bạn chỉ có thể xem…").

#### `POST /seller/products` — Thêm sản phẩm · `PUT /seller/products/{id}` — Sửa
Body (`$ProductInput`):
```json
{
  "submit": true,
  "name": "Bàn phím cơ RGB switch blue Full-size",
  "category_id": 111,
  "brand_id": 9,
  "condition": "NEW",
  "origin": "Việt Nam",
  "image_object_keys": ["tmp/product-media/...1.webp", "product-media/vendor/15/product/6/2.webp"],
  "video_object_key": null,
  "document_object_keys": ["tmp/product-docs/...pdf"],
  "specs": [ { "name": "Bảo hành", "value": "12 tháng chính hãng" } ],
  "description_html": "<p>…</p>",
  "option_groups": [ { "name": "Màu sắc", "values": [ { "value": "Đen", "image_object_key": "tmp/product-media/...jpg" } ] } ],
  "variant_image_group": "Màu sắc",
  "variants": [ { "id": null, "options": ["Đen", "Blue"], "sku": null, "price": 459000, "stock": 54 } ],
  "weight_grams": 850,
  "dimensions_cm": { "length": 30, "width": 20, "height": 10 },
  "shipping_payer": "SELLER",
  "is_pre_order": false,
  "pre_order_days": null
}
```
- `submit = false` → lưu `DRAFT` (không kiểm đủ trường). `submit = true` → `PENDING_APPROVAL`, gọi Gemini sàng lọc rồi vào hàng chờ Moderator.
- Ảnh đầu tiên là ảnh chính; giữ thứ tự mảng. 1–8 ảnh, ≤ 2 nhóm phân loại, ≤ 50 biến thể, giá > 0, tồn ≥ 0, mô tả ≤ 10.000 ký tự, đặt trước 7–30 ngày (chỉ khi shop bật Pre-order). `sku = null` → server tự sinh.
- Sửa sản phẩm đang bán mà đổi tên / ảnh / mô tả / danh mục / thương hiệu / giấy tờ → về `PENDING_APPROVAL`; chỉ đổi giá, tồn → giữ `PUBLISHED`. Phản hồi có `"requires_review": true|false` để giao diện báo trước.
- `ships_from_province` không nhận từ client: lấy từ địa chỉ lấy hàng của shop.

`201` / `200` → `{ "id": 6, "status": "PENDING_APPROVAL", "requires_review": true }`.

| Lỗi | Khi nào |
|---|---|
| `403 GNE-VND-4031` | Shop chưa `VERIFIED` (nút "Đăng bán" bị khóa) |
| `422 GNE-CAT-4222` | Ngành bắt buộc giấy tờ chứng thực mà chưa có (`details.field = "document_object_keys"`) |
| `422 GNE-CAT-4223` | Thiếu thông số bắt buộc của ngành (`details.missing_specs: ["Bảo hành"]`) |
| `422 GNE-VAL-4220` | Vi phạm giới hạn ở trên |

Hộp thoại "Có 3 phân loại đang có giá 0₫ và tồn kho 0" là cảnh báo phía client, không chặn.

**Hiện thực (2026-11-26, plan C1 D2–D8, D23, D24):**
- **Bỏ `free_shipping_threshold`** khỏi `$ProductInput` và `GET` chi tiết — ngưỡng miễn ship chỉ cấu hình ở cấp shop (10.11). `shipping_payer` (`BUYER` mặc định / `SELLER`) có hiệu lực thật khi checkout (6.8), có trong `GET` và `POST / PUT`; `SELLER` = Seller-paid Shipping: shop chịu phí ship của sản phẩm đó, trừ vào Net Amount.
- **`version`** (số nguyên) có trong `GET /seller/products/{id}`; `PUT` gửi lại để phát hiện sửa trên dữ liệu cũ — khác bản hiện tại → `409 GNE-CAT-4097` (`details.reason = STALE_VERSION`, tải lại form).
- **`document_file_names`** (tùy chọn, song song `document_object_keys`, như 10.12) — tên tệp gốc hiển thị cho Staff; thiếu thì lấy tên khóa.
- Gửi duyệt (`submit = true`) và mọi lần lưu sản phẩm đang bán / đã ẩn kiểm đủ luật: `category_id` (danh mục đang hiện), 1–8 ảnh, `weight_grams` 1–50.000 (**bắt buộc**), mỗi chiều kích thước 1–200 cm, giá 1.000–1.000.000.000₫, tồn 0–1.000.000; ≤ 2 nhóm phân loại × ≤ 20 giá trị, `options` của mỗi biến thể khớp đúng các nhóm, tổ hợp không trùng; `sku` theo `^[A-Za-z0-9._-]{1,100}$`, trùng toàn sàn → `422` (`errors[].field = variants[i].sku`, `DUPLICATE`); `≤ 30` thông số; mô tả ≤ 10.000 ký tự chữ (HTML được lọc whitelist — thẻ / thuộc tính lạ bị bỏ, ảnh chỉ nhận ảnh `product-media` của chính sàn); `is_pre_order` chỉ khi shop bật đặt trước. Lưu nháp chỉ cần `name`.
- Thông số lưu ở `products.specs_json` dạng `{ "<mã thuộc tính>": "<giá trị>" }` (khớp theo **tên** thuộc tính, không dấu, không phân biệt hoa thường); dòng không khớp thuộc tính nào giữ khóa = tên người bán nhập.
- Sửa biến thể không bao giờ ghi `reserved_count` (giữ chỗ của đơn): hạ tồn dưới số đang giữ chỗ → `422` (`variants[i].stock`, `BELOW_RESERVED`, `details.reserved`); bỏ biến thể đang giữ chỗ → `409 GNE-CAT-4094` (`details.variant_ids`). Biến thể bị bỏ → tồn về 0 + xóa mềm.
- **Ảnh theo phân loại cho nhiều nhóm (2026-11-27, V26):** `option_groups[].values[].image_object_key` nhận ở **mọi** nhóm (trước chỉ nhóm `variant_image_group`); lưu ở `products.option_images_json`. `variant_image_group` = **nhóm ảnh chính** — ảnh của SKU (giỏ, đơn hàng) lấy theo nhóm này; để trống thì server lấy nhóm đầu tiên có ảnh. `GET` chi tiết (10.5) và trang sản phẩm (5.6 `option_groups[].values[].image_url`) trả ảnh của mọi nhóm.
- **Thông số:** giá trị được xuống dòng, tối đa 1.000 ký tự; thứ tự dòng người bán sắp được giữ (khóa phụ `__order` trong `specs_json`, trang sản phẩm hiện đúng thứ tự đó).
- Lỗi mới: `422 GNE-CAT-4224` gửi duyệt khi shop chưa cấu hình kho lấy hàng (`details.field = "pickup_address"`); `409 GNE-CAT-4096` sửa sản phẩm đang chờ duyệt; `409 GNE-CAT-4097` thao tác không hợp với trạng thái.

#### `PATCH /seller/products/{id}` — Ẩn / mở bán lại
`{ "status": "HIDDEN" }` (chỉ từ `PUBLISHED`) hoặc `{ "status": "PUBLISHED" }` (chỉ từ `HIDDEN` do shop tự ẩn). `200` `{ id, status, requires_review: false }`. `409 GNE-CAT-4093` nếu bị sàn khóa; `409 GNE-CAT-4097` khi trạng thái hiện tại không cho phép (`details.current_status`); giá trị khác → `422 GNE-VAL-4220`.

#### `DELETE /seller/products/{id}` — Xóa (mềm)
`204`. Mọi trạng thái trừ đã xóa (đã xóa / của shop khác → `404`). `409 GNE-CAT-4094` khi còn đơn đang xử lý hoặc biến thể đang được giữ chỗ (`reserved_count > 0`). Biến thể và ảnh giữ nguyên (đơn cũ còn tham chiếu).

#### `GET /seller/categories/{id}/listing-rules` — Luật đăng bán theo ngành
UC-CAT-15 · **Màn hình:** chip "Gợi ý thông số", dòng "Bắt buộc với ngành này: Bảo hành", nhãn "Bắt buộc với ngành này" ở khối Giấy tờ
```json
{
  "category_id": 111,
  "commission_rate": 5.0,
  "requires_documents": false,
  "attributes": [ { "code": "warranty", "name": "Bảo hành", "data_type": "ENUM", "values": ["6 tháng", "12 tháng", "24 tháng"], "unit": null, "is_required": true, "is_variant_axis": false } ]
}
```
Gồm thuộc tính kế thừa từ ngành cha.

#### Thương hiệu
**Màn hình:** ô "Thương hiệu" (tìm + "Thêm "…" làm thương hiệu mới")

| Method & Path | Phản hồi |
|---|---|
| `GET /seller/brands?q=log&limit=10` | `[{ "id": 9, "name": "Logitech" }]` |
| `POST /seller/brands` `{ "name": "Akko" }` | `201` `{ "id": 41, "name": "Akko" }` (thương hiệu chưa xác minh); trùng tên → `200` trả bản có sẵn |

### 10.6 Danh mục toàn sàn & đề xuất danh mục
UC-CAT-17 · **Màn hình:** Danh mục toàn sàn (cây có số sản phẩm + hoa hồng; "Đề xuất của Shop" + trạng thái; modal Đề xuất danh mục mới)

#### `GET /seller/categories`
```json
[ { "id": 1, "name": "Điện tử", "commission_rate": 5.0, "product_count": 1284, "children": [ { "id": 11, "name": "Máy tính & Laptop", "commission_rate": 4.0, "product_count": 386 } ] } ]
```
Đủ 3 cấp, `children` lồng nhau (màn Danh mục toàn sàn chỉ hiện 2 cấp đầu; form voucher dùng cả 3).

#### `GET /seller/category-proposals`
```json
[ { "id": 81, "code": "CP-081", "name": "Thiết bị đeo thông minh", "parent": { "id": 1, "name": "Điện tử" }, "status": "PENDING", "reject_reason": null, "created_at": "2026-06-06T10:00:00+07:00" } ]
```

#### `POST /seller/category-proposals`
```json
{ "name": "Thiết bị đeo thông minh", "parent_id": 1, "reason": "Sản phẩm smartwatch chưa khớp danh mục nào" }
```
`parent_id = null` → đề xuất danh mục gốc. `201`.

| Lỗi | Khi nào |
|---|---|
| `409 GNE-CAT-4091` | Trùng tên danh mục có sẵn **cùng cha** (bỏ dấu, không phân biệt hoa) — `details.existing_category: { "id", "name" }`; trùng đề xuất đang chờ của chính shop — `details.field = "proposal"` |
| `422 GNE-CAT-4221` | Đã có 5 đề xuất đang chờ duyệt |
| `422 GNE-VAL-4220` | Tên ngoài 2–100 ký tự, lý do > 500, `parent_id` không tồn tại / đang ẩn, cha đã ở cấp 3 (`TOO_DEEP`) |

### 10.7 Khuyến mãi — Voucher shop & Flash Sale
UC-PRO-01, UC-PRO-05 · **Màn hình:** Khuyến mãi (banner Flash Sale đăng ký, 3 chỉ số, bảng mã giảm giá: Mã / Loại / Điều kiện / Đã dùng / Trạng thái / Kết thúc; Chỉnh sửa / Nhân bản / Tắt), modal "Tạo Voucher Shop", modal "Đăng ký Flash Sale"

#### `GET /seller/vouchers?status&page&size`
```json
[ { "id": 51, "code": "SALE15", "discount_type": "PERCENTAGE", "discount_value": 15, "max_discount": 50000, "min_order_value": 250000, "usage": { "used": 142, "limit": 500 }, "status": "ACTIVE", "valid_to": "2026-06-20T23:59:59+07:00" } ]
```
`status` ∈ `ACTIVE, SCHEDULED, ENDED, DISABLED` (bỏ = tất cả): `DISABLED` = shop / sàn đã tắt; `SCHEDULED` = chưa tới `valid_from`; `ENDED` = quá `valid_to`, hết lượt hoặc hết ngân sách; còn lại `ACTIVE`. Mỗi dòng có thêm `title` (server tự sinh), `scope`, `valid_from`. `summary`: `{ "active_count": 2, "usage_this_month": 522, "revenue_from_promotions_this_month": 8400000 }` (tháng theo giờ VN; doanh thu = tổng đơn `COMPLETED` có dùng voucher của shop — bằng 0 tới khi luồng đặt hàng áp voucher).

#### `GET /seller/vouchers/{id}` — Mở form sửa / nhân bản
→ `$ShopVoucherInput` + `id`, `title`, `type`, `status`, `usage`, `total_discount_used`, `locked_fields` (trường không sửa được nữa) và các trường chỉ có nghĩa với voucher sàn (`platform_share_percent`, `notification_body`, `is_coin_reward`, `vendor_scope`, `vendor_ids`, `excluded_vendor_ids`, `vendor_refs` — voucher shop luôn rỗng / mặc định). Shop gửi các trường này lên cũng bị bỏ qua.

#### `POST /seller/vouchers` · `PUT /seller/vouchers/{id}`
`$ShopVoucherInput`:
```json
{
  "code": "SUMMER2026",
  "discount_type": "PERCENTAGE",
  "discount_value": 15,
  "max_discount": 50000,
  "min_order_value": 200000,
  "usage_limit": 500,
  "usage_per_user": 1,
  "budget": 5000000,
  "valid_from": "2026-06-10T00:00:00+07:00",
  "valid_to": "2026-06-30T23:59:59+07:00",
  "scope": "CATEGORY",
  "category_ids": [13],
  "product_ids": [],
  "excluded_category_ids": [14],
  "excluded_product_ids": []
}
```
- `code` 6–12 ký tự `A-Z0-9` (chữ thường tự đổi HOA), duy nhất toàn hệ thống kể cả voucher đã kết thúc (`409 GNE-VCH-4092`). Nút "Tự tạo" sinh mã phía client.
- Tiêu đề **server tự sinh** từ điều kiện ("Giảm 15% tối đa 50.000₫ đơn từ 200.000₫", "Giảm 30.000₫ đơn từ 399.000₫").
- `PERCENTAGE`: `discount_value` 1–100, **bắt buộc** `max_discount` ≥ 1.000. `FIXED_AMOUNT`: 1.000–50.000.000 và `min_order_value ≥ discount_value`. **Voucher shop không có `FREESHIP`** → `422 GNE-VAL-4220` (`errors[].field = discount_type`, `code = NOT_ALLOWED`); shop muốn miễn ship thì đặt ngưỡng ở 10.11 hoặc `shipping_payer = SELLER` (10.5).
- `min_order_value` 0–1.000.000.000; `usage_limit` 1–1.000.000; `usage_per_user` 1–min(`usage_limit`, 100); `budget` (tùy chọn) ≥ mức giảm tối đa một lượt; `valid_from` không sớm hơn hiện tại 5 phút khi tạo; `valid_to > valid_from`, tối đa 180 ngày. Lỗi trả một lần `422 GNE-VAL-4220` + `errors[]` theo trường.
- `scope` ∈ `ALL` (tất cả sản phẩm shop), `CATEGORY` (cần `category_ids`, ≤ 20), `PRODUCT` (cần `product_ids`, ≤ 100, sản phẩm **của chính shop**); `excluded_category_ids` / `excluded_product_ids` chỉ dùng khi `scope ≠ PRODUCT`. Ngành cha gồm mọi ngành con. Loại trừ ngành trùng với, hoặc là cha của, một ngành trong `category_ids` → `422 GNE-VAL-4220` (`errors[].field = excluded_category_ids`, `code = OVERLAP`); luật này dùng cho cả voucher sàn (11.14).
- Voucher shop: `type = SHOP`, `funded_by = VENDOR`, `vendor_id` = người gọi (server tự đặt — không nhận từ body). Voucher của shop khác → `404`.
- **Sửa (`PUT`):** `SCHEDULED` chưa ai lưu → sửa mọi trường. `ACTIVE`, hoặc `SCHEDULED` đã có người lưu → chỉ được kéo dài `valid_to`, tăng `usage_limit`, tăng `budget`; đổi trường khác → `409 GNE-VCH-4094` `details.locked_fields`. `ENDED` / `DISABLED` → `409 GNE-VCH-4094` (dùng *Nhân bản*).
- `201` / `200` → voucher như danh sách.

#### `PATCH /seller/vouchers/{id}` — Tắt voucher
`{ "is_active": false }` → `200` (tắt bản `SCHEDULED` = huỷ lịch; tắt lại vẫn `200`). Chỉ tắt một chiều: `{ "is_active": true }` → `422`.

#### `GET /seller/flash-sales?registrable=true` — Chiến dịch đang mở đăng ký
```json
[ { "id": 2103, "name": "FLASH SALE 12.12", "starts_at": "2026-12-12T00:00:00+07:00", "ends_at": "2026-12-12T02:00:00+07:00", "registration_deadline": "2026-12-10", "max_items_per_shop": 20, "registered_count": 0 } ]
```

*Hiện thực Flash Sale (plan C6 D13 — 2026-12-03):* `registrable=false` → thêm chiến dịch shop đã đăng ký; mỗi dòng có `status`. Đăng ký theo **biến thể**: `eligible-products` trả mỗi SKU một dòng `{product_id, variant_id, name, variant_name, image_url, reference_price, max_flash_price, stock}` (SKU còn bán, còn tồn của sản phẩm `PUBLISHED`); `POST …/items` nhận `variant_id` (hoặc `product_id` khi sản phẩm chỉ có 1 biến thể); `reference_price` = **giá bán hiện tại** (TLCN chưa lưu lịch sử giá 30 ngày). Còn đăng ký được khi chiến dịch `DRAFT` và chưa qua hết ngày `registration_deadline` (giờ VN). Đăng ký lại → ghi đè và về `PENDING`. Lỗi `GNE-PRO-4221` có `details.field` (`flash_price` + `max_flash_price` / `flash_stock` + `stock`); `GNE-PRO-4223` có `details.reason` (`DEADLINE_PASSED` / `MAX_ITEMS_REACHED`).

#### `GET /seller/flash-sales/{id}/eligible-products` — Ô chọn "Sản phẩm / SKU"
```json
[ { "product_id": 1, "name": "Tai nghe ANC Pro 5", "reference_price": 389000, "max_flash_price": 330650, "stock": 38 } ]
```
`reference_price` = giá bán thấp nhất 30 ngày; `max_flash_price` = 85% (giá Flash phải thấp hơn ít nhất 15%).

#### `GET /seller/flash-sales/{id}/items` — Đã đăng ký, chờ sàn duyệt
`[{ "id": 7, "product_id": 1, "name": "Tai nghe ANC Pro 5", "flash_price": 299000, "flash_stock": 30, "status": "PENDING", "review_note": null }]` — `review_note` = lý do sàn từ chối.

#### `POST /seller/flash-sales/{id}/items` — Đăng ký sản phẩm
```json
{ "product_id": 1, "flash_price": 299000, "flash_stock": 30 }
```
Đăng ký lại cùng sản phẩm → ghi đè (upsert). `201`.

| Lỗi | Khi nào |
|---|---|
| `422 GNE-PRO-4221` | Giá Flash > `max_flash_price` hoặc số suất ngoài 1..tồn kho |
| `422 GNE-PRO-4223` | Quá `max_items_per_shop` / quá hạn đăng ký |

### 10.8 Đánh giá (phía shop)
UC-SOC-04, UC-SOC-05 · **Màn hình:** Đánh giá (khối điểm TB + phân bố sao; tab Tất cả / Chưa phản hồi / Cần chú ý ≤ 3★; thẻ đánh giá; Phản hồi ≤ 500 ký tự, không chứa SĐT; Báo cáo)

#### `GET /seller/reviews?filter&page&size`
`filter` ∈ `ALL, UNREPLIED, LOW_RATING` ("Cần chú ý": ≤ 3★ **hoặc** AI gắn `NEGATIVE` với `score` ≥ 0,85); `page` (từ 1), `size` (1–50, mặc định 20); mới nhất trước. Gồm cả đánh giá đã bị ẩn (`is_visible = false`).
```json
[
  { "id": 5520, "reviewer": { "display_name": "Lê H. Phúc", "avatar_url": null }, "rating": 2, "product_id": 18, "product_name": "Bàn phím cơ RGB", "variant_name": "Blue switch", "content": "Một phím bị kẹt, mong shop hỗ trợ đổi.", "media": [ "$Media" ], "created_at": "2026-06-05T09:00:00+07:00", "reply": null, "is_reported_by_me": false, "is_visible": true, "sentiment": { "label": "NEGATIVE", "score": 0.91 } }
]
```
`sentiment` (UC-AI-07) = `null` khi chưa phân tích / không có chữ — chỉ shop và kiểm duyệt thấy.
`summary`: `{ "rating_avg": 4.7, "rating_count": 1109, "distribution": { "5": 842, "4": 196, "3": 48, "2": 14, "1": 9 }, "counts": { "ALL": 1109, "UNREPLIED": 2, "LOW_RATING": 71 } }`.

#### `PUT /seller/reviews/{id}/reply`
`{ "content": "Cảm ơn bạn đã ủng hộ shop" }` → `200` `{ "content": "...", "replied_at": "..." }`. `422 GNE-SOC-4221` chứa số điện thoại; `409 GNE-SOC-4094` đã phản hồi; đánh giá không thuộc shop → `404 GNE-SYS-4040`. `content` 1–500 ký tự (bỏ thẻ HTML). SĐT = cụm chữ số (ngăn bởi khoảng trắng / `.` / `-`, không dính chữ hay số khác) chuẩn hóa thành `0[35789]` + 8 số, `84…` hoặc `+84…`; mã đơn `TR-…`, giá tiền không bị chặn. Sau commit khách nhận thông báo `REVIEW_REPLIED` ("Người bán [Tên Shop] vừa phản hồi đánh giá của bạn", `link.type = PRODUCT`).

Báo cáo vi phạm: `POST /reviews/{id}/reports` (mục 7.10).

### 10.9 Phân tích bán hàng
UC-VND-08 · **Màn hình:** Phân tích (chọn Hôm nay / 7 ngày qua / 30 ngày qua / Tùy chọn ngày; 4 ô Doanh thu gộp, Đơn hàng, Lượt truy cập, Tỉ lệ chuyển đổi; biểu đồ doanh thu; Tiền thực về shop; Đơn kết thúc thế nào + sức khỏe shop; Nguồn truy cập; Sản phẩm bán chạy)

#### `GET /seller/analytics/overview?range=7d` (hoặc `range=custom&from=2026-06-01&to=2026-06-08`)
`range` ∈ `today, 7d, 30d, custom`.
```json
{
  "period": { "from": "2026-06-02", "to": "2026-06-08", "comparison_label": "PREVIOUS_7_DAYS" },
  "revenue": { "gross": 12600000, "previous": 10800000 },
  "orders": { "count": 29, "previous": 24 },
  "visits": { "count": 860, "previous": 760 },
  "chart": { "granularity": "DAY", "points": [ { "label": "2026-06-02", "value": 1600000 } ] },
  "net_revenue": { "net": 11674000, "commission": 630000, "commission_rate": 5.0, "shop_voucher_cost": 296000 },
  "outcomes": { "COMPLETED": 17, "CANCELLED_BY_CUSTOMER": 1, "REJECTED_BY_SHOP": 1, "REFUNDED": 0, "IN_PROGRESS": 10 },
  "health_30d": { "lost_disputes": 1, "auto_confirmed_orders": 2 }
}
```
- `chart.granularity` = `HOUR` khi `today`.
- Tỉ lệ chuyển đổi và tỉ lệ shop hủy/từ chối client tự tính.
- `net = gross − commission − shop_voucher_cost` (voucher sàn và Điểm do sàn chịu).
- `comparison_label` ∈ `PREVIOUS_DAY` (today), `PREVIOUS_7_DAYS`, `PREVIOUS_30_DAYS`, `PREVIOUS_PERIOD` (custom); kỳ so sánh = kỳ liền trước cùng số ngày. `custom`: `from`, `to` dạng `YYYY-MM-DD`, `from ≤ to ≤ hôm nay`, ≤ 365 ngày — sai → `422 GNE-VAL-4220`.
- Số liệu báo cáo cache Redis 5 phút (`analytics:vendor:{id}:…`) — trễ tối đa 5 phút so với đơn mới.

**Bảng định nghĩa chỉ số (dùng chung 10.2, 10.9 — plan C10 D9):**

| Chỉ số | Định nghĩa |
|---|---|
| Đơn của kỳ | Đơn của shop có mốc *ghi nhận* trong kỳ: VNPay / VietQR → `payment_confirmed_at`; COD → `confirmed_at` (shop xác nhận). Đơn hủy trước khi trả tiền / xác nhận không có mốc nên không tính |
| `revenue.gross` (doanh thu gộp) | Σ `orders.sub_total` (tiền hàng trước mọi giảm giá) của đơn của kỳ |
| `commission` | Σ `order_items.commission_amount` của đơn của kỳ; `commission_rate` = `commission / gross × 100` (1 chữ số lẻ) |
| `shop_voucher_cost` | Σ `order_items.shop_discount` (voucher shop) của đơn của kỳ |
| `visits` | Σ `product_view_stats.view_count` sản phẩm của shop, `stat_date` trong kỳ |
| `outcomes` | Đơn của kỳ theo trạng thái hiện tại: `COMPLETED` (`COMPLETED`, `DELIVERED`, COD `PAID` đã giao), `REJECTED_BY_SHOP` (shop hủy / từ chối), `CANCELLED_BY_CUSTOMER` (hủy khác), `REFUNDED` (trả hàng / hoàn tiền), `IN_PROGRESS` (còn lại) |
| `health_30d.lost_disputes` | Yêu cầu trả hàng của shop được sàn phán `REFUND_NOW` / `RETURN_THEN_REFUND` trong 30 ngày (`CARRIER_FAULT` không tính) |
| `health_30d.auto_confirmed_orders` | Đơn `auto_confirmed` có `confirmed_at` trong 30 ngày |
| Nguồn truy cập | `SEARCH`; `HOME` = `HOME_FEED` + `SHOP_PAGE`; `PROMOTION`; `EXTERNAL` = `EXTERNAL_LINK`. `conversion_rate` của nguồn = `null` (lượt xem chưa gắn với đơn) |
| Top sản phẩm | Gộp `order_items` theo sản phẩm của đơn của kỳ: `sold` = Σ `quantity`, `revenue` = Σ `line_total`, `revenue_share_percent` = `revenue / gross × 100`, `conversion_rate` = số đơn có sản phẩm / khách xem duy nhất (`unique_visitor_count`) × 100 — `null` khi chưa có lượt xem |

#### `GET /seller/analytics/traffic-sources?range=30d`
```json
[ { "source": "SEARCH", "visits": 1435, "share_percent": 46.0, "conversion_rate": 3.9 } ]
```
Nguồn: `product_view_stats`.

#### `GET /seller/analytics/top-products?range=30d&limit=5`
```json
[ { "product_id": 1, "name": "Tai nghe ANC Pro 5", "image_url": "...", "sold": 38, "revenue": 14782000, "revenue_share_percent": 31.8, "conversion_rate": 8.2 } ]
```
`summary.total_revenue` cho dòng "Đóng góp tính trên 46,5tr doanh thu gộp".

#### `GET /seller/analytics/sentiment?range=7d` — Cảm xúc đánh giá (hiện thực plan C7)
UC-AI-07 · **Màn hình:** khối "Cảm xúc đánh giá" ở Phân tích (thanh Tích cực / Trung lập / Tiêu cực, tỉ lệ tích cực so với kỳ trước, sản phẩm bị chê nhiều nhất, "Xem đánh giá")
`range` như overview.
```json
{ "analyzed_count": 64, "positive": 47, "neutral": 9, "negative": 8, "previous_positive": 41, "most_negative_product": { "product_id": 18, "name": "Bàn phím cơ RGB", "negative": 4 },
  "weekly": [ { "week_start": "2026-06-01", "positive": 12, "neutral": 2, "negative": 3 } ],
  "top_negative_products": [ { "product_id": 18, "name": "Bàn phím cơ RGB", "negative": 4 } ] }
```
`range` ∈ `today, 7d, 30d, 90d, custom` (`custom` cần `from`, `to` dạng `YYYY-MM-DD`, ≤ 366 ngày), mốc theo giờ Việt Nam; `previous_*` = kỳ liền trước cùng độ dài. Chỉ tính đánh giá **đang hiện**, có chữ, `score ≥ 0,6` (LLD 9.8; UC-AI-07 b5); `weekly` theo tuần bắt đầu thứ Hai; `top_negative_products` ≤ 5 (UC-VND-08 b8). Cache Redis `sentiment:vendor:{id}:{range}…` 10 phút, xóa theo tiền tố khi AI Worker trả kết quả mới của shop.

### 10.10 Ví & Escrow
UC-VND-20, UC-ADM-04 · **Màn hình:** Ví & Escrow (Số dư khả dụng, Đang giữ, Doanh thu 30 ngày, Chờ đối soát COD, Đang rút, "Cách tính tiền về ví", Sổ giao dịch ví có lọc tháng / loại / tìm, Xuất CSV), modal "Yêu cầu rút tiền"

#### `GET /seller/wallet`
```json
{
  "available_balance": 12450000,
  "held_balance": 1907600,
  "cod_pending": 1950000,
  "pending_withdrawal": 5000000,
  "revenue_30d": { "value": 46500000, "previous": 38680000 },
  "commission_example": { "gross": 778000, "commission_rate": 5.0, "commission": 38900, "shipping": 0, "net": 739100 },
  "payout_account": { "bank_name": "Vietcombank", "account_holder": "DANG QUOC HUY", "account_number_masked": "•••• •••• 6712", "is_verified": true },
  "min_withdrawal": 100000,
  "outstanding_debt": 0
}
```
`commission_example.shipping` = phí ship shop chịu (miễn ship, giao lại, trả hàng do lỗi shop); `net = gross − commission − shipping`. `commission_example` lấy từ đơn bán gần nhất chưa bị hoàn hết (chưa bán đơn nào → `gross = 0`, `commission_rate` = hoa hồng mặc định của sàn). `payout_account = null` → modal rút tiền hiện "Thêm ở Cài đặt".
Hiện thực (plan C9 D1): `available_balance = balance − pending_withdrawal`; `held_balance` = Σ `net_amount` ký quỹ `HELD / FROZEN / DISPUTED`; `cod_pending` = Σ `net_amount` ký quỹ `PENDING_FUNDING`; `revenue_30d` = Σ (`gross_amount − refunded_amount`) ký quỹ tạo trong 30 ngày gần nhất / 30 ngày trước đó (trừ ký quỹ `REFUNDED`). `outstanding_debt` = Σ `vendor_debts.remaining` còn mở: phí ship trả hàng chưa thu đủ, trừ dần vào các lần giải ngân sau. `Cache-Control: no-store`.

#### `GET /seller/wallet/transactions?month=2026-06&type=SALE&q=TR-2026&page&size`
`type` ∈ `SALE, RELEASE, PAYOUT, REFUND, RETURN_SHIPPING`.
```json
[ { "id": 90012, "created_at": "2026-06-08T14:22:00+07:00", "reference_code": "TR-20260608-000141", "type": "SALE", "description": "Bán hàng — vào escrow", "gross_amount": 778000, "commission_amount": 38900, "net_amount": 739100, "state": "HELD" } ]
```
`state` ∈ `HELD` (Escrow), `AVAILABLE` (Khả dụng), `PAYOUT_PENDING` (Chờ duyệt), `PAYOUT_DONE` (Đã rút), `REFUNDED` (Hoàn), `DEDUCTED` (Đã trừ — dòng `RETURN_SHIPPING`: phí ship trả hàng hoặc trừ nợ). `summary.available_months: ["2026-06", "2026-05"]` cho ô chọn tháng. Đây là **sổ hợp nhất** từ `escrow_ledgers` + `wallet_transactions` + lệnh rút còn mở (xem mục 17).
Hiện thực (plan C9 D6): `month` = `YYYY-MM` theo giờ VN (mặc định tháng hiện tại); `q` tìm theo mã tham chiếu (mã đơn `TR-…`, `PAYOUT-…`); `page` ≥ 1, `size` 1–100 (mặc định 20) — vỏ phân trang số (0.4). `summary`: `month`, `available_months` (≤ 24 tháng, luôn có tháng đang xem), `total_in` / `total_out` (Σ `net_amount` dương / âm của bộ lọc). Nguồn: ký quỹ → `SALE` (`HELD` khi còn giữ / chờ COD / khiếu nại, `AVAILABLE` khi đã giải ngân, `REFUNDED`; bỏ ký quỹ đơn COD hủy chưa nhận đồng nào), `CREDIT_ESCROW_RELEASE` / `CREDIT_ADJUSTMENT` → `RELEASE`, `DEBIT_WITHDRAWAL` → `PAYOUT` (`PAYOUT_DONE`), `DEBIT_REFUND` / `DEBIT_ADJUSTMENT` → `REFUND`, lệnh rút `PENDING / APPROVED` → `PAYOUT` (`PAYOUT_PENDING`, số âm). Sai tham số → `422 GNE-VAL-4220`.

#### `GET /seller/wallet/transactions/export?month=2026-06&type=` → `text/csv`
Cột: Thời gian, Mã tham chiếu, Loại, Diễn giải, Doanh thu, Phí hoa hồng, Shop thực nhận. Tên tệp `so-giao-dich-vi-06-2026.csv`. Cùng bộ lọc `month / type / q`; UTF-8 có BOM, thoát công thức (`SafeCsv`), tối đa 10.000 dòng; 10 lần / phút / shop (`429 GNE-RAT-4290`).

#### `POST /seller/withdrawals` 🔁 🔐 `purpose = WITHDRAWAL`
```json
{ "amount": 5000000 }
```
`201`:
```json
{ "id": 13, "code": "PAYOUT-0013", "amount": 5000000, "status": "PENDING", "bank_account_masked": "Vietcombank ••6712", "requested_at": "2026-06-08T09:00:00+07:00" }
```
Tiền chuyển từ khả dụng sang "Đang rút"; kế toán duyệt trong 24 giờ làm việc. `balance` **chưa** trừ (chỉ `pending_withdrawal += amount` — ENTITY 6.4 mục d); trừ khi lệnh `COMPLETED`. Gửi lại cùng `Idempotency-Key` → trả lại lệnh đã tạo (`201`). `code` = `PAYOUT-{id:0000}`; nội dung chuyển khoản tương ứng `TRWD{id:0000}`. Xin OTP `WITHDRAWAL` khi chưa có tài khoản nhận tiền đã xác minh → `403 GNE-WAL-4032` ngay ở `POST /me/otp-challenges` (3.5).

| Lỗi | Khi nào |
|---|---|
| `422 GNE-WAL-4221` | Dưới 100.000₫ |
| `400 GNE-WAL-4001` | Vượt số dư khả dụng |
| `403 GNE-WAL-4032` | Chưa có tài khoản nhận tiền đã xác minh (`details.next = "/seller/settings"`) |
| `409 GNE-WAL-4093` | Shop đang có lệnh rút chờ xử lý (tối đa 1 lệnh mở / ví — plan C9 D4) |
| `409 GNE-WAL-4095` | Ví đang khóa để kiểm tra (`balance_hash` lệch — đã báo nhân viên) |
| `422 GNE-AUTH-4222` / `410 GNE-AUTH-*` | Thiếu / sai / hết hạn OTP bước 2 (0.7) |

### 10.11 Cài đặt Shop
UC-VND-05, UC-VND-06, UC-VND-07, UC-VND-19, UC-VND-21 · **Màn hình:** Cài đặt (Thông tin gian hàng: ảnh bìa, logo, tên — đổi 1 lần/30 ngày, mô tả; Vận chuyển: 5 hãng + freeship từ X₫; Địa chỉ lấy hàng GHN + GHN Shop ID; Tài khoản nhận tiền; Tuỳ chọn vận hành: tự trả lời chat, Pre-order, Chế độ nghỉ; Bảo mật)

#### `GET /seller/settings` — Tải toàn bộ trang (1 lời gọi)
```json
{
  "profile": { "shop_name": "TechZone Official", "description": "Thiết bị công nghệ chính hãng — bảo hành 12 tháng.", "logo_url": null, "cover_url": "...", "next_rename_allowed_at": null },
  "shipping": { "carriers": { "GHN": true, "GHTK": true, "VIETTEL_POST": false, "JNT_EXPRESS": false, "GENIE_EXPRESS": false }, "free_shipping_enabled": true, "free_shipping_threshold": 99000 },
  "pickup_address": { "phone_number": "0912345678", "province": "$Region", "ward": { "code": "27478", "name": "Phường Tân Thuận" }, "address_line": "Kho TechZone, 88 Nguyễn Văn Linh", "ghn_shop_id": 884120 },
  "payout_account": { "bank_name": "Vietcombank", "account_holder": "DANG QUOC HUY", "account_number_masked": "•••• •••• 6712", "is_verified": true },
  "auto_reply": { "enabled": true, "greeting": "Chào bạn, shop có thể giúp gì cho bạn?", "away_message": "Hiện tại shop đang bận…" },
  "pre_order_enabled": false,
  "vacation": null
}
```
`vacation` khi đang nghỉ: `{ "ends_at": "2026-07-15T00:00:00+07:00", "message": "Shop đang tạm nghỉ…" }`.

#### `PATCH /seller/settings` — "Lưu cài đặt" / "Lưu tin nhắn"
Gửi khối nào cập nhật khối đó:
```json
{
  "profile": { "shop_name": "TechZone Official", "description": "…", "logo_object_key": "tmp/avatar-assets/...png", "cover_object_key": null },
  "shipping": { "carriers": { "GHN": true, "GHTK": true, "VIETTEL_POST": false, "JNT_EXPRESS": false, "GENIE_EXPRESS": false }, "free_shipping_enabled": true, "free_shipping_threshold": 99000 },
  "auto_reply": { "enabled": true, "greeting": "…", "away_message": "…" },
  "pre_order_enabled": false
}
```
`200` → như `GET`. `free_shipping_threshold` (Freeship Threshold — ngưỡng miễn ship của shop) ≥ 0, xét trên tiền gốc của shop trước voucher, shop chịu phí; `free_shipping_enabled = false` = tắt, lưu `NULL`.

| Lỗi | Khi nào |
|---|---|
| `409 GNE-VND-4091` | Đổi tên shop lần 2 trong 30 ngày (`details.next_rename_allowed_at`) |
| `422 GNE-VND-4221` | Tắt hết hãng vận chuyển |
| `422 GNE-VAL-4220` | `free_shipping_enabled = true` mà `free_shipping_threshold` trống hoặc âm |
| `422 GNE-VND-4222` | Bật tự trả lời mà cả 2 nội dung đều rỗng |

#### `PUT /seller/pickup-address` — "Lưu và Đồng bộ với GHN"
UC-VND-05
```json
{ "phone_number": "0912345678", "province_id": 79, "ward_code": "27478", "address_line": "Kho TechZone, 88 Nguyễn Văn Linh" }
```
`200` khối `pickup_address` như `GET` (`phone_number`, `province`, `ward`, `address_line`, `ghn_shop_id`) — địa giới 2 cấp, không có quận. Tên tỉnh / phường do server tra từ mã. Chỉ shop `VERIFIED`.

| Lỗi | Khi nào |
|---|---|
| `403 GNE-VND-4031` | Shop chưa `VERIFIED` (`details.kyc_status`) |
| `422 GNE-VAL-4220` | `phone_number` không đúng `^0\d{9,10}$`, thiếu trường, `ward_code` không thuộc `province_id` (`details.field = ward_code`) |
| `502 GNE-LOG-5022` | GHN lỗi / hết thời gian chờ — không lưu, kho cũ giữ nguyên |

#### Tài khoản nhận tiền
UC-VND-07 · **Màn hình:** modal "Cập nhật tài khoản nhận tiền" (Ngân hàng, Tên chủ TK, Số TK → "Xác minh chính chủ" → OTP → "Xác nhận & lưu"), modal "Xóa tài khoản" (OTP)

| Method & Path | Body | Phản hồi |
|---|---|---|
| `POST /seller/payout-account/verification` | `{ "bank_code": "VCB", "account_number": "0071000006712", "account_holder": "Đặng Quốc Huy" }` | `200` `{ "matched": true, "normalized_holder": "DANG QUOC HUY" }`; `422 GNE-WAL-4222` tên không khớp CCCD (`details.kyc_name`) |
| `PUT /seller/payout-account` 🔐 `PAYOUT_ACCOUNT_UPDATE` | như trên | `200` `payout_account` |
| `DELETE /seller/payout-account` 🔐 `PAYOUT_ACCOUNT_DELETE` | — | `204`; `409 GNE-WAL-4091` còn lệnh rút đang chờ |

`GET /seller/payout-account` → `payout_account` hoặc `null` (số tài khoản che — thêm 2026-11-18). Danh sách ngân hàng: `GET /public/banks` → `[{ "code": "VCB", "name": "Vietcombank" }]` (dùng chung cho modal trả hàng của khách).

#### Chế độ nghỉ
UC-VND-19 · **Màn hình:** công tắc "Chế độ nghỉ (Vacation)" → modal "Bật chế độ nghỉ" (mở lại ngày ≤ 30 ngày, tin nhắn tự động; nếu còn đơn chưa bàn giao thì liệt kê)

| Method & Path | Body | Phản hồi |
|---|---|---|
| `PUT /seller/vacation` | `{ "ends_at": "2026-07-15T00:00:00+07:00", "message": "Shop đang tạm nghỉ…" }` | `200` `vacation`; `409 GNE-VND-4092` còn đơn chưa bàn giao (`details.pending_order_codes`); `422 GNE-VND-4224` quá 30 ngày / ngày trong quá khứ |
| `DELETE /seller/vacation` | — | `204` (mở bán lại; gọi lại vẫn `204`) |

Luật (plan C10 D1–D4): `ends_at` > hiện tại và ≤ hiện tại + 30 ngày (web gửi 00:00 giờ VN của ngày mở lại); `message` ≤ 300 ký tự, rỗng = không lời nhắn (`422 GNE-VAL-4220` khi quá dài). Nghỉ bắt đầu ngay. Đơn chặn bật nghỉ: COD `PENDING_PAYMENT`, `PAID` chưa giao, `CONFIRMED`, `PREPARING` — `details.pending_order_codes` là **mảng** mã đơn (≤ 20, mới trước). Đang nghỉ mà gọi lại `PUT` → chỉ đổi ngày mở lại / lời nhắn, không kiểm đơn. Trong thời gian nghỉ: giỏ / mua bị chặn (`unavailable_reason = SHOP_ON_VACATION`), đặt hàng → `409 GNE-ORD-4093`, voucher của shop không xuất hiện ở `GET /public/vouchers?shop_id=` và bộ lọc `has_shop_voucher` (5.3), chat tự trả `message`. Hết `ends_at` → job hằng giờ tự mở lại (12.2). Cache trang shop / sản phẩm / voucher công khai xóa sau commit.

#### Bảo mật
Dùng chung `/me/login-methods`, `/me/password/verify`, `PUT /me/password` (mục 3.3–3.4) — tài khoản shop là tài khoản người mua của chủ shop.

### 10.12 Hồ sơ KYC
UC-VND-02, UC-VND-03, UC-VND-04 · **Màn hình:** Hồ sơ KYC (băng trạng thái Chưa nộp / Chờ duyệt / Đã duyệt / Từ chối + "Yêu cầu nhân viên xem xét" / Cần bổ sung + hạn 7 ngày; Thông tin người bán: Tên shop, Loại hình, Số CCCD, MST, Người đại diện; Giấy tờ: CCCD mặt trước, mặt sau, GPKD (Hộ KD/DN); selfie tải lên hoặc chụp camera có kiểm tra người thật; đồng ý sinh trắc; Lưu nháp; Gửi duyệt KYC / Gửi lại hồ sơ)

#### `GET /seller/kyc`
```json
{
  "status": "SUPPLEMENT_REQUESTED",
  "shop_name": "TechZone Official",
  "business_type": "BUSINESS",
  "identity_number": "079096001234",
  "tax_code": "0312345678",
  "representative": "Đặng Quốc Huy",
  "documents": {
    "ID_FRONT": { "file_name": "cccd-truoc.jpg", "size_bytes": 2202009 },
    "ID_BACK": { "file_name": "cccd-sau.jpg", "size_bytes": 1992294 },
    "BUSINESS_LICENSE": { "file_name": "gpkd.pdf", "size_bytes": 3565158 },
    "SELFIE": { "file_name": "selfie.jpg", "size_bytes": 812004 }
  },
  "biometric_consent": true,
  "rejection_reason": null,
  "supplement": { "documents": ["BUSINESS_LICENSE"], "note": "Vui lòng cung cấp GPKD còn hạn", "deadline_at": "2026-06-15T10:00:00+07:00" },
  "manual_review_requested": false,
  "submitted_at": "2026-06-08T10:24:00+07:00"
}
```
Giấy tờ chưa tải = `null`. Không trả URL ảnh CCCD về lại cho shop (giảm rò rỉ — màn hình chỉ hiện tên tệp và dung lượng).

**Hiện thực (2026-11-18):** thân lưu nháp / gửi duyệt nhận thêm `document_file_names` (tùy chọn, `{ID_FRONT: "cccd.jpg"}`) để màn hình hiện lại tên tệp; tên tệp + dung lượng lưu ở `kyc_documents_meta_json`.

#### `PUT /seller/kyc/draft` — Lưu nháp
Body như 10.12 submit nhưng mọi trường tùy chọn. `200`.

#### `POST /seller/kyc/submissions` — Gửi duyệt / Gửi lại
```json
{
  "shop_name": "TechZone Official",
  "business_type": "BUSINESS",
  "identity_number": "079096001234",
  "tax_code": "0312345678",
  "representative": "Đặng Quốc Huy",
  "document_object_keys": { "ID_FRONT": "tmp/kyc-dossiers/...jpg", "ID_BACK": "tmp/kyc-dossiers/...jpg", "BUSINESS_LICENSE": "tmp/kyc-dossiers/...pdf", "SELFIE": "tmp/kyc-dossiers/...jpg" },
  "biometric_consent": true
}
```
- `identity_number` đúng 12 chữ số; `tax_code` bắt buộc với `HOUSEHOLD`, `BUSINESS`; `BUSINESS_LICENSE` bắt buộc với `HOUSEHOLD`, `BUSINESS`; `SELFIE` luôn bắt buộc. Giấy tờ đã có từ lần trước có thể bỏ (giữ bản cũ).
- `biometric_consent = false` → bỏ qua so khớp khuôn mặt tự động, chuyển nhân viên đối chiếu.
- `202` `{ "status": "PENDING" }` — gọi AI Worker bất đồng bộ (QR → MRZ → khuôn mặt + chất lượng ảnh chân dung → điểm rủi ro).
- `422 GNE-VND-4223` thiếu giấy tờ (`details.missing: ["SELFIE"]`); `409 GNE-VND-4095` hồ sơ đang `PENDING / AI_PROCESSING / MANUAL_REVIEW` hoặc đã `VERIFIED`.

#### `POST /seller/kyc/manual-review-requests` — "Yêu cầu nhân viên xem xét"
Chỉ khi `REJECTED`. `202`. `409 GNE-VND-4096` nếu đã gửi (nút chuyển thành "Đã yêu cầu nhân viên xem xét").

---

## 11. Admin Console — `/admin`

Vai trò `STAFF` / `ADMIN`. Mỗi endpoint ghi mã quyền. Bảng quản trị dùng phân trang số (`page`, `size`).

### 11.1 Khung Admin
**Màn hình:** sidebar (nav ẩn/hiện theo quyền, badge hàng chờ), chuông, Tài khoản

#### `GET /admin/me` — không cần mã quyền
```json
{ "id": 3, "full_name": "Đặng Hải Yến", "email": "yen.dh@genie.example", "avatar_url": null, "role": "ADMIN", "staff_title": null, "permissions": ["VIEW_DASHBOARD", "REVIEW_KYC", "..."], "status": "ACTIVE" }
```
Nav chỉ hiện mục có mã quyền trong `permissions`. Truy cập trái quyền → màn "Bạn không có quyền truy cập".

#### `PATCH /admin/me` — Sửa tên, ảnh đại diện
`{ "full_name": "Đặng Hải Yến", "avatar_object_key": "tmp/avatar-assets/..." }` → `200`. Đổi mật khẩu (bắt buộc OTP) và phiên đăng nhập dùng `/me/password`, `/me/sessions`.

#### `GET /admin/queues` — Badge nav + khối "Việc cần xử lý"
Chỉ trả hàng chờ mà người gọi có quyền.
```json
{ "kyc_pending": 3, "products_pending": 3, "disputes_open": 2, "withdrawals_pending": 4, "withdrawals_blocked": 1, "cod_remittances_waiting": 2 }
```
Khóa vắng mặt khi thiếu quyền (vd. CS Specialist không có `withdrawals_*`). Cập nhật đẩy qua WebSocket `/user/queue/admin-queues`.
Hiện thực (plan C10): `kyc_pending` (`REVIEW_KYC` — hồ sơ `PENDING` / `AI_PROCESSING` / `MANUAL_REVIEW`), `products_pending` (`MANAGE_CATALOG` — `PENDING_APPROVAL`), `disputes_open` (`HANDLE_DISPUTE` — `DISPUTED`), `withdrawals_pending` / `withdrawals_blocked` (`PROCESS_PAYOUT` — lệnh `PENDING` của shop `VERIFIED` / chưa `VERIFIED`), `cod_remittances_waiting` (`PROCESS_PAYOUT` — `WAITING`). Không cache; WebSocket chưa đẩy — web tự làm mới 60 giây.

### 11.2 Tổng quan
UC-ADM-06 · `VIEW_DASHBOARD` (+ `VIEW_FINANCE` cho khối tiền) · **Màn hình:** Việc cần xử lý, Kỳ báo cáo + Xuất CSV, 4 ô GMV / Hoa hồng / Chi phí voucher và freeship / Lợi nhuận ròng, "Hoa hồng đi về đâu", biểu đồ GMV (7 ngày / Theo tuần / 6 tháng), Tiền sàn đang giữ cho shop, Tiền đang chờ xử lý, Đơn đang chạy, Shop có GMV cao nhất, Sản phẩm bán chạy, Shop tăng trưởng nhanh

#### `GET /admin/dashboard/finance?month=2026-06` — `VIEW_FINANCE`
```json
{
  "month": "2026-06",
  "available_months": ["2026-06", "2026-05", "2026-04"],
  "gmv": { "value": 1842650000, "previous": 1687600000 },
  "commission": { "value": 92132500, "previous": 84380000 },
  "voucher_cost": { "value": 45680000, "previous": 39820000 },
  "coin_cost": 3840000,
  "refund_adjustment": 0,
  "gateway_fee": 5180000,
  "net_profit": 37432500,
  "holdings": { "escrow_held": 326480000, "wallet_balances": 118730000 },
  "pending_money": { "payable_withdrawals": 8150000, "blocked_withdrawals": 1200000, "cod_remittances": 1895000, "refunds_pending": 498000, "open_disputes": 2 },
  "top_shops_by_gmv": [ { "shop_id": 15, "name": "TechZone Official", "gmv": 45800000 } ]
}
```
`net_profit = commission − voucher_cost − coin_cost − refund_adjustment − gateway_fee`. `refund_adjustment` = Nợ − Có của `MARKETING_EXPENSE` sự kiện `REFUND`: voucher sàn và Điểm được đảo lại (âm) trừ phí ship sàn hoàn cho khách. `holdings` là số dư hiện tại (không theo kỳ). `top_shops_by_gmv` tối đa 8.

#### `GET /admin/dashboard/gmv-chart?range=6m&month=2026-06` — `VIEW_FINANCE`
`range` ∈ `7d, weekly, 6m` (7 ngày cuối kỳ / theo tuần trong tháng / 6 tháng).
```json
{ "title_key": "LAST_6_MONTHS", "points": [ { "label": "2026-01", "value": 1290000000 } ] }
```

#### `GET /admin/dashboard/operations` — `VIEW_DASHBOARD`
```json
{
  "orders_in_progress": [ { "group": "AWAITING_PAYMENT", "count": 28 }, { "group": "PAID", "count": 142 }, { "group": "PREPARING", "count": 206 }, { "group": "DELIVERING", "count": 442 }, { "group": "DELIVERED", "count": 263 } ],
  "orders_finished": [ { "group": "COMPLETED", "count": 2806 }, { "group": "CANCELLED", "count": 99 }, { "group": "RETURNED_REFUNDED", "count": 18 } ],
  "top_products": [ { "product_id": 16, "name": "Áo thun cotton basic", "sold": 150 } ]
}
```
`top_products` tối đa 8.

#### `GET /admin/dashboard/growing-shops?category_id&q&page&size=5` — `VIEW_DASHBOARD`
```json
[ { "shop": { "id": 12, "name": "Beauty Box", "logo_url": null }, "category_name": "Làm đẹp", "sold_count": 263, "rating_avg": 4.9, "growth_percent": 38.0, "gmv": 31890000 } ]
```
Sắp theo `growth_percent` giảm dần. `gmv` chỉ có khi có `VIEW_FINANCE`.

#### `GET /admin/dashboard/export?month=2026-06` — `VIEW_FINANCE` → `text/csv`
Tệp `bao-cao-06-2026.csv`: chỉ số kỳ, điểm biểu đồ, bảng shop, trạng thái đơn, sản phẩm bán chạy, **chi tiết đơn** đã giao trong tháng (mã đơn, shop, ngày giao, tổng tiền, hoa hồng, giảm giá sàn, trạng thái ký quỹ — phục vụ đối soát). UTF-8 có BOM.

**Định nghĩa chỉ số sàn (plan C10 D7, D9 — giờ Việt Nam):**

| Chỉ số | Định nghĩa |
|---|---|
| `month` | `YYYY-MM`, mặc định tháng hiện tại; `available_months` = các tháng từ đơn đầu tiên tới nay (mới trước, ≤ 24) |
| `gmv` | Σ `orders.grand_total` của đơn đã giao (`DELIVERED`, `COMPLETED`, COD `PAID`, `PARTIALLY_REFUNDED`) có `delivered_at` trong tháng; `previous` = tháng trước |
| `commission` | Σ `escrow_ledgers.commission_fee` ký quỹ `RELEASED` có `released_at` trong tháng |
| `voucher_cost` / `coin_cost` / `gateway_fee` | Đọc sổ cái (11.9) trong tháng: Nợ − Có của `MARKETING_EXPENSE` sự kiện `PLATFORM_VOUCHER` + `FREESHIP_COST` / `COIN_COST`, và của `GATEWAY_FEE_EXPENSE` |
| `holdings` | Hiện tại: `escrow_held` = Σ `gross_amount` (đã bớt phần hoàn) ký quỹ `HELD` / `DISPUTED` / `FROZEN`; `wallet_balances` = Σ số dư ví shop |
| `pending_money` | Lệnh rút `PENDING` / `APPROVED` / `PROCESSING` của shop `VERIFIED` (`payable_withdrawals`) / chưa `VERIFIED` (`blocked_withdrawals`); `cod_remittances` = Σ tiền phiên COD `WAITING`; `refunds_pending` = Σ `refund_amount` yêu cầu `APPROVED`; `open_disputes` = số yêu cầu `DISPUTED` |
| `gmv-chart` | Theo `month`: `7d` = 7 ngày cuối tháng (tháng hiện tại: 7 ngày tới hôm nay, nhãn `YYYY-MM-DD`), `weekly` = các tuần (thứ Hai) chạm tháng (nhãn ngày đầu tuần), `6m` = 6 tháng tới `month` (nhãn `YYYY-MM`) |
| `operations` | `orders_in_progress` hiện tại: `AWAITING_PAYMENT` (`PENDING_PAYMENT`), `PAID` (chưa giao), `PREPARING` (`CONFIRMED`, `PREPARING`, `READY_FOR_PICKUP`), `DELIVERING` (`DELIVERING`, `DELIVERY_FAILED`, `RETURNING`), `DELIVERED`; `orders_finished` 30 ngày: `COMPLETED` (theo `completed_at`), `CANCELLED` (theo `cancelled_at`), `RETURNED_REFUNDED` (yêu cầu `REFUNDED` theo `resolved_at`); `top_products` theo số bán 30 ngày |
| `growing-shops` | GMV (như trên) 30 ngày gần nhất so 30 ngày liền trước; `growth_percent` = `(gmv − trước) / trước × 100` (trước = 0 → `100`); chỉ shop có GMV > 0; `category_id` lọc ngành chính của shop (gồm ngành con); `q` tìm tên shop bỏ dấu; `sold_count` = số sản phẩm bán 30 ngày |

Cache Redis 5 phút (`dashboard:admin:…`) cho `finance`, `gmv-chart`, `operations`, `growing-shops`; CSV và sổ cái không cache.

### 11.3 Duyệt KYC
UC-VND-04 · `REVIEW_KYC` · **Màn hình:** hàng chờ (tab Chờ duyệt / Chờ bổ sung / Đã duyệt / Từ chối / Tất cả), chi tiết (mức rủi ro, "Hậu kiểm ngẫu nhiên", hồ sơ đã tải + trình xem phóng to/xoay/lật, Kết quả xác thực tự động: QR Code / MRZ / Khớp khuôn mặt (`national_emblem`, `fingerprint` luôn `null` ở TLCN, màn không hiện khi trống), so sánh khuôn mặt, dữ liệu kê khai, hoa hồng riêng của shop, lỗi phát hiện), Từ chối (lý do), Phê duyệt, Yêu cầu bổ sung (chọn giấy tờ + ghi chú, 7 ngày), Đưa lại vào hàng chờ

#### `GET /admin/kyc-submissions?status=PENDING&page&size`
`status` ∈ `PENDING` (gồm `AI_PROCESSING`, `MANUAL_REVIEW`), `SUPPLEMENT_REQUESTED`, `VERIFIED`, `REJECTED` (bỏ trống = tất cả).
```json
[ { "id": 1042, "code": "KYC-1042", "shop": { "id": 31, "name": "Nhà Sách Mộc", "logo_url": null }, "owner_name": "Phạm Thị Lan", "business_type": "HOUSEHOLD", "status": "PENDING", "submitted_at": "2026-06-08T10:24:00+07:00" } ]
```
`summary.counts` theo `status`.

#### `GET /admin/kyc-submissions/{id}`
```json
{
  "id": 1041, "code": "KYC-1041",
  "shop": { "id": 32, "name": "Gốm Bát Tràng Xưa" },
  "owner_name": "Trần Quốc Bảo", "business_type": "BUSINESS", "status": "PENDING", "submitted_at": "...",
  "risk_level": "MEDIUM", "risk_score": 42, "is_random_audit": true,
  "documents": [ { "type": "ID_FRONT", "url": "https://s3.genie.vn/kyc-dossiers/...?X-Amz-Expires=300", "content_type": "image/jpeg" } ],
  "ai_result": {
    "overall": "PARTIAL",
    "checks": { "qr_code": true, "national_emblem": null, "mrz": false, "fingerprint": null, "face_match": true },
    "face_match_score": 0.91,
    "errors": ["MRZ mờ, không đọc được 2 ký tự cuối."]
  },
  "risk_signals": [ { "code": "FACE_SCORE_BORDERLINE", "points": 25, "label": "ảnh chân dung chưa khớp rõ với ảnh trên CCCD" } ],
  "declared": { "identity_number_masked": "0790•••••041", "representative": "Trần Quốc Bảo", "tax_code": "0312345678" },
  "shop_commission_rate": null,
  "rejection_reason": null,
  "supplement": null,
  "manual_review_requested": false
}
```
- `supplement` khác `null` khi đang chờ bổ sung, gồm giấy tờ cần gửi lại, ghi chú và `deadline_at`. `manual_review_requested = true`: shop đã xin nhân viên xem lại hồ sơ.
- `risk_level` ∈ `LOW` (< 30), `MEDIUM` (30–69), `HIGH` (≥ 70). `ai_result.overall` ∈ `PASS, PARTIAL, FAIL`; `ai_result` = `null` khi AI chưa chạy xong / lỗi.
- `risk_signals`: các tín hiệu đã cộng vào `risk_score` (bảng điểm ENTITY 1.6) kèm nhãn tiếng Việt — cho nhân viên biết vì sao hồ sơ vào hàng chờ (UC-VND-03 bước 5); chưa chấm → `[]`. `ai_result.face_match_score` = `null` khi không so khớp khuôn mặt (không đồng ý sinh trắc). Bổ sung 2026-11-25.
- URL tài liệu là Presigned GET 5 phút; mỗi lần mở ghi `system_logs` (NFR-07).

| Method & Path | Body | Kết quả |
|---|---|---|
| `POST /admin/kyc-submissions/{id}/approve` | `{ "shop_commission_rate": 3.0, "is_mall": true }` (bỏ trống = theo ngành; hoa hồng cần thêm `UPDATE_COMMISSION`, thiếu → `403`; 0–8%) | `VERIFIED`, `kyc_verification_method = MANUAL_STAFF` |
| `POST /admin/kyc-submissions/{id}/reject` | `{ "reason_code": "BLURRY_DOCUMENT", "note": "…" }` (`note` bắt buộc khi `OTHER`) | `REJECTED`, thông báo + email shop |
| `POST /admin/kyc-submissions/{id}/request-supplement` | `{ "documents": ["ID_FRONT", "BUSINESS_LICENSE"], "note": "Ảnh CCCD mặt trước bị mờ…" }` (≥ 1 giấy tờ) | `SUPPLEMENT_REQUESTED`, hạn 7 ngày |
| `POST /admin/kyc-submissions/{id}/requeue` | — | Về `PENDING` |

Mỗi action trả `200` với chi tiết đã cập nhật; ghi `system_logs KYC_APPROVED / KYC_REJECTED`.

### 11.4 Trả hàng & Hoàn tiền (phân xử)
UC-SUP-03, UC-SUP-04 · `HANDLE_DISPUTE` · **Màn hình:** đếm Đang mở / Đã hoàn / Từ chối; thẻ tranh chấp (mã yêu cầu, mã đơn, người mua, người bán, lý do, bằng chứng khách + shop, số tiền); modal "Phân xử" (4 phán quyết + biên bản); "Hàng đã về kho shop"; "Mở lại"; khối "Trạng thái hoàn tiền Gateway" (Đồng bộ trạng thái, Thử lại hoàn tiền, Đã chuyển khoản thủ công + nội dung `TRRF…`)

#### `GET /admin/disputes?status=OPEN&page&size`
`status` ∈ `OPEN` (`DISPUTED`), `AWAITING_RETURN`, `REFUNDED`, `DENIED`.
```json
[
  {
    "id": 231, "code": "RFN-0231",
    "order": { "id": 135, "code": "TR-20260608-000135", "payment_method": "VIETQR" },
    "customer": { "id": 20502, "name": "Vũ Minh Quân" },
    "shop": { "id": 12, "name": "Beauty Box" },
    "reason_code": "NOT_AS_DESCRIBED",
    "amount": 178000,
    "status": "OPEN",
    "opened_at": "2026-06-08T12:00:00+07:00",
    "customer_evidence": [ "$Media" ],
    "shop_evidence": [ "$Media" ],
    "escrow": { "id": 5512, "status": "DISPUTED" },
    "refund": null
  }
]
```
`escrow.status = FROZEN` → nhãn "Ký quỹ đang phong tỏa".
Khi đã hoàn, `refund`:
```json
{ "id": 77, "gateway": "VNPAY", "original_transaction_id": "TXN-8847", "gateway_refund_id": "VNP-RF-20260620-001", "amount": 389000, "status": "SUCCESS", "created_at": "2026-06-20T14:32:10+07:00", "manual_transfer": null }
```
Đơn VietQR / COD: `gateway_refund_id = null`, `manual_transfer = { "to_account": "Techcombank ••4471 · VU MINH QUAN", "transfer_content": "TRRF0231" }`, `status = PENDING` → nhãn "Chờ chuyển khoản thủ công". `summary.counts` theo `status`.

#### `GET /admin/disputes/{id}` — Chi tiết một yêu cầu
`200` → **một phần tử** như danh sách ở trên (cùng trường, gồm bằng chứng hai phía, khối `escrow`, `refund`, `at_fault_party`, `shipping_charge`). Dùng khi mở thẳng từ thông báo hoặc từ đường dẫn có mã yêu cầu. Không có → `404 GNE-SUP-4041`.

#### `POST /admin/disputes/{id}/resolve` — Thực thi phán quyết
```json
{ "outcome": "REFUND_NOW", "verdict": "Ảnh mở hộp cho thấy sai màu so với mô tả…" }
```
| `outcome` | Hệ quả |
|---|---|
| `REFUND_NOW` | A. Người mua đúng — hoàn từ escrow, tính khiếu nại thua cho shop |
| `RETURN_THEN_REFUND` | A. Người mua đúng — tạo vận đơn chiều về, khách có 7 ngày giao hàng → `AWAITING_RETURN` |
| `DENY` | B. Người bán đúng — bác yêu cầu, mở khóa ký quỹ, cảnh báo khách |
| `CARRIER_FAULT` | C. Lỗi vận chuyển — hoàn khách bằng tiền sàn ứng (`CARRIER_CLAIM_RECEIVABLE`, đòi lại hãng); shop vẫn nhận đủ Net Amount |

`verdict` bắt buộc. `200` → tranh chấp đã cập nhật. Shop có lỗi thì phí ship thu theo thứ tự: Escrow còn lại của đơn → ví shop → ghi nợ `vendor_debts` trừ vào các lần giải ngân sau; thu một lần khi Escrow của đơn đóng.

Hiện thực (v1.14 — plan C8 D10–D14): `status` Admin ← trạng thái yêu cầu: `OPEN` = `DISPUTED`, `AWAITING_RETURN` = `AWAITING_RETURN_SHIPMENT`, `REFUNDED` = `APPROVED` hoặc `REFUNDED`, `DENIED` = `REJECTED` hoặc `RETURN_FAILED`; danh sách gồm mọi yêu cầu đã qua bước của shop (kể cả shop đồng ý / yêu cầu hệ thống) để Staff xử lý lệnh chuyển khoản. Phần tử thêm `request_status`, `outcome`, `verdict`, `resolved_at`, `system_generated`, `refund_account`, `suggested_actions` (`["LOCK_PRODUCT"]` khi lý do `COUNTERFEIT` và người mua thắng). Khối `refund` thêm `failure_reason`; `manual_transfer` thêm `bank_code`, `account_number`, `account_holder` (bản rõ cho Staff dựng VietQR) và `awaiting_cod_remittance = true` khi đơn COD chưa đối soát (`id = 0`, chưa có lệnh). `CARRIER_FAULT`: sàn ứng tiền hoàn khách (bút toán `CARRIER_CLAIM_RECEIVABLE`), ký quỹ không bị rút và giải ngân cho shop. `reopen` chỉ cho phán quyết có lợi cho khách trong 24 giờ, chưa có lệnh hoàn đang chạy / đã xong (`DENY` là phán quyết cuối) → khác `409 GNE-SUP-4093`. Ký quỹ `FROZEN` chặn mở lệnh hoàn; gỡ phong tỏa thì hoàn tiếp. `retry` bắt buộc `Idempotency-Key`; chỉ lệnh VNPay `FAILED`.

| Method & Path | Mô tả |
|---|---|
| `POST /admin/disputes/{id}/confirm-return-received` | "Hàng đã về kho shop" → hoàn tiền |
| `POST /admin/disputes/{id}/reopen` | "Mở lại" → về `OPEN` |
| `POST /admin/refunds/{id}/sync` | Hỏi lại VNPay trạng thái hoàn → `200` khối `refund` |
| `POST /admin/refunds/{id}/retry` 🔁 | Gửi lại lệnh hoàn VNPay khi `FAILED` |
| `POST /admin/escrows/{id}/freeze` | "Phong tỏa ký quỹ" — body `{ "reason": "Nghi gian lận…" }` (bắt buộc). Ký quỹ → `FROZEN`, không giải ngân kể cả quá 7 ngày; ghi `system_logs`. `409 GNE-PAY-4093` khi ký quỹ đã `RELEASED / REFUNDED`; `409 GNE-PAY-4095` khi đơn có lệnh hoàn đang chạy (lệnh `PENDING`, hoặc lệnh VNPay `FAILED` của yêu cầu còn `APPROVED` — policy 9.3). Khối `escrow` của phần tử tranh chấp có `refund_in_progress` để giao diện khóa nút |
| `POST /admin/escrows/{id}/unfreeze` | "Gỡ phong tỏa" → về trạng thái trước (`HELD` / `DISPUTED`) |
| `POST /admin/refunds/{id}/mark-transferred` | Xác nhận đã chuyển khoản tay (VietQR/COD). Body `{ "bank_reference": "FT26170123456" }` (tùy chọn — webhook SePay `TRRF…` cũng tự đánh dấu) |
| `POST /admin/refunds/{id}/switch-to-transfer` | VNPay từ chối hoàn → đổi sang chuyển khoản tay. Body `{ "bank_code": "VCB", "account_number": "0071000006712", "account_holder": "TRAN THI MAI" }`. Server hỏi `querydr` trước: đã hoàn → trả `status = SUCCESS`, không tạo lệnh chuyển; đang xử lý → `409 GNE-SUP-4093`; không hỏi được → `409 GNE-SUP-4094`, khi đó nhân viên tự xem trên cổng VNPay rồi gửi lại kèm `gateway_check` (10–500 ký tự, kết quả đã xem; lưu vào nhật ký). `gateway_check` không lấn át câu trả lời của VNPay. Chỉ cho lệnh VNPay `FAILED`. Ghi nhật ký `REFUND_SWITCHED_TO_TRANSFER` |

Phần tử tranh chấp thêm `at_fault_party` và `shipping_charge { return_fee, outbound_fee, total, estimated }` như mục 10.4. Phán quyết của sàn ghi đè lý do khách chọn: `REFUND_NOW / RETURN_THEN_REFUND` → `VENDOR`, `CARRIER_FAULT` → `CARRIER`. Phần trả chỉ gồm Điểm (tiền mặt 0đ) → hoàn Điểm rồi đóng, `refund = null`.

### 11.5 Kiểm duyệt đánh giá
UC-SOC-05 · `MODERATE_REVIEW` · **Màn hình:** danh sách đánh giá bị báo cáo (sắp theo số báo cáo; người dùng che tên, số sao, sản phẩm, mã, nội dung, "Cờ: …", số báo cáo; Giữ hiển thị / Ẩn đánh giá / Hiện lại)

#### `GET /admin/review-reports?state=PENDING&page&size`
`state` ∈ `PENDING` (còn báo cáo chờ xử lý), `HIDDEN` (đánh giá đã ẩn), `RESOLVED` ("Giữ hiển thị"); mỗi phần tử là **một đánh giá** (gộp các báo cáo). Thêm (v1.13): `product_id`, `media[]`, `created_at`, `latest_reported_at`, `reports[]` (≤ 20 mới nhất: `reason`, `note`, `reporter_masked`, `is_vendor`, `created_at`); `summary.counts` `{ PENDING, HIDDEN, RESOLVED }`.
```json
[ { "review_id": 9921, "code": "RV-9921", "product_name": "Tai nghe ANC Pro 5", "reviewer_masked": "kh***92", "rating": 1, "content": "…", "report_count": 3, "top_reason": "SPAM", "reported_by_vendor": false, "state": "PENDING", "sentiment": { "label": "NEGATIVE", "score": 0.96 } } ]
```
`sentiment` (PhoBERT, UC-AI-07) = `null` khi chưa phân tích → nhãn "AI: Tiêu cực" khi `label = NEGATIVE`. Sắp xếp `PENDING` theo **UC-SOC-05 b2 / UC-AI-07 b6** (sửa v1.13): (1) đánh giá có **≥ 3 báo cáo**, (2) `NEGATIVE` với `score ≥ 0,85`, (3) báo cáo mới nhất — AI chỉ ưu tiên, không tự ẩn. Tab khác: mới xử lý nhất trước.

#### `PATCH /admin/reviews/{id}`
`{ "is_visible": false, "reason": "OFFENSIVE", "note": "..." }` ("Ẩn đánh giá") hoặc `{ "is_visible": true }` ("Giữ hiển thị" — đóng các báo cáo; "Hiện lại"). `200` `{ "review_id", "is_visible", "state" }`.
- Ẩn: `is_visible = false`, mọi báo cáo `PENDING` → `RESOLVED_HIDDEN`, ghi `system_logs REVIEW_HIDDEN`, tính lại điểm sản phẩm / shop.
- Hiện lại đánh giá đang ẩn: `is_visible = true`, ghi `REVIEW_RESTORED`, tính lại điểm.
- Giữ hiển thị (đánh giá đang hiện): báo cáo `PENDING` → `RESOLVED_KEPT`, không đổi điểm.
- `reason` ∈ `SPAM, OFFENSIVE, FAKE_PURCHASE` (tùy chọn), `note` ≤ 500. Không có đánh giá → `404 GNE-SYS-4040`; thiếu quyền → `403 GNE-SEC-4030`.

### 11.6 Xử lý rút tiền
UC-ADM-05 · `PROCESS_PAYOUT` · **Màn hình:** 3 chỉ số (Chờ xử lý, Có thể chi ngay, Bị chặn chờ KYC); bảng Mã / Người bán / Tài khoản nhận / Số tiền / KYC / Yêu cầu; Từ chối (lý do, hoàn ví) / Duyệt chi → modal chuyển khoản (VietQR, nội dung `TRWD…`, "Xác nhận tay" sau 24 giờ)

#### `GET /admin/withdrawals?status=PENDING&page&size`
```json
[ { "id": 12, "code": "PAYOUT-0012", "shop": { "id": 15, "name": "TechZone Official", "logo_url": null }, "bank_account_masked": "Vietcombank ••6712", "is_account_verified": true, "amount": 5000000, "shop_kyc_status": "VERIFIED", "requested_at": "2026-06-08T09:00:00+07:00", "status": "PENDING" } ]
```
`status` ∈ `PENDING, APPROVED, PROCESSING, COMPLETED, REJECTED`. Lệnh của shop `kyc ≠ VERIFIED` hiện "Chặn, hồ sơ KYC cần bổ sung" (không có nút duyệt). `summary`: `{ "pending_count": 4, "payable_amount": 8150000, "blocked_amount": 1200000 }`.
Hiện thực (plan C9 D9): tham số `status` thêm `UNCONFIRMED` (= `APPROVED` quá 24 giờ chưa có xác nhận chuyển khoản); bỏ trống = tất cả, chờ duyệt lên trước. Mỗi dòng thêm `approved_at`, `processed_at`, `bank_reference`, `rejection_code`, `rejection_reason`, `is_unconfirmed`; `summary` thêm `unconfirmed_count`. Vỏ phân trang số (0.4). TLCN không dùng bước `PROCESSING`. Job 09:00 (giờ VN) nhắc Finance Officer khi còn lệnh `UNCONFIRMED`.

#### `POST /admin/withdrawals/{id}/approve` — Duyệt chi
`200`:
```json
{ "status": "APPROVED", "transfer": { "bank_name": "Vietcombank", "account_number": "0071000006712", "account_holder": "DANG QUOC HUY", "amount": 5000000, "transfer_content": "TRWD0012", "qr_payload": "00020101021238…" } }
```
`409 GNE-WAL-4092` khi shop chưa `VERIFIED`; `409 GNE-WAL-4094` lệnh không còn `PENDING`; `404 GNE-WAL-4041`. Webhook SePay báo tiền ra với nội dung `TRWD0012` → tự `COMPLETED`.
Hiện thực (plan C9 D9, D10): khối `transfer` thêm `qr_image_url` (ảnh VietQR `qr.sepay.vn` tới tài khoản shop); `qr_payload` = `ngân hàng|số TK|số tiền|nội dung` (danh mục ngân hàng chưa có mã BIN Napas nên chưa dựng chuỗi EMVCo). SePay tiền ra khớp khi nội dung có `TRWD{id}`, lệnh `APPROVED` và **đúng số tiền** → hoàn tất với `bank_reference = referenceCode`; lệch số tiền / lệnh chưa duyệt / đã xong → giao dịch ngân hàng `UNMATCHED` + báo nhân viên, lệnh giữ nguyên.

#### `GET /admin/withdrawals/{id}/transfer` — Mở lại modal "Chờ chuyển khoản"
`200` khối `transfer`.

#### `POST /admin/withdrawals/{id}/reject`
`{ "reason_code": "ACCOUNT_MISMATCH", "note": null }` → `200` `{ "status": "REJECTED" }` — tiền trả về số dư khả dụng của shop. `reason_code` ∈ `ACCOUNT_MISMATCH, OPEN_DISPUTE, SUSPICIOUS, OTHER` (`OTHER` bắt buộc `note`), `note` ≤ 400 → sai `422 GNE-VAL-4220`. Từ `PENDING` hoặc `APPROVED`; khác → `409 GNE-WAL-4094`. Nhật ký `PAYOUT_REJECTED`, thông báo + email shop.

#### `POST /admin/withdrawals/{id}/complete` — Xác nhận tay
`{ "bank_reference": "FT26170123456" }` → `200` `{ "status": "COMPLETED" }`. Chỉ khi `APPROVED/PROCESSING` (khác → `409 GNE-WAL-4094`); thiếu `bank_reference` → `422 GNE-VAL-4220`. Một transaction: `balance −= amount`, `pending −= amount`, `wallet_transactions` `DEBIT_WITHDRAWAL` (`reference_id = PAYOUT-…`), sổ cái `PAYOUT_SETTLE` (Nợ `VENDOR_PAYABLE` / Có `BANK`), nhật ký `PAYOUT_APPROVED`, thông báo + email `WITHDRAWAL_COMPLETED`.

### 11.7 Đối soát COD
UC-LOG-03, UC-PAY-05 · `PROCESS_PAYOUT` · **Màn hình:** danh sách phiên (mã, hãng, số tiền đã nhận, thời điểm, mã GD ngân hàng, trạng thái); chi tiết: "Tải bảng kê CSV" (3 cột mã vận đơn, số tiền, phí) / "Dùng bảng kê mẫu"; bảng đối chiếu Mã vận đơn / Đơn hàng / Bảng kê / Trên đơn / Phí / Kết quả (Khớp / Lệch số tiền / Không tìm thấy vận đơn); Xuất CSV; "Xác nhận đối soát"

#### `GET /admin/cod-remittances?status=WAITING&page&size`
```json
[ { "id": 20260612, "code": "COD-20260612", "carrier": "GHN", "received_amount": 1075000, "received_at": "2026-06-12T09:12:00+07:00", "bank_reference": "FT26163881021", "status": "WAITING" } ]
```
Một phiên = một khoản tiền thu hộ hãng vận chuyển chuyển về tài khoản sàn (SePay báo). `status` ∈ `WAITING, DONE`, bỏ trống = mọi phiên. `summary`: `{ "waiting_count": 2, "waiting_amount": 1575000 }` — số phiên và tổng tiền còn chờ bảng kê trên **mọi trang**.

#### `GET /admin/cod-remittances/{id}` — Phiên đã xác nhận
`200` → phiên + `statement_file_name` + `lines` (như phản hồi preview bên dưới).

#### `POST /admin/cod-remittances/{id}/reconciliation-preview` — Đối chiếu bảng kê
Multipart với trường file, CSV UTF-8: tracking_code,cod_amount,fee. Tổng lệch trả 422 kèm lines và totals trong details.
`200`:
```json
{
  "lines": [ { "tracking_code": "VN931042698", "order_code": "TR-20260608-000136", "order_id": 136, "statement_amount": 640000, "order_amount": 640000, "fee": 28000, "result": "MATCHED" } ],
  "totals": { "statement_net": 1075000, "received_amount": 1075000, "matched_count": 2, "is_balanced": true }
}
```
`result` ∈ `MATCHED, AMOUNT_MISMATCH, NOT_FOUND, ALREADY_RECONCILED`. "Xác nhận đối soát" chỉ bật khi `is_balanced` và mọi dòng đều khớp.

#### `POST /admin/cod-remittances/{id}/confirm` 🔁
JSON gồm statement_file_name và lines[{tracking_code, amount, fee}]. `200` `{ "status": "DONE", "funded_order_count": 2 }` — mọi dòng phải `MATCHED`: ký quỹ `PENDING_FUNDING → HELD`, đơn `DELIVERED → PAID`, ghi `financial_ledger`. `422 GNE-LOG-4221` (kèm `lines`, `totals`) nếu không cân **hoặc còn dòng chưa khớp** (tiền vào là một khoản gộp — không ghi nhận một phần). Phiên đã `DONE` gửi lại → `200` kết quả cũ.

### 11.8 Cấu hình hoa hồng
UC-CAT-14 · `UPDATE_COMMISSION` · **Màn hình:** Phí hoa hồng mặc định (Lưu mặc định), Hoa hồng theo ngành hàng (tỷ lệ + công tắc, Lưu cấu hình). Thứ tự áp dụng: riêng của shop → ngành của sản phẩm → ngành cha gần nhất → mặc định toàn sàn. API dùng **phần trăm** (2 chữ số thập phân), CSDL lưu phân số (`categories.commission_rate`, `platform_settings` khóa `commission.default_rate`, scale 4). *(hiện thực plan B2, 2026-11-22)*

#### `GET /admin/commission-settings`
```json
{ "default_rate": 5.0, "categories": [ { "category_id": 1, "name": "Điện tử", "rate": 5.0, "is_enabled": true } ] }
```
`categories` = các ngành **gốc**; `is_enabled = false` → ngành chưa có tỷ lệ riêng, `rate` khi đó là mặc định toàn sàn.

#### `PATCH /admin/commission-settings`
`{ "default_rate": 5.0 }` hoặc `{ "categories": [ { "category_id": 3, "rate": 10.0, "is_enabled": true } ] }` → `200` như `GET`. Gửi một hoặc cả hai khóa (thiếu cả hai → `422`). `is_enabled = false` xóa tỷ lệ riêng (`rate` bỏ qua). Cả lô chạy trong một transaction, khóa ngành theo thứ tự `id`; một `category_id` không tồn tại → `404 GNE-CAT-4041` cả lô. Tỷ lệ ngoài khung **3,5–8 %** → `422 GNE-VAL-4220` (`errors[].field` = `default_rate` / `categories[i].rate`, `code` = `OUT_OF_RANGE`). Mỗi thay đổi thật ghi một dòng `system_logs COMMISSION_UPDATED` — `reference_id` = id ngành hoặc `DEFAULT`, `details { scope, category_id, from, to }` (phần trăm); gửi lại cùng giá trị không ghi log.

#### `GET /admin/shop-commissions?q&page&size`
Shop có thỏa thuận riêng. Có `q` (≥ 2 ký tự, tên shop) → tìm trong mọi shop đã duyệt để đặt mức mới. `page` từ 1, `size` 1–50 (mặc định 20).
```json
[ { "shop_id": 15, "shop_name": "TechZone Official", "rate": 3.0 } ]
```
`rate = null` → shop đang theo tỷ lệ ngành. Có `pagination`.

#### `PATCH /admin/shops/{shop_id}/commission`
`{ "rate": 4.5, "reason": "Ưu đãi quý 1" }` → `200` như một dòng ở trên. `rate = null` bỏ thỏa thuận riêng. `rate` 0–8 (2 chữ số thập phân), `reason` bắt buộc, ≤ 300 ký tự → sai `422 GNE-VAL-4220`. Shop không có hoặc chưa duyệt → `404`. Chỉ áp dụng cho đơn đặt sau đó. Ghi `COMMISSION_UPDATED` với `details { scope: "SHOP", shop_id, from, to, reason }` (phần trăm) và báo cho shop; gửi lại cùng giá trị không ghi gì.

### 11.9 Sổ cái tài chính
UC-PAY-06 · `VIEW_FINANCE` · **Màn hình:** "Append-only · bất biến", tìm mã tham chiếu / tài khoản, lọc sự kiện, bảng Seq / Thời gian / Sự kiện / Tham chiếu / Tài khoản / Nợ / Có, Xuất sổ cái

#### `GET /admin/ledger-entries?event_type&q&cursor&limit=50`
```json
[ { "seq": 100482, "created_at": "2026-06-08T14:22:07+07:00", "event_type": "ESCROW_IN", "reference": "TR-20260608-000141", "account": "ESCROW_LIABILITY", "debit": null, "credit": 778000 } ]
```
`event_type` ∈ `ESCROW_IN, COMMISSION, PLATFORM_VOUCHER, FREESHIP_COST, COIN_COST, ESCROW_RELEASE, PAYOUT_ACCRUE, PAYOUT_SETTLE, REFUND, GATEWAY_FEE, SETTLEMENT` (`SETTLEMENT` — tất toán, `V45`). `account` ∈ 13 tài khoản kế toán của sổ cái (ENTITY 6.7, plan C3 D13): `GATEWAY_CLEARING, BANK, COD_RECEIVABLE, ESCROW_LIABILITY, VENDOR_PAYABLE, COMMISSION_REVENUE, SHIPPING_PAYABLE, MARKETING_EXPENSE, GATEWAY_FEE_EXPENSE, CUSTOMER_REFUND_PAYABLE, CARRIER_CLAIM_RECEIVABLE, VENDOR_RECEIVABLE, CARRIER_LOSS_EXPENSE` (`VENDOR_RECEIVABLE` = ship trả hàng shop còn nợ — `V40`; `CARRIER_LOSS_EXPENSE` = phần sàn chịu khi hãng đền thiếu — `V45`) (thay danh sách 5 tài khoản cũ — 2026-12-05). Tham số lọc thêm `account`. Bút toán tất toán có `reference` = mã phiếu `STL-…`.
Luật (plan C10 D8): sắp `seq` giảm dần; `limit` 1–100 (mặc định 50); `pagination` cursor (`next_cursor`, `has_more`) — dòng mới ghi giữa hai trang không làm trùng / sót; `q` khớp một phần `reference` (mã đơn, `TR…`, mã rút / hoàn) hoặc tên tài khoản, không phân biệt hoa thường; `from`, `to` (`YYYY-MM-DD` giờ VN, bao gồm) lọc `created_at`; `summary { "debit_total", "credit_total" }` của cả bộ lọc. Tham số sai → `422 GNE-VAL-4220`.

#### `GET /admin/ledger-entries/export?event_type&q&from&to` → `text/csv` (`so-cai-tai-chinh.csv`)
UTF-8 có BOM, ghi dần (stream), tối đa 100.000 dòng (bị cắt → header `X-Truncated: true`); 5 lần / phút / người (`429 GNE-RAT-4290`).

#### `POST /admin/ledger-reconciliation` — Chạy đối soát ngay
**Màn hình:** Tổng quan tài chính / Sổ cái, nút "Đối soát ngay". Không có body. Cùng lượt kiểm với job 02:00 (giờ VN): có lệch thì gửi một thông báo `ESCROW_DISCREPANCY` cho nhân viên tài chính. Chỉ đọc và báo, **không** tự sửa số liệu.
```json
{
  "hash_mismatch_vendors": [], "sum_mismatch_vendors": [], "unbalanced_references": [],
  "findings": { "UNMATCHED_OUTGOING": ["88"], "REFUND_PENDING_TOO_LONG": ["TRRF231"] }
}
```
`hash_mismatch_vendors` = ví có hash sai, `sum_mismatch_vendors` = ví có số dư khác tổng giao dịch, `unbalanced_references` = nhóm bút toán Nợ ≠ Có. `findings` chỉ chứa phép kiểm có lệch, giá trị là mã đối tượng:

| Mã | Nghĩa |
|---|---|
| `VENDOR_PAYABLE_MISMATCH` | Tiền phải trả shop trong sổ khác số dư ví |
| `CLOSED_ESCROW_LIABILITY` | Ký quỹ đã đóng mà sổ còn nợ |
| `STUCK_HELD_ESCROW` | Đơn đã kết thúc mà ký quỹ vẫn giữ quá hạn giải ngân 1 ngày; không tính đơn còn lệnh hoàn đang chờ chuyển |
| `UNMATCHED_OUTGOING` | Tiền ra ngân hàng chưa khớp |
| `REFUND_PENDING_TOO_LONG` | Lệnh hoàn chờ quá lâu |
| `LOST_WITHOUT_CLAIM` | Vận đơn thất lạc chưa có khoản đòi hãng |
| `CLAIM_LEDGER_MISMATCH` | Khoản đòi hãng lệch sổ |
| `CUSTOMER_REFUND_MISMATCH` | Tiền phải hoàn khách lệch sổ |

### 11.10 Nhật ký hệ thống
UC-ADM-07 · `VIEW_AUDIT_LOG` · **Màn hình:** lọc thời gian (Hôm nay / 7 ngày / 30 ngày / Tuỳ chọn), nhóm (Đăng nhập / KYC / Tài chính / Kiểm duyệt / Bảo mật / Cấu hình), tìm User / IP / mã; bảng Thời gian / User / Vai trò / Hành động / Chi tiết / IP / Kết quả; Xuất CSV

#### `GET /admin/audit-logs?from&to&category&q&cursor&limit=50`
`category` ∈ `AUTH, KYC, FINANCE, MODERATION, SECURITY, CONFIG`.
```json
[ { "id": "0f9c…", "created_at": "2026-06-22T09:42:11+07:00", "actor_email": "linh.tm@genie.example", "actor_role": "FINANCE_OFFICER", "action": "BANNER_UPDATED", "category": "CONFIG", "target": "BN-22 · Sale 12.12", "reference_id": "22", "ip_address": "113.161.40.12", "user_agent": "Mozilla/5.0 …", "result": "SUCCESS",
    "changes": { "starts_at": { "from": "2026-11-23T00:00+07:00", "to": "2026-11-22T00:00+07:00" }, "sort_order": { "from": "8", "to": "2" } } } ]
```
- `reference_id`, `user_agent`: cột gốc của `system_logs` (có thể `null`) — màn hình hiện trong hộp chi tiết khi bấm một dòng. `changes`: lấy từ `details.changes` dạng `{trường: {from, to}}` (giá trị là chuỗi, `"null"` = trống); `null` nếu bản ghi không có. API **không** trả nguyên `details`. Export CSV giữ nguyên cột.
`result` ∈ `SUCCESS, FAILED, DENIED` (`DENIED` = dòng `ACCESS_DENIED`); `actor_email = "system"` cho tác vụ định kỳ. `summary.denied_count` = số dòng `ACCESS_DENIED` trong bộ lọc. `id` là UUID (chuỗi).
- `from` / `to`: ISO-8601 hoặc ngày `YYYY-MM-DD` (giờ Việt Nam; `to` dạng ngày tính hết ngày đó, dạng thời điểm thì loại trừ). Mặc định 7 ngày gần nhất; **tối đa 90 ngày / lần** → vượt `422 GNE-VAL-4220` (`errors[].code = RANGE_TOO_LONG`). `q` ≤ 100 ký tự, tìm không phân biệt hoa thường trong email / IP / mã tham chiếu. `limit` 1–100 (mặc định 50).
- `actor_role`: vai trò chụp lúc ghi; riêng `STAFF` hiển thị **chức danh hiện tại** (`MODERATOR`…). `target` = `details.target_label` nếu có, không thì `reference_id`.

#### `GET /admin/audit-logs/export?…` → `text/csv` (`nhat-ky-he-thong.csv`)
Cùng bộ lọc (không `cursor` / `limit`). UTF-8 có BOM, ô bắt đầu bằng `= + - @` được thêm `'` (chống chèn công thức), giờ Việt Nam. **Tối đa 50.000 dòng** mới nhất — bị cắt thì có header `X-Truncated: true`. Giới hạn 5 lần / phút / người (`429 GNE-RAT-4290`).

### 11.11 Danh mục toàn sàn & bộ thuộc tính
UC-CAT-14, UC-CAT-15, UC-CAT-17 · `MANAGE_CATALOG` (đặt / đổi `commission_rate` cần thêm `UPDATE_COMMISSION`, chỉ kiểm khi giá trị thật sự đổi — thiếu → `403 GNE-SEC-4030`) · **Màn hình:** 4 chỉ số (Danh mục gốc, Danh mục con, Tổng sản phẩm, Chờ duyệt), cây danh mục gốc, chi tiết (hiển thị, Bộ thuộc tính, Sửa; bảng danh mục con Sản phẩm / Hoa hồng / Xem SP), "Đề xuất danh mục từ người bán" (Duyệt / Từ chối có lý do), modal Thêm/Sửa danh mục (tên, slug + Auto, danh mục cha 3 cấp, icon, hoa hồng mặc định, Xóa khi rỗng), Bộ thuộc tính (Mã, Tên, Kiểu, Giá trị/Đơn vị, Bắt buộc, Lọc được, Trục biến thể, Ngừng dùng)

#### `GET /admin/categories`
```json
[
  {
    "id": 1, "name": "Điện tử", "slug": "dien-tu", "icon": "zap", "description": null, "parent_id": null, "level": 1,
    "is_active": true, "requires_business_license": false,
    "commission_rate": 5.0, "effective_commission_rate": 5.0, "product_count": 12840, "shop_count": 312,
    "children": [ { "id": 11, "name": "Điện thoại & Phụ kiện", "level": 2, "commission_rate": null, "effective_commission_rate": 5.0, "product_count": 4210,
                    "children": [ { "id": 111, "name": "Điện thoại", "level": 3, "children": [] } ] } ]
  }
]
```
`summary`: `{ "root_count": 6, "child_count": 18, "product_count": 72730, "pending_proposals": 2 }`. Mọi nút có đủ trường như nút gốc (rút gọn ở ví dụ). `commission_rate` = tỷ lệ riêng (`null` = kế thừa); `effective_commission_rate` = tỷ lệ đang áp dụng; `product_count` / `shop_count` tính cả nhánh, không đếm sản phẩm `DELETED`. `GET /admin/categories/{id}` trả một nút (`404 GNE-CAT-4041`).

| Method & Path | Body | Phản hồi |
|---|---|---|
| `POST /admin/categories` | `{ "name": "Thú cưng", "slug": "thu-cung", "parent_id": null, "icon": "heart", "description": null, "commission_rate": 5.0, "is_active": true, "requires_business_license": false }` — chỉ `name` bắt buộc; `slug` trống → sinh từ tên (bỏ dấu) | `201` nút như `GET`; `409 GNE-CAT-4091` trùng slug (toàn sàn) hoặc trùng tên cùng cha — `details { field, existing_category { id, name } }`; `422` `parent_id` `NOT_FOUND` / `TOO_DEEP` (tối đa 3 cấp), `slug` sai mẫu `^[a-z0-9]+(?:-[a-z0-9]+)*$`, `icon` sai mẫu `^[a-z0-9-]{1,50}$`, `description` > 500, `commission_rate` ngoài 3,5–8 |
| `PATCH /admin/categories/{id}` | chỉ các trường gửi lên (công tắc "Hiển thị" = `{ "is_active": false }`; `"commission_rate": null` = bỏ tỷ lệ riêng; `parent_id` = chuyển nhánh) | `200`; chuyển vào chính nó / con cháu → `422 parent_id CYCLE`; cây sau khi chuyển quá 3 cấp → `422 TOO_DEEP` |
| `DELETE /admin/categories/{id}` | — | `204`; `409 GNE-CAT-4092` với `details.reason` = `HAS_CHILDREN` (còn danh mục con) / `HAS_PRODUCTS` (còn sản phẩm chưa xóa trong nhánh) / `IN_USE` (đang được voucher tham chiếu) |

Mọi thay đổi cây xóa cache 5.1 / 5.2 sau commit.

#### Bộ thuộc tính
| Method & Path | Body | Phản hồi |
|---|---|---|
| `GET /admin/categories/{id}/attributes` | — | `[{ "code": "warranty", "name": "Bảo hành", "data_type": "ENUM", "values": ["6 tháng", "12 tháng"], "unit": null, "is_required": true, "is_filterable": true, "is_variant_axis": false, "is_active": true, "display_order": 1 }]`; `summary.inherited` = thuộc tính của các ngành tổ tiên (chỉ đọc): `[{ "code", "name", "data_type", "is_required", "is_active", "category_id", "category_name" }]` |
| `POST /admin/categories/{id}/attributes` | `{ "code": "warranty", "name": "Bảo hành", "data_type": "ENUM", "values": [...], "unit": null, "is_required": true, "is_filterable": true, "is_variant_axis": false }` | `201`; `409 GNE-CAT-4095` trùng `code` ở chính ngành, ngành tổ tiên hoặc con cháu — `details { category_id, category_name }`; `422 GNE-VAL-4220`: `code` sai mẫu `^[a-z][a-z0-9_]*$`, `ENUM` / `MULTI_ENUM` thiếu `values`, kiểu khác mà có `values`, `unit` chỉ cho `NUMBER`, trục biến thể chỉ cho `ENUM` / `MULTI_ENUM` |
| `PUT /admin/categories/{id}/attributes/{code}` | như POST (trừ `code`; `data_type` phải giữ nguyên — đổi → `422 data_type`) | `200`; vừa chuyển sang bắt buộc khi nhánh đang có sản phẩm (chưa xóa) → phản hồi có `"grace_period_days": 14` (shop có 14 ngày bổ sung cho sản phẩm cũ) |
| `PATCH /admin/categories/{id}/attributes/{code}` | `{ "is_active": false }` ("Ngừng dùng" / "Dùng lại") | `200`; ngừng dùng → `is_required` tự về `false`; dùng lại không bật lại bắt buộc |

Thuộc tính không bao giờ bị xóa cứng (sản phẩm cũ còn tham chiếu `code`).

`data_type` ∈ `TEXT, NUMBER, BOOLEAN, ENUM, MULTI_ENUM, DATE`.

#### Sản phẩm trong danh mục con (từ "Xem SP")
`GET /admin/products?category_id=11&tab=ALL&page&size` — `tab` ∈ `ALL, PENDING, PUBLISHED, HIDDEN_OR_LOCKED`.
```json
[ { "id": 1, "name": "Tai nghe Bluetooth ANC", "image_url": "...", "shop_name": "TechZone", "price": 389000, "stock": 38, "status": "PUBLISHED", "is_locked": false, "reason": null } ]
```
Duyệt / từ chối dùng 11.12. Khóa / mở khóa:

| Method & Path | Body |
|---|---|
| `POST /admin/products/{id}/lock` | `{ "reason_code": "POLICY_VIOLATION" }` → `HIDDEN` + khóa (shop không tự mở được); khóa và mở khóa đều báo shop trong ứng dụng, không gửi email |
| `POST /admin/products/{id}/unlock` | — → `PUBLISHED` |

- `GET /admin/products` (2026-11-27, plan C1 D19): `category_id` bắt buộc, tính **cả nhánh con**; `ALL` bỏ nháp và đã xóa; `PENDING` = chờ duyệt + AI nghi ngờ (`status` trả `PENDING_APPROVAL`); `HIDDEN_OR_LOCKED` = shop tự ẩn + sàn khóa; `price` = giá thấp nhất, `stock` = tổng tồn biến thể; `reason` chỉ có khi bị từ chối / bị khóa; phân trang trang số, `summary.counts` 4 tab.
- `lock`: `reason_code` theo API 16 (như từ chối), `note?` (≤ 500, bắt buộc với `OTHER`); từ `PUBLISHED` / `HIDDEN` / `FLAGGED`, đã khóa → `409 GNE-CAT-4097`; `moderation_reason` lưu nhãn tiếng Việt. `unlock`: chỉ khi đang bị khóa, khác → `409 GNE-CAT-4097`. Cả hai ghi `system_logs PRODUCT_MODERATED` (`details.action = LOCK | UNLOCK`).

#### Đề xuất danh mục
| Method & Path | Body | Phản hồi |
|---|---|---|
| `GET /admin/category-proposals?status=PENDING` | — | `[{ "id": 81, "name": "Thú cưng (Pet)", "shop": { "id": 40, "name": "PetWorld VN" }, "parent": null, "reason": "…", "created_at": "..." }]` |
| `POST /admin/category-proposals/{id}/approve` | `{ "commission_rate": 5.0 }` (tùy chọn) | `200` `{ "category": { "id": 7, "name": "Thú cưng (Pet)" } }` — tạo danh mục dưới `parent`, báo shop trong ứng dụng |
| `POST /admin/category-proposals/{id}/reject` | `{ "reason": "Đã có danh mục tương tự" }` (bắt buộc) | `200`; báo shop trong ứng dụng kèm lý do |

Ghi chú (2026-11-27, plan C1 D20): `GET` nhận `status` = `PENDING` (mặc định, cũ trước) / `APPROVED` / `REJECTED`; dòng có thêm `code` (`CP-081`) và `status`. Duyệt tạo danh mục bằng luật của 11.11 *Thêm danh mục* (slug tự sinh; không gửi `commission_rate` = kế thừa; gửi thì cần thêm `UPDATE_COMMISSION`, khác → `403`); tên trùng phát sinh sau khi gửi → `409 GNE-CAT-4091`. Đề xuất không còn `PENDING` → `409 GNE-CAT-4097`. Lý do từ chối ≤ 500 ký tự. Chưa gửi thông báo tới shop (chờ cụm B6) — shop xem trạng thái ở màn Danh mục.

### 11.12 Duyệt sản phẩm
UC-CAT-12, UC-CAT-13 · `MANAGE_CATALOG` · **Màn hình:** tab Chờ duyệt / Đã duyệt / Không duyệt / Cấu hình nhân viên; ô tìm sản phẩm hoặc nhà bán; bảng Sản phẩm / Nhà bán / Trạng thái (Chờ duyệt, AI nghi ngờ, Chờ duyệt lại, Đã duyệt, Từ chối) / Người duyệt (chọn để giao lại; "AI Hệ thống") / Kiểm duyệt. Trang chi tiết: dòng Gemini (quyết định, điểm rủi ro, vi phạm), lý do AI, ảnh, Hồ sơ pháp lý sản phẩm (Xem trực tiếp), thông tin cơ bản, mô tả, vận chuyển & kích thước, bảng SKU; thanh quyết định (lý do từ chối + ghi chú, Từ chối, Duyệt lên sàn, Chờ duyệt lại)

#### `GET /admin/product-moderation?tab=PENDING&q&ai&page&size`
`tab` ∈ `PENDING` (`PENDING_APPROVAL` + `FLAGGED`, `FLAGGED` lên đầu), `PUBLISHED`, `REJECTED`. Tham số tùy chọn `ai` ∈ `NOT_SCREENED | FAILED | PASSED | SUSPECTED | REJECTED` (giá trị lạ → `422`; không ảnh hưởng `summary.counts`; `pagination.total_items` đếm sau khi lọc). `q` tìm trong tên sản phẩm, tên shop hoặc đúng mã sản phẩm; `%`, `_` là ký tự thường; sản phẩm có mã trùng `q` đứng đầu.
```json
[ { "product_id": 1283, "name": "Nước hoa mini chính hãng 10ml", "image_url": "...", "shop": { "id": 12, "name": "Beauty Box" }, "status": "FLAGGED", "is_requeued": false, "assignee": { "id": 8, "name": "Nguyễn Thảo Vy" }, "rejected_by_ai": false, "submitted_at": "2026-06-08T11:05:00+07:00", "ai_check": "SUSPECTED" } ]
```
`summary.counts` theo tab. `ai_check` là nhãn kết quả AI của **lần gửi duyệt hiện tại** (`created_at >= submitted_at`): `NOT_SCREENED` (chưa chấm), `FAILED` (`fallback_to_manual = true`), `PASSED` (`APPROVE`), `SUSPECTED` (`NEED_REVIEW` hoặc `REJECT` < ngưỡng), `REJECTED` (`REJECT` ≥ ngưỡng).

#### `GET /admin/product-moderation/{product_id}`
```json
{
  "product_id": 1283, "name": "Nước hoa mini chính hãng 10ml", "status": "FLAGGED", "is_requeued": false, "submitted_at": "...",
  "shop": { "id": 12, "name": "Beauty Box" },
  "ai_result": { "decision": "NEED_REVIEW", "risk_score": 62, "violations": ["COUNTERFEIT"], "reasoning": "Ảnh sản phẩm trùng logo thương hiệu lớn nhưng giấy ủy quyền chưa khớp tên shop.", "fallback": false, "created_at": "2026-06-08T11:06:00+07:00" },
  "ai_check": "SUSPECTED",
  "decision_reason": null,
  "images": ["..."],
  "documents": [ { "id": 52, "file_name": "giay-uy-quyen.pdf", "url": "https://s3.genie.vn/product-docs/...?X-Amz-Expires=300" } ],
  "category_path": "Làm đẹp > Nước hoa",
  "brand": "Eau de Parfum", "condition": "NEW", "origin": "Pháp",
  "description_html": "<p>Nước hoa mini 10ml…</p>",
  "weight_grams": 80, "dimensions_cm": { "length": 4, "width": 4, "height": 10 }, "ships_from": "TP. HCM", "shipping_payer": "SELLER",
  "variants": [ { "sku": "PF-10", "name": "10ml", "price": 129000, "stock": 300 } ]
}
```
`ai_result.decision` ∈ `APPROVE, REJECT, NEED_REVIEW`. `decision_reason` = lý do từ chối đã lưu (AI hoặc người).

| Method & Path | Body | Kết quả |
|---|---|---|
| `POST /admin/products/{id}/approve` | — | `PUBLISHED`, thông báo shop `PRODUCT_APPROVED` |
| `POST /admin/products/{id}/reject` | `{ "reason_code": "MISSING_SAFETY_CERT", "note": "Bổ sung giấy hợp quy" }` | `REJECTED`, thông báo shop kèm lý do |
| `POST /admin/products/{id}/requeue` | — | `PENDING_APPROVAL` + `is_requeued = true` ("Chờ duyệt lại") |
| `PUT /admin/products/{id}/assignee` | `{ "staff_id": 8 }` | Giao lại người duyệt; `200` |

Ghi `system_logs PRODUCT_MODERATED`.

**Hiện thực (2026-11-26, plan C1 P07, D13–D15, D18):**
- Thanh quyết định: `approve` từ `PENDING_APPROVAL` / `FLAGGED` / `REJECTED`; `reject` từ `PENDING_APPROVAL` / `FLAGGED` / `PUBLISHED`; `requeue` từ `PUBLISHED` / `REJECTED`; `assignee` khi đang chờ. Trạng thái khác (vd người khác vừa duyệt) → `409 GNE-CAT-4097` (`details.status`). Mỗi thao tác khóa dòng sản phẩm.
- `reject`: `reason_code` theo 16.4 (+ `OTHER` bắt buộc `note`), `note` ≤ 500 → lưu `moderation_reason = "<MÃ>"` hoặc `"<MÃ>: <ghi chú>"` (người bán thấy ở `reject_reason`). Sai → `422 GNE-VAL-4220`.
- Phản hồi 3 thao tác + `assignee`: `{ "product_id", "status", "assignee": { "id", "name" } | null }`.
- Phân công: lúc người bán gửi duyệt, sản phẩm giao cho nhân viên **đang nhận việc** có ít sản phẩm chờ nhất (hòa → id nhỏ); không ai nhận việc → `assignee = null` (ai có `MANAGE_CATALOG` cũng duyệt được). `requeue` phân công lại theo cùng luật. `assignee` chỉ nhận nhân viên kiểm duyệt (STAFF đang ACTIVE có `MANAGE_CATALOG`, kể cả đang tắt nhận việc) — khác → `422`.
- `GET /admin/moderators`: chỉ STAFF (không liệt kê Admin). `PUT …/availability` có người không thuộc danh sách → `422` cả lô. `redistribute` không ai nhận việc → `422`; chia vòng mọi sản phẩm đang chờ (FLAGGED trước), trả `reassigned_count` = số sản phẩm đổi người.
- Danh sách: `q` tìm tên sản phẩm / tên shop (không dấu) hoặc đúng mã sản phẩm; tab `PUBLISHED` / `REJECTED` xếp mới cập nhật trước. Chi tiết thêm `specs`, `video_url`; `ai_result = null` khi chưa có kết quả sàng lọc.
- Duyệt → xác minh thương hiệu shop tự thêm (`Brand.verify`), xóa cache chi tiết / trang shop / số đếm danh mục sau commit, email `product-approved`; từ chối → email `product-rejected` (in-app chờ cụm B6).

#### Cấu hình nhân viên duyệt
| Method & Path | Body | Phản hồi |
|---|---|---|
| `GET /admin/moderators` | — | `[{ "staff_id": 7, "name": "Lê Minh Tú", "is_accepting": true }]` |
| `PUT /admin/moderators/availability` | `{ "items": [ { "staff_id": 9, "is_accepting": false } ] }` ("Lưu cấu hình") | `200` |
| `POST /admin/moderators/redistribute` | — ("Phân phối lại" — chia đều hàng chờ cho người đang nhận việc) | `200` `{ "reassigned_count": 3 }` |

#### Cấu hình kiểm duyệt sản phẩm tự động bằng AI (UC-CAT-12)
| Method & Path | Quyền | Body | Phản hồi |
|---|---|---|---|
| `GET /admin/product-moderation/ai-settings` | `MANAGE_CATALOG` | — | `{ "enabled": false, "mode": "stub", "model": "stub", "reject_threshold": 85, "configured": true, "updated_at": null, "updated_by": null }` |
| `PUT /admin/product-moderation/ai-settings` | **chỉ `ROLE_ADMIN`** (`STAFF` → `403`) | `{ "enabled": true }` (thiếu → `422`) | Trả lại cấu hình sau khi đổi; ghi `system_logs PRODUCT_MODERATED` (`reference_id = "ai_screening"`, `details.action = AI_SCREENING_ON \| AI_SCREENING_OFF`) |

**Hiện thực sàng lọc AI (2026-11-28, plan C1 P06, `c1_auto_product.md` A1–A11):**
- Mặc định **TẮT** khi chưa có khóa `moderation.ai_screening.enabled` trong `platform_settings`; khi tắt, sản phẩm gửi duyệt vào thẳng hàng chờ thủ công.
- Khi bật: sau commit `ProductSubmittedEvent`, chạy bất đồng bộ ngoài transaction (`GEMINI_MODE=stub|http`, tối đa 8 ảnh thu nhỏ ≤ 1024 px JPEG / WebP ≤ 4 MB gồm ảnh chung, ảnh phân loại, ảnh SKU và ảnh trong mô tả thuộc kho nội bộ, không gửi dữ liệu cá nhân chủ shop). Nếu Gemini chặn vì an toàn (`SAFETY`, `PROHIBITED_CONTENT`, `BLOCKLIST`, `IMAGE_SAFETY`) → tự từ chối ngay không thử lại với `PROHIBITED_ITEM` (`risk_score = 95`), lý do *"Nội dung tin đăng bị bộ lọc an toàn của Gemini chặn (…)"*. Lỗi mạng / 429 / 5xx thử lại 3 lần (2 s / 8 s), hết lượt hoặc sai schema → lưu `fallback_to_manual = true`, giữ `PENDING_APPROVAL`.
- Áp kết quả (A7, A8): luôn lưu `product_moderation_results`; chỉ đổi trạng thái nếu sản phẩm vẫn `PENDING_APPROVAL` và `submitted_at` khớp (cắt micro giây). `REJECT` & `risk_score ≥ ngưỡng` → `REJECTED` (`moderator_id = NULL`, `rejected_by_ai = true`), audit `AI_REJECT`, phát `ProductModeratedEvent` với `reason_code = "AI_AUTO"` (email nhãn *"Không đạt kiểm duyệt tự động"*); `REJECT` dưới ngưỡng hoặc `NEED_REVIEW` → `FLAGGED` (lên đầu hàng chờ); `APPROVE` → giữ `PENDING_APPROVAL` (AI không tự đăng bán). Job `ProductScreeningSweepJob` chạy mỗi 5 phút quét bù sản phẩm sót trong `[now - 24h, now - 3m]`.

### 11.13 Người dùng
UC-ADM-03 · `MANAGE_USER` · **Màn hình:** tab Tất cả / Khách hàng / Shop / Đang khóa; tìm email, SĐT, tên shop; bảng Tài khoản / Loại / SĐT / Số đơn / Cảnh báo / Trạng thái (+ lý do · thời hạn); Khóa tài khoản (lý do, thời hạn 7 ngày / 30 ngày / Vô thời hạn), Mở khóa (lý do bắt buộc)

#### `GET /admin/users?tab=ALL&q&page&size`
`tab` ∈ `ALL, CUSTOMER, VENDOR, LOCKED`.
```json
[ { "id": 20377, "code": "U-20377", "full_name": "Lê Hoàng Phúc", "shop_name": null, "email": "phuc.le@yahoo.com", "phone_number": "0978112340", "role": "CUSTOMER", "order_count": 31, "warning_count": 3, "status": "SUSPENDED", "suspension": { "reason_code": "ABNORMAL_RETURNS", "note": null, "until": "2026-06-29T00:00:00+07:00" } } ]
```
`status` ∈ `ACTIVE, LOCKED, SUSPENDED`; `suspension.until = null` = vô thời hạn. `reason_code` theo 16.4 *Đình chỉ người dùng* (client dịch); lưu ở `users.suspension_reason` dạng `"<MÃ>"` hoặc `"<MÃ>: <ghi chú>"`. Không liệt kê `STAFF/ADMIN` (quản lý ở 11.18). `summary.counts` theo tab.

**Hiện thực (2026-11-21, plan B1 R05):** `status`: `SUSPENDED` = khóa có thời hạn, `LOCKED` = khóa vô thời hạn hoặc đang khóa tạm vì sai mật khẩu; `suspension` chỉ có khi bị quản trị khóa (luôn có khóa `note`, `until`). Lý do chữ tự do cũ (không theo mã) trả `reason_code = "OTHER"` kèm nguyên văn ở `note`. `phone_number`, `shop_name` có thể `null`. `q` tìm theo họ tên (không dấu), email, SĐT (khi là dãy ≥ 3 chữ số) và tên shop. `summary.counts = { ALL, CUSTOMER, VENDOR, LOCKED }` đếm toàn bộ (không áp `q`). `order_count` = số đơn khách đã đặt, không tính đơn `CANCELLED`. `warning_count` = số đánh giá của khách bị nhân viên ẩn, cộng số khiếu nại shop của tài khoản này bị phân xử có lỗi. Mỗi cột lấy bằng một câu truy vấn cho cả trang. Lỗi chung của 11.13: đích là nhân viên / Admin / tài khoản đã xóa → `404 GNE-SYS-4040` (không lộ tài khoản nội bộ); `tab` sai, `reason_code` ngoài 16.4, `OTHER` thiếu `note`, `note` > 450 ký tự, `duration` khác `P7D` / `P30D` / `null`, `reason` mở khóa rỗng → `422 GNE-VAL-4220`. `suspend` / `reactivate` trả lại dòng người dùng sau khi đổi.

#### `POST /admin/users/{id}/suspend`
`{ "reason_code": "ABNORMAL_RETURNS", "note": null, "duration": "P7D" }` — `duration` ∈ `P7D, P30D, null` (vô thời hạn). `200`. Thu hồi mọi phiên; ghi `system_logs ACCOUNT_SUSPENDED`.

#### `POST /admin/users/{id}/reactivate`
`{ "reason": "Đã xác minh khiếu nại" }` → `200`. `ACCOUNT_REACTIVATED` (`details.reason` = lý do Admin nhập); gửi email `account-reactivated` cho người dùng sau commit.

**Tự mở khi hết hạn đình chỉ (plan 2026-11-24 D1–D4):** Cron `SuspensionExpiryJob` 5 phút / lần (LLD 10) mở mọi tài khoản `SUSPENDED` có `suspended_until <= now`; đăng nhập (mật khẩu / Google / Zalo) khi đã hết hạn cũng tự mở ngay, không chờ cron. Cả hai ghi `ACCOUNT_REACTIVATED` với `details.reason = "SUSPENSION_EXPIRED"` (cron thêm `details.source = "CRON"` và `details.suspended_until`), người làm = hệ thống; mở bằng cron hoặc thủ công gửi email `account-reactivated`. Khóa vô thời hạn (`suspension.until = null`, trạng thái hiển thị `LOCKED`) không bao giờ tự mở.

### 11.14 Voucher sàn
UC-PRO-02 · `MANAGE_VOUCHER` · **Màn hình:** 5 chỉ số (Đang chạy, Lượt dùng hệ thống, Tổng giảm giá đã dùng, Sắp ra mắt, Ngân sách còn lại); tab trạng thái; bảng Mã / Loại / Giá trị / Đơn tối thiểu / Giảm tối đa / Sử dụng / Thời gian / Nhà tài trợ / Trạng thái; Nhân bản / Sửa / Tắt / Huỷ / Xoá vĩnh viễn; modal "Tạo Voucher Sàn"

#### `GET /admin/vouchers?status&page&size`
`status` ∈ `ACTIVE, SCHEDULED, ENDED, DISABLED`.
```json
[ { "id": 1, "title": "Siêu Sale Giữa Tháng", "code": "GENIE50", "discount_type": "PERCENTAGE", "discount_value": 50, "min_order_value": 500000, "max_discount": 100000, "usage": { "used": 3420, "limit": 10000 }, "usage_per_user": 1, "valid_from": "...", "valid_to": "...", "funded_by": "PLATFORM", "status": "ACTIVE" } ]
```
`summary`: `{ "active_count": 2, "total_usage": 27320, "total_discount_used": 456800000, "scheduled_count": 1, "remaining_budget": 543200000 }` (`remaining_budget` = Σ ngân sách còn lại của voucher đang chạy / sắp diễn ra có ngân sách). Mỗi dòng thêm `type`, `scope`, `budget`, `total_discount_used`, `platform_share_percent`, `is_coin_reward` (voucher là quà đổi Điểm — không đổi mã, không xóa).

#### `GET /admin/vouchers/{id}` → `$PlatformVoucherInput` + `id`, `type`, `status`, `usage`, `total_discount_used`, `is_coin_reward`, `locked_fields` (trường không sửa được nữa), `vendor_refs`

#### `POST /admin/vouchers` · `PUT /admin/vouchers/{id}`
`$PlatformVoucherInput`:
```json
{
  "title": "Siêu Sale Giữa Tháng",
  "code": "GENIE50",
  "discount_type": "PERCENTAGE",
  "discount_value": 50,
  "max_discount": 100000,
  "min_order_value": 500000,
  "usage_limit": 10000,
  "usage_per_user": 1,
  "budget": 500000000,
  "valid_from": "2026-06-15T00:00:00+07:00",
  "valid_to": "2026-06-30T23:59:59+07:00",
  "scope": "ALL",
  "category_ids": [],
  "excluded_category_ids": [1],
  "vendor_scope": "ALL",
  "vendor_ids": [],
  "excluded_vendor_ids": [],
  "funded_by": "PLATFORM"
}
```
- `title` bắt buộc 5–100 ký tự. `discount_type = FREESHIP` → voucher `type = FREESHIP` (không có `discount_value`; `max_discount` **bắt buộc** ≥ 1.000 = trần hỗ trợ phí ship, thiếu → `422`); còn lại `type = PLATFORM`. Giới hạn giá trị như 10.7.
- `notification_body` (tùy chọn): câu báo gửi khách khi phát hành. `product_ids` luôn rỗng với voucher sàn.
- `scope` ∈ `ALL, CATEGORY` (+ `excluded_product_ids`). `funded_by` chỉ nhận `PLATFORM`: sàn chịu 100% voucher sàn và freeship. `CO_SPONSOR` / `platform_share_percent` chỉ còn khi đọc voucher cũ.
- `vendor_scope` ∈ `ALL` (mặc định), `SELECTED` (kèm `vendor_ids`), `EXCLUDED` (kèm `excluded_vendor_ids`) — **chỉ** với `discount_type = FREESHIP`; loại khác gửi `SELECTED / EXCLUDED` → `422`. Danh sách là `shop_id`, 1–200 shop đang hoạt động; một shop không được nằm ở cả hai danh sách. Khi đọc có thêm `vendor_refs: [{ id, name }]`. Voucher đang chạy thì khóa phạm vi shop. Ô tìm shop dùng `GET /admin/shops?q&limit`.
- `budget` hết → voucher tự tắt (trạng thái `ENDED`).
- `valid_from` không ở quá khứ khi tạo mới; `valid_to > valid_from`. `409 GNE-VCH-4092` trùng mã. Luật sửa khi đang chạy như 10.7 (thêm được đổi `title`). Mỗi thao tác ghi nhật ký `VOUCHER_CREATED / UPDATED / DISABLED / DELETED`.

#### `PATCH /admin/vouchers/{id}` — Tắt / Huỷ lịch
`{ "is_active": false }` → `200` (một chiều như 10.7).

#### `DELETE /admin/vouchers/{id}` — Xoá vĩnh viễn
Chỉ khi `ENDED` hoặc `DISABLED` **và** `usage.used = 0` (xóa luôn phạm vi + bản lưu trong Kho). `204`; `409 GNE-VCH-4093` nếu đã có lượt dùng; `409 GNE-VCH-4094` khi đang chạy / sắp diễn ra (tắt trước) hoặc là quà đổi Điểm.

### 11.15 Flash Sale
UC-PRO-05 · `MANAGE_VOUCHER` · **Màn hình:** danh sách chiến dịch + trạng thái (Nháp / Đã lên lịch / Đang chạy / Đã kết thúc); chi tiết chiến dịch (khung giờ, tối đa SP/shop, hạn đăng ký; bảng sản phẩm Shop / Giá gốc 30 ngày / Giá Flash / Suất / Duyệt – Từ chối); Lên lịch (cần ≥ 1 SP đã duyệt) / Kết thúc sớm; modal "Tạo chiến dịch"

| Method & Path | Body | Phản hồi |
|---|---|---|
| `GET /admin/flash-sales` | — | `[{ "id": 2103, "name": "FLASH SALE 12.12", "starts_at": "...", "ends_at": "...", "status": "DRAFT", "item_count": 3 }]` |
| `GET /admin/flash-sales/{id}` | — | chiến dịch + `max_items_per_shop`, `registration_deadline`, `items[]` (dưới) |
| `POST /admin/flash-sales` | `{ "name": "FLASH SALE 12.12", "starts_at": "...", "ends_at": "...", "max_items_per_shop": 20, "registration_deadline": "2026-12-10" }` | `201` (`DRAFT`) |
| `POST /admin/flash-sales/{id}/schedule` | — | `SCHEDULED`; `422 GNE-PRO-4224` chưa có SP duyệt |
| `POST /admin/flash-sales/{id}/end` | — | `ENDED` (kết thúc sớm khi `ACTIVE`) |
| `PATCH /admin/flash-sales/{id}/items/{item_id}` | `{ "status": "APPROVED" }` / `REJECTED` | `200`; chỉ khi chiến dịch `DRAFT`; `422 GNE-PRO-4221` khi giá Flash không thấp hơn ≥ 15% |

`items[]`:
```json
{ "id": 7, "product_id": 1, "product_name": "Tai nghe ANC Pro 5", "shop_name": "TechZone Official", "reference_price": 389000, "flash_price": 299000, "flash_stock": 50, "status": "PENDING", "meets_discount_rule": true }
```
`meets_discount_rule = false` → nút "Duyệt" bị khóa. Mở/đóng đúng giờ do cron (1 phút).

*Hiện thực (plan C6 D12, D15 — 2026-12-03):* tạo: tên 3–200 ký tự, khung giờ ở tương lai và ≤ 24 giờ, `registration_deadline` từ hôm nay tới ngày bắt đầu, `max_items_per_shop` 1–100; giao khung giờ với chiến dịch sàn chưa kết thúc → `409 GNE-PRO-4094`. Duyệt nhận thêm `note` (≤ 500 ký tự), chỉ khi `DRAFT` (khác → `409 GNE-PRO-4095 details.status`); shop nhận thông báo kết quả. Lên lịch cần giờ bắt đầu còn ở tương lai. `end` dùng được cả khi `SCHEDULED` (hủy lịch). Dòng `items[]` thêm `variant_id`, `variant_name`, `image_url`, `shop_id`, `sold_count`, `reserved_count`, `stock`, `review_note`; danh sách thêm `registration_deadline`, `max_items_per_shop`, `approved_count`, `pending_count`. Cron mỗi phút: `SCHEDULED` tới giờ → hạ số suất về tồn khả dụng nếu tồn đã giảm (báo shop) → `ACTIVE` + nhắc người theo dõi các shop có sản phẩm (`FLASH_SALE_REMINDER`, 1 / người / chiến dịch); `ACTIVE` hết giờ hoặc mọi sản phẩm bán hết suất → `ENDED`. Nhật ký `FLASH_SALE_CREATED / SCHEDULED / ENDED / ITEM_REVIEWED`.

### 11.16 Banner trang chủ
UC-ADM-12 · `MANAGE_VOUCHER` · **Màn hình:** lọc vị trí, tìm; bảng Banner / Vị trí / Thời gian / Hiển thị – Bấm / CTR / Trạng thái (Đang hiển thị, Đã lên lịch, Đã kết thúc, Đã tắt); Xem trên storefront / Sửa / Tắt ngay / Bật lại; modal banner (tiêu đề, ảnh desktop + mobile, vị trí, danh mục khi "Đầu trang danh mục", thứ tự, thời gian, liên kết đích chọn từ dữ liệu sàn: danh mục / sản phẩm / cửa hàng / Flash Sale / Gợi ý hôm nay / trang chiến dịch)

#### `GET /admin/banners?position&q&page&size`
```json
[ { "id": 115, "title": "Siêu sale 12.12", "image_url": "...", "mobile_image_url": null, "target_url": "/sieu-sale-12-12", "position": "HOME_TOP_CAROUSEL", "category": null, "sort_order": 5, "starts_at": "2026-11-01T00:00:00+07:00", "ends_at": "2026-12-12T23:59:59+07:00", "is_active": true, "state": "LIVE", "impressions": 12800, "clicks": 940 } ]
```
`state` ∈ `LIVE, SCHEDULED, ENDED, OFF` (server tính). CTR = `clicks / impressions`, client chia.

#### `POST /admin/banners` · `PUT /admin/banners/{id}`
```json
{ "title": "Siêu sale 12.12", "image_object_key": "tmp/content-assets/...jpg", "mobile_image_object_key": null, "target_url": "/sieu-sale-12-12", "position": "CATEGORY_TOP", "category_id": 1, "sort_order": 1, "starts_at": "...", "ends_at": "...", "is_active": true }
```
Sửa mà không đổi ảnh → bỏ `image_object_key`; `mobile_image_object_key`: bỏ / `null` = giữ, `""` = bỏ ảnh mobile. `image_object_key` là khóa `tmp/…` do `POST /uploads/presigned-urls` (`purpose = BANNER_IMAGE`, quyền `MANAGE_VOUCHER`) cấp; server chuyển ảnh sang `content-assets/banner/{id}/…`, phản hồi trả URL. Lỗi thiếu trường: `422 GNE-VAL-4220` với `errors[].field` (`title`, `image_object_key`, `target_url`, `position`, `category_id`, `sort_order`, `starts_at`, `ends_at`). Danh sách phân trang số (`page` từ 1, `size` ≤ 60); `category` = `{id, name}`. Mọi thay đổi ghi `system_logs` `BANNER_CHANGED`.

| Lỗi | Khi nào |
|---|---|
| `422 GNE-BNR-4221` | Vị trí đã đủ 8 banner đang hiển thị — đếm banner **bật** khác cùng vị trí (cùng `category_id` với `CATEGORY_TOP`) có khung giờ **giao** với banner đang lưu và chưa kết thúc; bật lại (`PATCH`) cũng kiểm |
| `422 GNE-BNR-4222` | `target_url` ngoài miền sàn |
| `422 GNE-VAL-4220` | Thiếu ảnh / thời gian / `category_id` khi `CATEGORY_TOP`; `starts_at` trước hôm nay (giờ VN) hoặc `ends_at` không ở tương lai → `errors[].code = IN_PAST`. Khi sửa chỉ kiểm ngày vừa đổi |

#### `PATCH /admin/banners/{id}` — Tắt ngay / Bật lại
`{ "is_active": false }` → `200`.

#### `DELETE /admin/banners/{id}` — Xóa
Chỉ khi banner `OFF` hoặc `ENDED` (nút "Xóa" chỉ hiện ở hai trạng thái này). `204`; `409 GNE-BNR-4091` khi đang `LIVE` / `SCHEDULED`.

Ô chọn đích: danh mục `GET /public/categories`, sản phẩm `GET /public/products?q&shop_id`, cửa hàng `GET /admin/shops?q&limit=20` → `[{ "id": 15, "name": "TechZone Official" }]` (quyền `MANAGE_VOUCHER`).

### 11.17 Thông báo sàn
UC-NOT-05 · `MANAGE_PLATFORM_NOTIFICATION` · **Màn hình:** 3 chỉ số (Đã gửi tháng này, Lượt tiếp cận, Tổng lượt đọc); tìm tiêu đề/nội dung, lọc đối tượng; bảng Mã TB / Thông báo / Ảnh / Đối tượng / Thời gian / Đã đọc (%) hoặc "Đã hẹn giờ" (5 dòng/trang); modal chi tiết (Sửa / Xóa); modal soạn (đối tượng, email người nhận cụ thể, tiêu đề ≤ 100, nội dung rich-text, ảnh, hẹn giờ) → xác nhận phát

#### `GET /admin/platform-notifications?target&q&page&size=5`
```json
[ { "id": 1048, "code": "PN-1048", "title": "Siêu sale 12.12 giảm tới 50%", "content_preview": "Chương trình Siêu sale 12.12 bắt đầu từ 00:00…", "image_url": "...", "target": "CUSTOMER", "created_by": "Admin (1)", "send_at": "2026-06-08T09:00:00+07:00", "is_scheduled": false, "read_count": 48210, "reach_count": 120400 } ]
```
`target` ∈ `ALL, CUSTOMER, VENDOR, SPECIFIC_USERS`. `summary`: `{ "sent_this_month": 6, "total_reach": 834320, "total_reads": 222390 }`.

#### `GET /admin/platform-notifications/{id}` → như trên + `content_html`, `recipient_emails` (khi `SPECIFIC_USERS`)

#### `POST /admin/platform-notifications` · `PUT /admin/platform-notifications/{id}`
```json
{ "title": "Nâng cấp hệ thống 02:00 – 04:00", "content_html": "<p>Một số dịch vụ…</p>", "image_object_key": null, "target": "SPECIFIC_USERS", "recipient_emails": ["mai.tran@gmail.com"], "send_at": "2026-06-10T02:00:00+07:00" }
```
`send_at = null` → phát ngay (WebSocket + hộp thông báo — mục 13). `201` / `200`. `PUT` chỉ khi chưa phát (`409 GNE-NOT-4091` nếu đã phát). `422 GNE-NOT-4221` khi `recipient_emails` rỗng với `SPECIFIC_USERS` hoặc email không tồn tại (`details.unknown_emails`).

Luật kiểm (lỗi gom một lần, `422 GNE-VAL-4220` có `errors[]` theo trường): `title` 1–100 ký tự; `content_html` được **lọc ở server** (giữ thẻ định dạng cơ bản, liên kết `https:` / đường dẫn tương đối thêm `rel="noopener noreferrer"`, ảnh chỉ từ `content-assets`; bỏ `script`, `iframe`, `style`, thuộc tính `on*`) và sau lọc phải có 1–20.000 ký tự; `image_object_key` là khóa `tmp/…` của chính người gửi (`purpose = NOTIFICATION_IMAGE`); `recipient_emails` 1–500 email khi `SPECIFIC_USERS` (bỏ qua với đối tượng khác); `send_at` = `null` hoặc trong khoảng now + 1 phút … now + 90 ngày.

- **Đối tượng nhận**: `ALL` = mọi tài khoản `CUSTOMER` + `VENDOR` đang `ACTIVE`; `CUSTOMER` / `VENDOR` theo vai trò; `SPECIFIC_USERS` theo email. STAFF / ADMIN không nhận.
- `reach_count` chốt **lúc phát** (phát ngay: lúc tạo; hẹn giờ: lúc cron phát — 30 giây / lần); `is_scheduled = true` khi chưa phát; `send_at` trong danh sách = lúc đã phát hoặc giờ hẹn.
- Đẩy realtime: `ALL` → `/topic/platform`; đối tượng khác → từng người đang trực tuyến thuộc đối tượng qua `/user/queue/notifications` (không lộ nội dung cho người ngoài đối tượng).

#### `DELETE /admin/platform-notifications/{id}` → `204`
Xóa được cả thông báo **đã phát** (gỡ khỏi hộp thư mọi người — dùng khi phát nhầm; lượt đọc xóa theo). Mọi thao tác tạo / sửa / xóa ghi `system_logs` (`PLATFORM_NOTIFICATION_PUBLISHED / UPDATED / DELETED`).

### 11.18 Nhân viên & phân quyền
UC-ADM-01, UC-ADM-02, UC-ADM-03 · `MANAGE_RBAC` (chỉ Admin) · **Màn hình:** "5 nhân viên · 3 chức danh + Admin · 13 mã quyền"; tìm tên/email; bảng Nhân viên / Chức danh / Quyền (di chuột xem mô tả) / Trạng thái (Hoạt động, Tạm khoá, Chờ kích hoạt); Gửi lại lời mời / Sửa quyền / Khóa (lý do) / Mở khóa / Xóa; modal "Mời nhân viên mới" (họ tên, chức danh, email `@genie.example`, quyền theo chức danh có thể chỉnh); modal "Chỉnh quyền" (chức danh nạp bộ mặc định, 13 quyền, cảnh báo tách biệt nhiệm vụ PROCESS_PAYOUT + UPDATE_COMMISSION, tạm khoá / mở khoá)

#### `GET /admin/permission-catalog`
```json
{
  "permissions": [ { "code": "VIEW_DASHBOARD", "description": "Xem trang Tổng quan" } ],
  "title_presets": { "MODERATOR": ["VIEW_DASHBOARD", "REVIEW_KYC", "MANAGE_CATALOG", "MODERATE_REVIEW"], "CS_SPECIALIST": ["VIEW_DASHBOARD", "MODERATE_REVIEW", "HANDLE_DISPUTE"], "FINANCE_OFFICER": ["VIEW_DASHBOARD", "PROCESS_PAYOUT", "UPDATE_COMMISSION", "VIEW_FINANCE", "MANAGE_VOUCHER"] }
}
```

#### `GET /admin/staff?q&page&size`
```json
[ { "id": 7, "full_name": "Ngô Tấn Phát", "email": "phat.nt@genie.example", "role": "STAFF", "staff_title": "MODERATOR", "permissions": ["VIEW_DASHBOARD", "REVIEW_KYC", "MANAGE_CATALOG", "MODERATE_REVIEW"], "status": "ACTIVE", "invitation_expires_at": null, "is_self": false },
  { "id": 12, "full_name": "Hồ Thanh Trúc", "email": "truc.ht@genie.example", "role": "STAFF", "staff_title": "CS_SPECIALIST", "permissions": ["VIEW_DASHBOARD", "MODERATE_REVIEW", "HANDLE_DISPUTE"], "status": "INVITATION_EXPIRED", "invitation_expires_at": "2026-11-21T09:30:00+07:00", "is_self": false } ]
```
`staff_title` ∈ `MODERATOR, CS_SPECIALIST, FINANCE_OFFICER, CUSTOM` (`CUSTOM` = STAFF không gắn chức danh, lưu `admin_profiles.staff_title = NULL`; `null` với Admin — giao diện hiện "Toàn quyền"). `status` ∈ `StaffStatus` (16.2):
- `PENDING_ACTIVATION` — `users.status = UNVERIFIED` **và** còn mã lời mời ở Redis;
- `INVITATION_EXPIRED` — `UNVERIFIED` nhưng mã lời mời đã hết hạn (48 giờ) → giao diện hiện "Lời mời hết hạn", thao tác chính là *Gửi lại lời mời*;
- `ACTIVE`; `LOCKED` (`SUSPENDED` / `LOCKED`). Nhân viên đã xóa không liệt kê.

`invitation_expires_at` (chỉ có khi `PENDING_ACTIVATION` / `INVITATION_EXPIRED`, còn lại `null`) = thời điểm dòng `system_logs STAFF_INVITED` gần nhất của nhân viên + 48 giờ. Không có bảng lời mời riêng (plan B1 D1, D5).

| Method & Path | Body | Phản hồi |
|---|---|---|
| `GET /admin/staff/email-check?email=` | — | `200 { "email", "available", "reason": null\|"INVALID"\|"DOMAIN"\|"TAKEN", "taken_by": null\|"CUSTOMER"\|"VENDOR"\|"STAFF"\|"ADMIN"\|"OTHER" }` — kiểm tra trước khi mời để form cảnh báo ngay khi gõ (email đã là khách hàng / người bán / nhân viên); không ghi gì, `POST …/invitations` vẫn kiểm lại (thêm 2026-11-20) |
| `POST /admin/staff/invitations` | `{ "full_name": "Hồ Thanh Trúc", "email": "truc.ht@genie.example", "staff_title": "CS_SPECIALIST", "permissions": [...] }` | `201` nhân viên `PENDING_ACTIVATION` (+ `warnings` như dòng sửa quyền); `409 GNE-ADM-4091` email đã dùng (`details.taken_by` = vai trò tài khoản đang giữ email); `422 GNE-ADM-4221` email không thuộc tên miền được phép (biến `STAFF_EMAIL_DOMAINS`; mặc định rỗng = mọi email hợp lệ); email sai dạng `422 GNE-VAL-4220`; `403 GNE-SEC-4031` khi có `MANAGE_RBAC` |
| `POST /admin/staff/{id}/invitations/resend` | — | `202`; dùng cho cả `PENDING_ACTIVATION` và `INVITATION_EXPIRED` — mã cũ bị vô hiệu, ghi thêm `STAFF_INVITED` (`resend = true`) nên `invitation_expires_at` tính lại từ lần gửi này; `409 GNE-ADM-4093` khi nhân viên đã kích hoạt; `429 GNE-RAT-4290` quá 3 lần / giờ |
| `PUT /admin/staff/{id}/permissions` | `{ "staff_title": "CUSTOM", "permissions": [...] }` | `200` + `warnings: ["SEGREGATION_OF_DUTIES"]` khi có cả `PROCESS_PAYOUT` và `UPDATE_COMMISSION`; `403 GNE-SEC-4031` khi cấp `MANAGE_RBAC`. **Không** thu hồi phiên (sửa 2026-11-21, plan B1 D19): mã quyền đọc lại từ CSDL ở mỗi request nên có hiệu lực ngay ở request kế tiếp; server gửi `{ "type": "PERMISSIONS_CHANGED" }` lên `/user/queue/account` để giao diện nhân viên tải lại `/admin/me` |
| `POST /admin/staff/{id}/lock` | `{ "reason": "Nhân viên đã chấm dứt hợp đồng" }` | `200` |
| `POST /admin/staff/{id}/unlock` | — | `200` |
| `DELETE /admin/staff/{id}` | — | `204`; `409 GNE-ADM-4092` khi xóa chính mình. Xóa mềm: thu hồi quyền + phiên, ẩn danh hóa tài khoản (email được giải phóng để mời lại) |

`POST …/lock`, `PUT …/permissions` trên chính mình hoặc trên Admin `ACTIVE` cuối cùng → `409 GNE-ADM-4092`; `PUT …/permissions` trên tài khoản ADMIN → `403 GNE-SEC-4031`.

Ghi `system_logs STAFF_INVITED / PERMISSION_GRANTED / PERMISSION_REVOKED / RBAC_ROLE_CHANGED / ACCOUNT_LOCKED`.

---

### 11.19 Hàng thất lạc & đòi hãng *(plan sửa sổ cái L03, L04, L06 — `V43`)*
UC-LOG-03 luồng phụ, UC-SUP-04 · xem `VIEW_FINANCE` hoặc `HANDLE_DISPUTE` · xác nhận / bỏ qua `HANDLE_DISPUTE` · ghi nhận đền / chấp nhận mất `PROCESS_PAYOUT` · **Màn hình:** nhóm Tranh chấp › "Hàng thất lạc và đòi hãng": lọc trạng thái / loại / hãng, badge số việc chờ; chi tiết hành trình vận đơn, xem trước tiền khách / shop / sàn; nút "Xác nhận thất lạc" / "Hãng đã tìm thấy" có hộp hỏi lại.

| Method & Path | Mô tả |
|---|---|
| `GET /admin/carrier-claims?status&kind&carrier&page&size` | Danh sách khoản đòi. `status` ∈ `PENDING_REVIEW, OPEN, SETTLED, WRITTEN_OFF, DISMISSED`, `kind` ∈ `LOST_OUTBOUND, LOST_RETURN, DELIVERED_DAMAGED`. `summary.counts` theo trạng thái, trong cùng bộ lọc `kind`, `carrier` |
| `GET /admin/carrier-claims/{id}` | Chi tiết + `events[]` (hành trình vận đơn) + `preview { customer_cash, customer_coins, vendor_net, platform_advance }` |
| `POST /admin/carrier-claims/{id}/confirm` 🔁 | Xác nhận thất lạc. Chiều đi: đơn → `CANCELLED` (`CARRIER_LOST`), hoàn khách / nạp Escrow COD, Release shop. Chiều về: yêu cầu trả hàng tính lỗi hãng, hoàn khách. Khoản đòi → `OPEN`. Ghi `PARCEL_LOST_CONFIRMED`. Không còn `PENDING_REVIEW` → `409 GNE-LOG-4093` |
| `POST /admin/carrier-claims/{id}/dismiss` 🔁 | Body `{ "note": "Hãng đã tìm thấy" }` (bắt buộc). Vận đơn về trạng thái trước khi `LOST`; ghi `PARCEL_LOST_DISMISSED` |
| `POST /admin/carrier-claims/{id}/write-off` 🔁 | `PROCESS_PAYOUT`. Body `{ "reason": "…" }` (bắt buộc). Hãng không đền: Nợ `CARRIER_LOSS_EXPENSE` / Có `CARRIER_CLAIM_RECEIVABLE` phần còn lại; → `WRITTEN_OFF` |

Một dòng danh sách, cũng là khối `claim` của chi tiết và phản hồi của `confirm` / `dismiss` (`write-off` trả `204`):
```json
{
  "id": 12, "order_id": 231, "shipment_id": 118, "refund_request_id": null,
  "carrier_type": "GHN", "kind": "LOST_OUTBOUND", "status": "PENDING_REVIEW",
  "advanced_amount": 0, "suggested_amount": 640000, "compensated_amount": 0, "outstanding_amount": 0,
  "reviewed_by": null, "reviewed_at": null, "note": null, "reminders_sent": 1,
  "shipment_status_before": "IN_TRANSIT", "created_at": "2026-12-20T08:00:00+07:00"
}
```
`advanced_amount` = tiền sàn đã ứng, `suggested_amount` = số nên đòi hãng, `compensated_amount` = hãng đã đền, `outstanding_amount` = còn phải đòi. `refund_request_id` chỉ có với `LOST_RETURN` và `DELIVERED_DAMAGED`.

`GET /admin/carrier-claims/{id}`:
```json
{
  "claim": { "id": 12, "kind": "LOST_OUTBOUND", "status": "PENDING_REVIEW" },
  "order": { "id": 231, "code": "TR-20261215-000231", "status": "DELIVERING", "payment_method": "VNPAY" },
  "tracking_code": "GHN8841200",
  "events": [ { "status": "LOST", "occurred_at": "2026-12-20T08:00:00+07:00", "location": "Kho Củ Chi", "description": "Thất lạc hàng" } ],
  "preview": { "customer_cash": 640000, "customer_coins": 0, "vendor_net": 590000, "platform_advance": 640000 }
}
```

Đơn của khách (7.2) và của shop thêm `lost_parcel { status: "VERIFYING" | "CONFIRMED", reported_at, cod }` khi có khoản đòi thất lạc chiều đi (đã bỏ qua thì `null`). `GET /admin/queues` thêm `carrier_claims_pending` (`HANDLE_DISPUTE`). Job nhắc nhân viên khoản chờ xác minh quá 24 và 48 giờ, mỗi mốc một lần. Máy dev giả lập hành trình bằng `node scripts/webhooks/carrier-journey.mjs --tracking <mã> --journey lost`.

### 11.20 Giao dịch ngân hàng chưa khớp *(plan sửa sổ cái L02)*
UC-PAY-06 · xem `VIEW_FINANCE` · khớp lại `PROCESS_PAYOUT` · **Màn hình:** nhóm Tài chính › "Giao dịch chưa khớp": mã SePay, chiều tiền, số tiền, nội dung, lý do tiếng Việt, số lần đã thử, nút "Khớp lại".

| Method & Path | Mô tả |
|---|---|
| `GET /admin/bank-transactions?status=UNMATCHED&type&page&size` | `note` gốc + `reason` (mã đã tách: `ERROR`, `AMOUNT_MISMATCH`, `NO_CODE`, …) + `retry_count` |
| `POST /admin/bank-transactions/{id}/rematch` 🔁 | Chạy lại bước khớp nội dung. Đã `MATCHED` → trả nguyên trạng. Lệch số tiền / sai mã → vẫn `UNMATCHED`, `note` mới |

Phản hồi của cả hai (danh sách là mảng các dòng này):
```json
{
  "id": 88, "sepay_id": 5521044, "transfer_type": "IN", "amount": 389000,
  "content": "TR123 chuyen tien", "reference_code": "FT26170123456", "transaction_date": "2026-12-20T09:12:00+07:00",
  "status": "UNMATCHED", "note": "AMOUNT_MISMATCH: cần 390000, nhận 389000", "reason": "AMOUNT_MISMATCH",
  "retry_count": 0, "auto_retry": false, "created_at": "2026-12-20T09:12:03+07:00"
}
```
`status` ∈ `MATCHED, UNMATCHED, IGNORED` (mặc định `UNMATCHED`), `type` ∈ `IN, OUT`. `auto_retry = true`: hệ thống còn tự thử lại, nhân viên chưa cần làm gì.

Job `BankRematchJob` mỗi 5 phút thử lại giao dịch có `note` bắt đầu `ERROR:` (tối đa 5 lần trong 24 giờ). Job `VnpayRefundSyncJob` mỗi 15 phút hỏi `querydr` cho lệnh VNPay `PENDING` đã gọi cổng quá 10 phút.

### 11.21 Tất toán *(plan sửa sổ cái L06, L07 — `V45`)*
UC-PAY-06 · xem `VIEW_FINANCE` · lập / hủy `PROCESS_PAYOUT` · **Màn hình:** nhóm Tài chính › "Tất toán": 4 ô số dư cần xử lý (`GATEWAY_CLEARING`, `SHIPPING_PAYABLE`, `CARRIER_CLAIM_RECEIVABLE`, `CUSTOMER_REFUND_PAYABLE`), lịch sử phiếu; hộp tạo phiếu 3 loại có xem trước bút toán và cảnh báo chênh lệch.

| Method & Path | Mô tả |
|---|---|
| `GET /admin/settlements/balances` | `{ gateway_clearing, shipping_payable, carrier_claim_receivable, customer_refund_payable }` — số dư hiện tại |
| `GET /admin/settlements/carrier-payables?carrier=GHN` | Đơn đã đóng Escrow còn nợ phí ship hãng: `order_id`, `order_code`, `owed` (= Σ `SHIPPING_PAYABLE` của đơn − đã tất toán) |
| `GET /admin/settlements?kind&status&page&size` | Lịch sử phiếu |
| `GET /admin/settlements/{id}` | Chi tiết + `items[]` + `entries[]` (bút toán) |
| `POST /admin/settlements` 🔁 | Body theo `kind`: `GATEWAY_PAYOUT { bank_transaction_id, gross_amount }`; `CARRIER_PAYMENT { carrier, order_ids[], invoice_amount }` → phiếu `PENDING`, khối `transfer` nội dung `TRST{id}`; `CARRIER_COMPENSATION { bank_transaction_id, allocations[{ claim_id, amount }], accept_shortfall }`. Vượt số dư → `422 GNE-PAY-4222`; giao dịch ngân hàng đã dùng → `409 GNE-PAY-4096` |
| `POST /admin/settlements/{id}/cancel` | Chỉ phiếu `PENDING` (chưa chuyển khoản) |

Mỗi loại phiếu nhận thêm `reason` (tùy chọn, ≤ 500) để giải thích phần chênh lệch. Một phiếu (danh sách, chi tiết, lập, hủy đều trả dạng này; danh sách để trống `items`, `entries`):
```json
{
  "id": 7, "code": "STL-20261220-7", "kind": "CARRIER_PAYMENT", "counterparty": "GHN",
  "settled_amount": 84000, "bank_amount": 86000, "difference_amount": 2000, "difference_reason": "Phụ phí vùng xa",
  "bank_transaction_id": null, "status": "PENDING", "created_by": 8,
  "created_at": "2026-12-20T10:00:00+07:00", "posted_at": null,
  "transfer": { "content": "TRST7", "amount": 86000 },
  "items": [ { "order_id": 231, "carrier_claim_id": null, "amount": 28000 } ],
  "entries": [ { "account": "SHIPPING_PAYABLE", "debit": 84000, "credit": 0 } ]
}
```
`settled_amount` = số đã ghi trong sổ, `bank_amount` = tiền thật qua ngân hàng, `difference_amount` = phần chênh đưa vào chi phí. `transfer` chỉ có với phiếu trả hãng; `entries` có khi phiếu đã `POSTED`. Với `CARRIER_COMPENSATION` thì `items[].carrier_claim_id` có giá trị, `order_id = null`. `status` ∈ `PENDING, POSTED, CANCELLED`.

SePay báo tiền ra nội dung `TRST{id}` đúng số tiền → phiếu `POSTED` + bút toán `SETTLEMENT`.

### 11.22 Hoàn khoản trả trùng / trả trễ *(plan sửa sổ cái L05 — `V44`)*
Khách trả lần hai cho cùng phiên (kể cả chuyển khoản lại đúng mã đã trả), trả vào mã cũ sau khi đổi cách thanh toán, hoặc trả sau khi phiên đã hủy: hệ thống mở lệnh hoàn đúng số vừa nhận (`purpose = DUPLICATE_PAYMENT | LATE_PAYMENT`). VNPay gọi API hoàn sau commit; VietQR chờ khách nhập tài khoản nhận tiền rồi nhân viên chuyển khoản nội dung `TRDP{id}`. Admin thấy lệnh ở màn Trả hàng & Hoàn tiền với nhãn "Trả trùng" / "Trả trễ".

| Method & Path | Mô tả |
|---|---|
| `GET /me/payment-refunds` | Lệnh hoàn trả trùng / trả trễ của tôi: `id`, `code`, `purpose`, `method`, `status`, `amount`, `source_payment_code` (mã `TR…` của lần trả thừa), `needs_account`, `account_masked` |
| `PUT /me/payment-refunds/{id}/payout-account` | Body `{ bank_code, account_number, account_holder }`. Chỉ chủ giao dịch (khác → `404`); lưu bản mã hóa và bản che số |
| `GET /admin/payment-refunds?purpose&status&page&size` | `VIEW_FINANCE` / `HANDLE_DISPUTE` |
| `POST /admin/payment-refunds/{id}/execute` | Lệnh cũ (`auto_execute = false`): nhân viên bấm để gọi VNPay |
| `POST /admin/payment-refunds/{id}/mark-transferred` | Xác nhận đã chuyển khoản tay. Body tùy chọn `{ "bank_reference": "FT26170123456" }` (≤ 100) |

Dòng phía Admin (danh sách và phản hồi hai thao tác trên):
```json
{
  "id": 41, "code": "TRDP41", "purpose": "DUPLICATE_PAYMENT", "method": "VIETQR", "status": "PENDING", "amount": 389000,
  "customer_id": 20411, "source_payment_code": "TR912", "needs_account": false, "account_masked": "Vietcombank ••6712",
  "auto_execute": true, "failure_reason": null, "created_at": "2026-12-20T09:15:00+07:00", "completed_at": null,
  "account": { "bank_code": "VCB", "bank_name": "Vietcombank", "account_number": "0071000006712", "account_holder": "TRAN THI MAI" }
}
```
`account` là số tài khoản bản rõ để nhân viên chuyển khoản, `null` khi khách chưa nhập.

## 12. Webhook & API nội bộ

Không có màn hình nhưng bắt buộc để các màn hình thanh toán, giao hàng, KYC, cảm xúc đánh giá chạy. Mọi webhook **idempotent** theo mã giao dịch, luôn trả 2xx cho bên gọi khi đã xử lý (kể cả trùng).

| Method & Path | Bên gọi | Xác thực | Việc làm |
|---|---|---|---|
| `GET /payments/vnpay/return` | Trình duyệt khách (VNPay chuyển về) | `vnp_SecureHash` HMAC-SHA512 | Chỉ kiểm chữ ký rồi `302` về `{return_url}?session_id=…&result=success|failed` (trạng thái thật lấy từ IPN) |
| `GET /payments/vnpay/ipn` | VNPay | HMAC-SHA512 | Xác nhận thanh toán → đơn `PAID`, ký quỹ `HELD`. Trả `{"RspCode":"00"}`; sai chữ ký `97`; đã nhận tiền `02`; giao dịch đã bị thay hoặc hủy mà khách vẫn trả → `00` và mở lệnh hoàn (11.22); lệch tiền `04` (LLD SD-03) |
| `POST /payments/sepay/webhook` | SePay | Header `Authorization: Apikey …` | Tiền vào nội dung `TR…` → thanh toán VietQR; tiền vào từ hãng vận chuyển → tạo phiên `cod-remittances`; tiền ra `TRWD…` → lệnh rút `COMPLETED`; tiền ra `TRRF…` → hoàn tiền `SUCCESS`. Body theo định dạng SePay (camelCase: `id`, `gateway`, `transactionDate`, `accountNumber`, `code`, `content`, `transferType` `in/out`, `transferAmount`, `accumulated`, `subAccount`, `referenceCode`, `description`), idempotent theo `id`; trả `200 { "success": true }` |
| `POST /shipping/{carrier}/webhook/{secret}` | GHN, GHTK, ViettelPost, J&T | `secret` riêng của hãng trên URL | `carrier` ∈ `ghn, ghtk, viettel_post, jnt_express`; body gồm `OrderCode`, `Status`, `Time` và các trường tùy chọn `Warehouse`, `Reason`. Ghi `shipment_events`, cập nhật đơn (`DELIVERING`, `DELIVERED`, `DELIVERY_FAILED`, `RETURNING`…); trả `200` với thân rỗng |
| `PATCH /internal/kyc/{id}/result` | AI Worker | `X-Internal-Token` | **Đã sửa 2026-11-18 (ADR 0011 mục 5):** worker không kết luận. Body `{ checks: {qr_code, mrz, mrz_qr_match, cccd_number_valid, expiry_rule_valid, face_match, face_duplicate, national_emblem, fingerprint} (true/false/null), face_match_score, liveness_score, signals[{code}], extracted{identity_number, full_name, date_of_birth, gender, address, issue_date, expiry_date, legacy_identity_number}, errors[], model{} }` → backend tính điểm theo bảng `genie.kyc.risk.points` và tự duyệt / chuyển duyệt tay / từ chối; idempotent; trả `200 { "kyc_status" }`. Yêu cầu gửi đi: `POST {AI_WORKER_URL}/kyc/verify {kyc_id, documents{id_front, id_back, selfie} (URL 5 phút), declared{identity_number, full_name}, biometric_consent, callback_url}` → `202` |
| `PATCH /internal/reviews/{id}/sentiment` | AI Worker | `X-Internal-Token` | `{ "label": "NEGATIVE", "score": 0.91, "model": "phobert-genie-v1" }` → lưu `aspect_sentiment_json = {overall, score, model, analyzedAt}` (gọi lại ghi đè — idempotent), xóa cache cảm xúc của shop; `label` ∈ `POSITIVE, NEUTRAL, NEGATIVE`, `score` 0–1, `model` ≤ 100 ký tự (sai → `422 GNE-VAL-4220`); không có đánh giá → `404`; trả `200 { "review_id", "overall" }`. Yêu cầu gửi đi (plan C7 D15, sau commit, chỉ đánh giá có chữ): `POST {AI_WORKER_URL}/sentiment {review_id, text, callback_url}` → `202`; lỗi / quá 10 giây → thử lại sau 2 / 8 / 30 giây. `AI_WORKER_MODE=stub` chấm bằng từ khóa ngay trong backend |
| `GET /actuator/health` (gốc máy chủ, **không** có `/api/v1`) | Uptime Kuma, Docker healthcheck | — | `{ "status": "UP" }` — Spring Boot Actuator, **không** bọc phong bì §0.3. Trước 1.23 tài liệu ghi `/public/health`, đường này chưa từng có |

**Hiện thực plan C3 (2026-11-29):**

- **IPN VNPay** kiểm theo thứ tự: chữ ký HMAC-SHA512 (`97`) → giao dịch theo `vnp_TxnRef = TR{id}` (khóa dòng; không có → `01`) → `vnp_Amount = amount × 100` (`04`) → giao dịch đã kết thúc (`02`) → `vnp_ResponseCode = 00` **và** `vnp_TransactionStatus = 00`: giao dịch `SUCCESS`, mọi đơn con `PAID`, giữ chỗ `CONFIRMED` + trừ tồn cứng, phiên `COMPLETED`, ký quỹ mỗi đơn `HELD`, bút toán `ESCROW_IN` — **một transaction**; mã khác: giao dịch `FAILED`, đơn giữ `PENDING_PAYMENT` (`payment_status = FAILED`). Trả `00`. Lỗi bất ngờ → rollback, trả `99` (VNPay gửi lại). IPN và Return gọi cùng lúc / IPN gửi lại nhiều lần chỉ ghi nhận **một** lần.
- **Return URL** chỉ kiểm chữ ký rồi `302` về `return_url` của giao dịch (`?session_id=…&result=success|failed|invalid`) — **không** đổi trạng thái.
- **SePay** xác thực `Authorization: Apikey {SEPAY_API_KEY}` (sai → `401`, không ghi gì). Mỗi webhook ghi một dòng `bank_transactions` **trước** khi khớp (trùng `id` → bỏ qua, vẫn `200`). Khớp nội dung: chữ hoa, bỏ ký tự không phải chữ / số, thử `TRRF\d+` → `TRWD\d+` → `TR\d+`. Tiền vào `TR{id}` đúng số tiền + giao dịch `PENDING` → cùng đường thành công với IPN; lệch tiền / không mã → `UNMATCHED` + thông báo Admin; tiền tới khi đơn đã tự hủy (`AUTO_CANCELLED`) → `UNMATCHED` (`note = LATE_PAYMENT_REFUND`) để Staff hoàn tay; tiền tới khi phiên quá hạn nhưng chưa bị hủy → giữ chỗ lại, đủ hàng thì xác nhận như thành công.
- Giả lập SePay (`SEPAY_MODE=stub`, mặc định theo `PAYMENT_MODE`): `POST /api/v1/dev/payments/sepay/transfers { "content": "TR123", "amount": 1190750, "transfer_type": "in" }` dựng body + Apikey đúng định dạng SePay rồi đi qua đúng webhook ở trên (chỉ có khi stub).

### 12.2 Tác vụ nền & email tự động (không có endpoint)

Các use case hệ thống không có API gọi từ client nhưng làm thay đổi dữ liệu mà màn hình đọc qua các endpoint ở trên. Chạy bằng `@Scheduled` + `SELECT … FOR UPDATE SKIP LOCKED` (LLD mục 10).

| Tác vụ | Chu kỳ | UC | Kết quả thấy ở API / màn hình |
|---|---|---|---|
| Hủy phiên / đơn quá hạn thanh toán, nhả tồn, hoàn voucher & Điểm | 60 giây | **UC-ORD-08** | Đơn `AUTO_CANCELLED` ("Tự huỷ do quá hạn") ở `GET /me/orders`; phiên `EXPIRED` ở `GET /me/checkout-sessions/{id}`; ô VietQR "Mã QR đã hết hạn" |
| Tự hoàn tất đơn `DELIVERED` (online) / `PAID` (COD đã đối soát) quá 7 ngày kể từ `delivered_at`, không có yêu cầu trả hàng đang mở (`genie.order.auto-complete-after`, mặc định `P7D`); đơn COD đối soát xong sau khi khách đã xác nhận / đã quá 7 ngày → hoàn tất ngay | 1 giờ | **UC-ORD-12** | Đơn `COMPLETED`, `return_window_closed = true`; giải ngân ngay trong lượt chạy (UC-PAY-07) |
| Hàng bị hãng hoàn về shop (`RETURNED_AWAITING_ACTION`) quá hạn xử lý (`genie.order.return-decision-window`, mặc định `PT48H` kể từ mốc hãng báo `returned`) mà shop chưa giao lại / kết thúc, khách chưa hủy → tự kết thúc đơn | 15 phút | UC-LOG-03 (v1.19) | Đơn `RETURNED_TO_VENDOR`, hàng về kho; online → hoàn tiền hệ thống `DELIVERY_FAILED_RETURNED`; COD → đóng ký quỹ chưa thu; báo khách + shop. Máy dev: `POST /dev/orders/return-timeout` |
| Shop trễ bàn giao (`OverdueHandoverJob`; policy 10.7): nhắc ở hạn, cảnh báo sau 6 ngày trễ, tự hủy sau 7 ngày trễ khi cảnh báo đã gửi đủ 24 giờ (`genie.order.handover-*`) | 1 giờ | UC-LOG-01, UC-LOG-16 (v1.25) | `handover` ở 7.2, 10.3; đơn `CANCELLED_BY_VENDOR` với `cancelled_by = SYSTEM`, `cancel_reason = HANDOVER_TIMEOUT` |
| Giải ngân ký quỹ đơn `COMPLETED` (bỏ qua ký quỹ `FROZEN` / `DISPUTED`) | 15 phút | **UC-PAY-07** | Dòng `RELEASE` ở `GET /seller/wallet/transactions`, `available_balance` tăng; bút toán `ESCROW_RELEASE` + `PAYOUT_ACCRUE` ở `GET /admin/ledger-entries` |
| Tự xác nhận đơn shop chưa xử lý sau 24 giờ | 15 phút | UC-LOG-16 | `health_30d.auto_confirmed_orders` ở Phân tích |
| Hạn phản hồi trả hàng (shop 48 giờ → tự đồng ý; khách quá hạn → đóng) | 15 phút | UC-SUP-02, 03 | `status` của `refund_request` |
| Mở / đóng Flash Sale đúng giờ | 1 phút | UC-PRO-05 | `GET /public/flash-sales/current`, trạng thái chiến dịch Admin |
| Phát thông báo sàn hẹn giờ (`send_at`) | 1 phút | UC-NOT-05 | Thông báo xuất hiện ở `GET /me/notifications` + WS `/topic/platform` |
| Hết hạn yêu cầu bổ sung KYC 7 ngày → `REJECTED` | Hằng ngày | UC-VND-04 | `GET /seller/kyc` |
| Hết hạn Điểm 12 tháng (FEFO) | Hằng ngày | UC-PRO-09 | `GET /me/coins` (`expiring_soon`), dòng âm ở lịch sử Điểm |
| Kết thúc chế độ nghỉ tại `ends_at` (`VacationEndJob`, phút 0 mỗi giờ giờ VN, `SKIP LOCKED`; xóa cache trang shop / sản phẩm / voucher) | Hằng giờ | UC-VND-19 | `vacation = null` ở trang Shop / Cài đặt |
| Ẩn danh hóa tài khoản sau 30 ngày (`AnonymizeAccountsJob` — đã hiện thực) | 02:30 hằng ngày (giờ VN) | UC-AUTH-10 | Tài khoản `ANONYMIZED`, không đăng nhập được; email cũ đăng ký lại được; ảnh đại diện xóa khỏi Silo. Tới hạn mà còn đơn đang xử lý / shop còn tiền thì hoãn, hôm sau kiểm lại |
| Tính chỉ số shop (đánh giá, tỉ lệ & thời gian phản hồi chat, "Shop Yêu Thích") | Hằng giờ | UC-CAT-16 | `GET /public/shops/{id}` |
| Ghi gộp lượt xem / từ khóa / hiển thị–bấm banner từ Redis | 5 phút | UC-CAT-04, 06, ADM-12 | `GET /seller/analytics/*`, `GET /public/search/trending`, cột Hiển thị / Bấm ở Banner |
| Chạy lại phân tích cảm xúc chưa có kết quả (đánh giá có chữ, tạo trong 24 giờ, cũ hơn 2 phút, lô 50 — `SentimentRescanJob`) | 15 phút | UC-AI-07 | `GET /seller/analytics/sentiment`, `sentiment` ở Kiểm duyệt đánh giá |
| Đồng bộ trạng thái 3PL khi lỡ webhook | 30 phút | UC-LOG-03 | `shipment.events` ở `GET /me/orders/{id}` |
| Đối soát ví / sổ cái, báo `ESCROW_DISCREPANCY` | Hằng đêm | UC-PAY-06 | Thông báo Admin ở `GET /me/notifications` |
| Gửi lại email lỗi (tối đa 3 lần — `EmailRetryJob`: lỗi lần 1 / 2 / 3 → gửi lại sau 1 / 5 / 25 phút, lô 50, `SKIP LOCKED`; cũng gửi thư `PENDING` bị bỏ dở do tắt máy) | 5 phút | UC-NOT-03 | — (nhật ký = dòng `notifications` kênh `EMAIL`, không hiện ở hộp thư) |

**Email tự động (UC-NOT-03)** — gửi bất đồng bộ qua SMTP sau khi transaction commit, không có endpoint. Email giao dịch đi qua **outbox** (dòng `notifications` kênh `EMAIL` ghi trong transaction nghiệp vụ — ENTITY 10.1 mục f); mẫu HTML dùng chung một layout, có bản chữ thuần (`multipart/alternative`), ngôn ngữ theo `customer_profiles.preferred_language`. Cột *Mẫu* = `MailTemplate` (hiện thực C11, 2026-12-06).

| Sự kiện | Người nhận | Nội dung | Mẫu | Thời điểm gửi |
|---|---|---|---|---|
| Mã OTP (đăng ký, đăng nhập, quên mật khẩu, mở khóa, đổi email, thao tác 🔐) | Người dùng | Mã 6 số, hạn 5 phút | `OTP` | Gửi ngay trong request (không qua outbox; có nhật ký khi đã có tài khoản) |
| Đặt hàng thành công / thanh toán thành công (hóa đơn điện tử) | Khách | Mã đơn, từng đơn con + dòng hàng, giảm giá, tổng tiền | `ORDER_PLACED` | COD: lúc đặt; VNPay / VietQR: khi IPN / webhook xác nhận trả tiền (một thư cho cả phiên) |
| Thanh toán thất bại | Khách | Mã giao dịch, số tiền, hạn giữ hàng, link thanh toán lại | `PAYMENT_FAILED` | Khi IPN báo thất bại (cùng phiên trong 10 phút chỉ một thư) |
| Shop từ chối / khách hủy đơn / đơn tự hủy quá hạn | Khách (+ shop khi khách hủy) | Lý do, tiền / Điểm / voucher đã hoàn | `ORDER_CANCELLED` | Trong transaction hủy |
| Shop trễ bàn giao: lượt nhắc và cảnh báo cuối (policy 10.7) | Khách và shop | Mã đơn, lúc đơn tự hủy | `ORDER_HANDOVER_LATE` | Quá hạn bàn giao; trễ 6 ngày |
| Có đơn mới cần xác nhận | Shop | Mã đơn, dòng hàng, tổng, hạn 24 giờ | `NEW_ORDER_FOR_VENDOR` | COD: lúc đặt; online: khi đã trả tiền |
| Kết quả KYC (duyệt / từ chối / yêu cầu bổ sung) | Shop | Lý do, hạn 7 ngày | `KYC_APPROVED / KYC_REJECTED / KYC_SUPPLEMENT` | Sau commit quyết định |
| Kết quả duyệt sản phẩm | Shop | Lý do từ chối | `PRODUCT_APPROVED / PRODUCT_REJECTED` | Sau commit quyết định |
| Yêu cầu trả hàng mới | Shop | Mã yêu cầu, mã đơn, số tiền, hạn phản hồi 48 giờ | `REFUND_REQUEST_NEW` | Trong transaction tạo yêu cầu |
| Shop xử lý yêu cầu trả hàng (bổ sung bằng chứng / đồng ý / từ chối / chuyển sàn / đã nhận hàng hoàn / đóng) | Khách | Bước mới, chi tiết | `REFUND_REQUEST_UPDATE` | Trong transaction đổi bước |
| Kết quả phân xử | Khách, shop | Quyết định, giải thích | `DISPUTE_RESULT` | Trong transaction phân xử |
| Đã hoàn tiền | Khách | Số tiền, Điểm hoàn, phương thức, mã giao dịch | `REFUND_COMPLETED` | Khi lệnh hoàn thành công |
| Lệnh rút tiền được duyệt / từ chối / hoàn tất | Shop | Số tiền, tài khoản nhận (che số), lý do, mã giao dịch ngân hàng | `WITHDRAWAL_APPROVED / REJECTED / COMPLETED` | Trong transaction đổi trạng thái lệnh rút |
| Kiện hàng được xác nhận thất lạc (chiều đi hoặc hàng khách trả) | Shop | Mã đơn, số tiền shop vẫn nhận, tiền đã vào ví hay còn bị giữ | `LOST_PARCEL_SHOP` | Trong transaction xác nhận; mỗi kiện một thư |
| Đăng nhập thiết bị lạ, đổi mật khẩu | Người dùng | Thời điểm, thiết bị | `NEW_DEVICE_LOGIN / PASSWORD_CHANGED` | Gửi ngay sau commit + nhật ký |
| Yêu cầu xóa tài khoản, tài khoản được mở lại | Người dùng | Thời điểm, hạn ẩn danh | `DELETION_SCHEDULED / ACCOUNT_REACTIVATED` | Outbox sau commit |
| Lời mời nhân viên | Nhân viên mới | Link kích hoạt (`POST /auth/staff-activations`) | `STAFF_INVITATION` | Gửi ngay (link có token — không lưu vào outbox) + nhật ký |
| Đổi / xóa tài khoản nhận tiền | Shop | Ngân hàng, số tài khoản che | `PAYOUT_ACCOUNT_CHANGED` | Trong transaction đổi tài khoản |

Máy dev (profile `local`): `GET /api/v1/dev/mail-preview` liệt kê mẫu; `GET /api/v1/dev/mail-preview/{MẪU}?lang=vi|en&format=html|text` dựng mẫu với dữ liệu giả (không gửi).

---

## 13. Realtime — WebSocket (STOMP)

Endpoint `wss://api.genie.vn/ws`, header `Authorization: Bearer …` khi `CONNECT`. **Hiện thực (2026-11-21):** WebSocket thuần (không SockJS), simple broker trong bộ nhớ; token sai / đã thu hồi → khung `ERROR` rồi đóng; chỉ được `SUBSCRIBE` `/user/queue/**` và `/topic/platform`; origin theo `CORS_ALLOWED_ORIGINS`. Tin JSON snake_case. Đã có kênh `/user/queue/account`; `/user/queue/notifications` + `/topic/platform` theo plan thông báo 2026-11-26; `/user/queue/chat` + `/app/chat.*` theo plan chat 2026-11-26; các kênh khác chờ plan Payment. TLCN một instance — không dùng Redis Pub/Sub (DATN). Swagger không mô tả được STOMP — Apidog hỗ trợ tab WebSocket, hoặc ghi chú như dưới.

| Kênh | Hướng | Dữ liệu | Màn hình cập nhật |
|---|---|---|---|
| `/user/queue/account` | server → client | (1) `{ "type": "SESSION_REVOKED", "reason": "SUSPENDED" }` — gửi sau commit mỗi khi server thu hồi mọi phiên; `reason` ∈ `SUSPENDED` (bị khóa), `ACCOUNT_DELETED`, `PASSWORD_CHANGED`, `SUSPICIOUS_REUSE`… (2) `{ "type": "PERMISSIONS_CHANGED" }` — Admin vừa đổi quyền / chức danh của nhân viên, phiên giữ nguyên (thêm 2026-11-21, plan B1 D18, D19) | (1) Mọi trang: đăng xuất ngay, về `/auth/login` kèm câu báo theo lý do. (2) Admin Console: tải lại `/admin/me` + menu; đang ở màn vừa mất quyền → về trang chính kèm thông báo |
| `/user/queue/notifications` | server → client | `{ "type": "NEW_NOTIFICATION" \| "PLATFORM_NOTIFICATION", "notification": <phần tử 3.12>, "unread_count": 4 }` khi có thông báo mới (gửi sau commit); `{ "type": "NOTIFICATIONS_READ", "ids": ["ntf_1"] \| null, "category": null, "unread_count": 0 }` sau khi chính người đó đánh dấu đọc (đồng bộ tab / thiết bị khác) | Chuông header (Storefront, Seller, Admin), toast + âm báo |
| `/user/queue/chat` | server → client | `{ "type": "MESSAGE_CREATED", "conversation_id", "message": <8.3 theo góc nhìn người nhận>, "client_message_id", "unread_total" }` (gửi cho **cả hai** bên sau commit — bên gửi dùng làm ack "Đã nhận"); `{ "type": "MESSAGE_SEEN", "conversation_id", "up_to_message_id" }`; `{ "type": "TYPING", "conversation_id" }` (không lưu, tối đa 1 / 2 giây); `{ "type": "MESSAGE_FAILED", "client_message_id", "code", "message" }` khi gửi qua `/app/chat.send` lỗi nghiệp vụ | Khung chat, badge nút chat, badge nav Chat (Seller) |
| `/user/queue/payments` | server → client | `{ "checkout_session_id", "status": "COMPLETED" }` | Ô VietQR tự chuyển trang "Thanh toán thành công" |
| `/user/queue/counters` | server → client | `{ "cart_items", "unread_notifications", "orders_to_confirm" }` | Badge giỏ, badge "Đơn hàng" Seller |
| `/user/queue/admin-queues` | server → client | như `GET /admin/queues` | Badge nav Admin, "Việc cần xử lý" |
| `/topic/platform` | server → client | `{ "type": "PLATFORM_NOTIFICATION", "notification": <phần tử 3.12> }` — **chỉ** thông báo sàn `target = ALL` (đối tượng khác gửi riêng từng người ở `/user/queue/notifications`); client tự tăng chuông | Chuông khách / shop |
| `/app/chat.send` | client → server | như body 8.4 + `conversation_id`, `client_message_id` | — |
| `/app/chat.read` | client → server | `{ "conversation_id" }` | — |
| `/app/chat.typing` | client → server | `{ "conversation_id" }` | Dấu "…" đang gõ |

---

## 14. Bản đồ Màn hình → API

### 14.1 Storefront

| Màn hình | API (theo thứ tự gọi) |
|---|---|
| Khung chung (header, chuông, mini cart, chat nổi) | `GET /me`, `GET /me/wishlist/product-ids`, `GET /me/following/shop-ids`, `GET /public/categories`; hover: `GET /me/notifications?limit=5`, `GET /me/cart/items?limit=5`; bấm vào ô tìm: `GET /public/search/trending`; gõ tìm: `GET /public/search/suggestions`; WS |
| Trang chủ | `GET /public/banners?positions=HOME_TOP_CAROUSEL,HOME_TOP_SIDE,HOME_MIDDLE,FLASH_SALE_TOP,POPUP`, `GET /public/recommendations?size=36`, `GET /public/flash-sales/current?limit=6`, `GET /public/vouchers?featured=true&limit=4`, `GET /public/shops?featured=true&limit=6`, `POST /public/banner-events` |
| Gợi ý hôm nay | `GET /public/recommendations?page=2&size=30` |
| Trang danh mục | `GET /public/categories/{slug}`, `GET /public/banners?positions=CATEGORY_TOP&category_id=`, `GET /public/products?category_id=&include_facets=true` `GET /public/brands/verified` (bộ lọc thuộc tính ngành lấy từ `summary.facets.attribute` — không có endpoint `attribute-filters` riêng, plan 2026-11-24 D9; ô "Shop có voucher" theo D8) |
| Tìm kiếm (toàn sàn / trong shop) | `GET /public/products?q=&include_facets=true[&shop_id=]`; rỗng: `GET /public/products?sort=BEST_SELLING&size=5` |
| Trang Shop | `GET /public/shops/{id}`, `GET /public/vouchers?shop_id=`, `GET /public/products?shop_id=&sort=`, `PUT/DELETE /me/following/{id}`, `POST /me/vouchers`, `POST /me/conversations` |
| Chi tiết sản phẩm | `GET /public/products/{id}`, `POST /public/products/{id}/views`, `GET /public/products/{id}/reviews`, `GET /public/products/{id}/similar`, `POST /me/cart/items`, `PUT/DELETE /me/wishlist/{id}`, `PUT/DELETE /me/following/{shop_id}`, `PUT/DELETE /reviews/{id}/helpful-vote`, `POST /reviews/{id}/reports` |
| Trang chiến dịch | `GET /public/campaigns/{slug}`, `GET /public/products?discount_min=45`; `sitemap.xml`: `GET /public/campaigns/slugs` |
| Giỏ hàng | khách vãng lai: `GET /public/variants?ids=`, sau đăng nhập `POST /me/cart/merge`; `GET /me/cart`, `POST /me/checkout/preview`, `PATCH /me/cart/items/{id}`, `DELETE /me/cart/items?ids=`, `GET /public/products/{id}/variants`, `POST /me/checkout/applicable-vouchers` |
| Thanh toán | `POST /me/checkout/preview`, `GET /me/addresses`, `POST /me/checkout/applicable-vouchers`, `POST /me/checkout-sessions` |
| VNPay / VietQR / kết quả | `GET /me/checkout-sessions/{id}` (poll hoặc WS `/user/queue/payments`), `POST /me/checkout-sessions/{id}/payments` |
| Đặt hàng thành công / thất bại | `GET /me/checkout-sessions/{id}` |
| Tài khoản › Đơn mua | `GET /me/orders?status_group=`, `POST /me/orders/{id}/cancel`, `POST /me/checkout-sessions/{id}/cancel`, `POST /me/checkout-sessions/{id}/payments`, `POST /me/orders/{id}/confirm-receipt`, `POST /me/cart/items/batch` |
| Theo dõi đơn | `GET /me/orders/{id}`, `POST /me/orders/{id}/confirm-receipt`, `POST /me/orders/{id}/refund-returned`, `POST /me/refund-requests`, `GET /me/refund-requests/{id}`, `POST /me/refund-requests/{id}/evidence|escalate|accept-rejection`, `GET /public/banks`, `POST /uploads/presigned-urls`; trả trùng / trả trễ: `GET /me/payment-refunds`, `PUT /me/payment-refunds/{id}/payout-account` |
| Đánh giá sản phẩm (modal) | `POST /uploads/presigned-urls`, `POST /me/reviews` |
| Tài khoản › Hồ sơ | `GET /me/profile`, `PATCH /me/profile`, `POST /me/email-change-requests`, `POST /me/email-change-requests/{id}/confirm`, `POST /me/otp-challenges {ACCOUNT_DELETION}`, `PUT/DELETE /me/deletion-request` |
| Tài khoản › Địa chỉ | `GET/POST/PUT/PATCH/DELETE /me/addresses`, `GET /public/regions/provinces`, `GET /public/regions/provinces/{id}/wards`, `GET /public/regions/reverse-geocode` |
| Tài khoản › Mật khẩu | `POST /me/password/verify`, `POST /me/otp-challenges {PASSWORD_CHANGE}`, `PUT /me/password` |
| Tài khoản › Liên kết đăng nhập | `GET /me/login-methods`, `POST /me/identities/google/authorize` → Google → `/auth/oauth-callback` → `POST /me/identities/google`; gỡ: `DELETE /me/identities/google {current_password}` |
| Tài khoản › Thiết bị | `GET /me/sessions`, `DELETE /me/sessions/{id}`, `DELETE /me/sessions?scope=others` |
| Tài khoản › Thông báo | `GET /me/notifications`, `PATCH /me/notifications/{id}`, `POST /me/notifications/mark-all-read` |
| Tài khoản › Kho Voucher | `GET /me/vouchers`, `POST /me/vouchers`, `DELETE /me/vouchers/{id}` |
| Tài khoản › Điểm Genie | `GET /me/coins`, `POST /me/coins/check-ins`, `GET /me/coins/transactions`, `GET /public/coin-rewards`, `POST /me/coins/redemptions` |
| Tài khoản › Yêu thích | `GET /me/wishlist`, `DELETE /me/wishlist/{id}`, `POST /me/cart/items` |
| Tài khoản › Shop theo dõi | `GET /me/following`, `DELETE /me/following/{id}` |
| Chat nổi | `GET /me/conversations`, `POST /me/conversations`, `GET /me/conversations/{id}/messages`, WS `/app/chat.send`, `POST /me/conversations/{id}/read`, `GET /me/orders?shop_id=` |
| Trở thành Người bán | `GET /public/categories`, `POST /me/shop-registrations`, `POST /me/shop-registrations/{id}/confirm` |

### 14.2 Auth

| Màn hình | API |
|---|---|
| Đăng nhập (mật khẩu) | `POST /auth/sessions` |
| Đăng nhập (OTP) | `POST /auth/otp-challenges {LOGIN}` → `POST /auth/otp-challenges/{id}/verify` |
| Tài khoản tạm khoá | "Xác minh qua email": `POST /auth/otp-challenges {ACCOUNT_UNLOCK}` → `…/verify`; "Liên hệ hỗ trợ": trang tĩnh Trung tâm trợ giúp |
| Đăng ký | `POST /auth/registrations` → `POST /auth/otp-challenges/{id}/verify` |
| Quên mật khẩu | `POST /auth/otp-challenges {PASSWORD_RESET}` → `…/verify` → `POST /auth/password-resets` |
| Gửi lại mã | `POST /auth/otp-challenges/{id}/resend` |
| Google / Zalo | `GET /auth/oauth/{provider}/authorize?next=` → Google / Zalo → `/auth/oauth-callback` (cố định) → `POST /auth/oauth/{provider}/token`; Zalo lần đầu: `POST /auth/oauth/{provider}/signup` → `POST /auth/otp-challenges/{id}/verify` |
| Nhân viên kích hoạt tài khoản | `POST /auth/staff-activations/otp-challenges` → `POST /auth/staff-activations` |
| Đăng xuất | `DELETE /auth/sessions/current` |

### 14.3 Seller Center

| Màn hình | API |
|---|---|
| Khung (sidebar, chuông, ô tìm nhanh) | `GET /seller/me`, `GET /me/notifications`, `GET /seller/search?q=`, WS |
| Tổng quan | `GET /seller/dashboard`, `GET /seller/analytics/revenue?range=`, `GET /seller/orders?size=5` |
| Đơn hàng | `GET /seller/orders?tab=`, `GET /seller/orders/{id}`, `POST /seller/orders/{id}/confirm|reject|prepare|redeliver|confirm-return-refund`, `GET /seller/orders/{id}/shipping-quotes`, `POST /seller/orders/{id}/shipments`, `GET /seller/orders/{id}/shipping-label` |
| Đơn hàng › Trả hàng | `GET /seller/refund-requests`, `POST /seller/refund-requests/{id}/request-evidence|approve|reject|confirm-return-received|escalate` |
| Sản phẩm (danh sách) | `GET /seller/products?status=`, `PATCH /seller/products/{id}`, `DELETE /seller/products/{id}` |
| Sản phẩm (form) | `GET /seller/products/{id}`, `GET /public/categories`, `GET /seller/categories/{id}/listing-rules`, `GET/POST /seller/brands`, `POST /uploads/presigned-urls`, `POST /seller/products` / `PUT /seller/products/{id}` |
| Ví & Escrow | `GET /seller/wallet`, `GET /seller/wallet/transactions`, `GET /seller/wallet/transactions/export`, `POST /me/otp-challenges {WITHDRAWAL}`, `POST /seller/withdrawals` |
| Hồ sơ KYC | `GET /seller/kyc`, `POST /uploads/presigned-urls {KYC_DOCUMENT}`, `PUT /seller/kyc/draft`, `POST /seller/kyc/submissions`, `POST /seller/kyc/manual-review-requests` |
| Danh mục toàn sàn | `GET /seller/categories`, `GET/POST /seller/category-proposals` |
| Khuyến mãi | `GET /seller/vouchers`, `GET/POST/PUT/PATCH /seller/vouchers/{id}`, `GET /seller/flash-sales?registrable=true`, `GET /seller/flash-sales/{id}/eligible-products|items`, `POST /seller/flash-sales/{id}/items` |
| Chat | `GET /seller/conversations`, `GET /seller/conversations/{id}/messages`, WS, `POST /seller/conversations/{id}/read`, `GET /seller/orders?customer_id=` |
| Đánh giá | `GET /seller/reviews?filter=`, `PUT /seller/reviews/{id}/reply`, `POST /reviews/{id}/reports` |
| Phân tích | `GET /seller/analytics/overview`, `GET /seller/analytics/traffic-sources`, `GET /seller/analytics/top-products`, `GET /seller/analytics/sentiment` |
| Cài đặt | `GET /seller/settings`, `PATCH /seller/settings`, `PUT /seller/pickup-address`, `GET /public/regions/**`, `GET /public/banks`, `POST /seller/payout-account/verification`, `PUT/DELETE /seller/payout-account`, `PUT/DELETE /seller/vacation`, `GET /me/login-methods`, `PUT /me/password` |

### 14.4 Admin Console

| Màn hình | Quyền | API |
|---|---|---|
| Khung (nav, chuông, badge) | — | `GET /admin/me`, `GET /admin/queues`, `GET /me/notifications`, WS |
| Tổng quan | `VIEW_DASHBOARD` (+`VIEW_FINANCE`) | `GET /admin/queues`, `GET /admin/dashboard/finance`, `GET /admin/dashboard/gmv-chart`, `GET /admin/dashboard/operations`, `GET /admin/dashboard/growing-shops`, `GET /admin/dashboard/export` |
| Duyệt KYC | `REVIEW_KYC` | `GET /admin/kyc-submissions`, `GET /admin/kyc-submissions/{id}`, `POST …/approve|reject|request-supplement|requeue` |
| Trả hàng & Hoàn tiền | `HANDLE_DISPUTE` | `GET /admin/disputes`, `GET /admin/disputes/{id}`, `POST /admin/disputes/{id}/resolve|confirm-return-received|reopen`, `POST /admin/refunds/{id}/sync|retry|mark-transferred|switch-to-transfer`, `POST /admin/escrows/{id}/freeze|unfreeze`; trả trùng / trả trễ: `GET /admin/payment-refunds`, `POST /admin/payment-refunds/{id}/execute|mark-transferred` |
| Hàng thất lạc và đòi hãng | `VIEW_FINANCE` / `HANDLE_DISPUTE` | `GET /admin/carrier-claims`, `GET /admin/carrier-claims/{id}`, `POST …/confirm|dismiss` (`HANDLE_DISPUTE`), `POST …/write-off` (`PROCESS_PAYOUT`) |
| Giao dịch chưa khớp | `VIEW_FINANCE` | `GET /admin/bank-transactions`, `POST /admin/bank-transactions/{id}/rematch` (`PROCESS_PAYOUT`) |
| Tất toán | `VIEW_FINANCE` / `PROCESS_PAYOUT` | `GET /admin/settlements`, `GET /admin/settlements/balances`, `GET /admin/settlements/carrier-payables`, `GET /admin/settlements/{id}`, `POST /admin/settlements`, `POST /admin/settlements/{id}/cancel` |
| Kiểm duyệt đánh giá | `MODERATE_REVIEW` | `GET /admin/review-reports`, `PATCH /admin/reviews/{id}` |
| Xử lý rút tiền | `PROCESS_PAYOUT` | `GET /admin/withdrawals`, `POST …/approve|reject|complete`, `GET …/transfer` |
| Đối soát COD | `PROCESS_PAYOUT` | `GET /admin/cod-remittances`, `GET /admin/cod-remittances/{id}`, `POST …/reconciliation-preview`, `POST …/confirm` |
| Cấu hình hoa hồng | `UPDATE_COMMISSION` | `GET /admin/commission-settings`, `PATCH /admin/commission-settings`, `GET /admin/shop-commissions`, `PATCH /admin/shops/{shop_id}/commission` |
| Sổ cái tài chính | `VIEW_FINANCE` | `GET /admin/ledger-entries`, `GET /admin/ledger-entries/export`, `POST /admin/ledger-reconciliation` |
| Nhật ký hệ thống | `VIEW_AUDIT_LOG` | `GET /admin/audit-logs`, `GET /admin/audit-logs/export` |
| Danh mục toàn sàn | `MANAGE_CATALOG` | `GET/POST/PATCH/DELETE /admin/categories`, `…/attributes`, `GET /admin/products?category_id=`, `POST /admin/products/{id}/lock|unlock`, `GET /admin/category-proposals`, `POST …/approve|reject` |
| Duyệt sản phẩm | `MANAGE_CATALOG` | `GET /admin/product-moderation`, `GET /admin/product-moderation/{id}`, `POST /admin/products/{id}/approve|reject|requeue`, `PUT /admin/products/{id}/assignee`, `GET /admin/moderators`, `PUT /admin/moderators/availability`, `POST /admin/moderators/redistribute`, `GET /admin/product-moderation/ai-settings`, `PUT /admin/product-moderation/ai-settings` (chỉ `ADMIN`) |
| Người dùng | `MANAGE_USER` | `GET /admin/users`, `POST /admin/users/{id}/suspend|reactivate` |
| Voucher sàn | `MANAGE_VOUCHER` | `GET/POST/PUT/PATCH/DELETE /admin/vouchers` |
| Flash Sale | `MANAGE_VOUCHER` | `GET/POST /admin/flash-sales`, `POST …/schedule|end`, `PATCH …/items/{item_id}` |
| Banner trang chủ | `MANAGE_VOUCHER` | `GET/POST/PUT/PATCH/DELETE /admin/banners`, `GET /admin/shops`, `POST /uploads/presigned-urls` |
| Thông báo sàn | `MANAGE_PLATFORM_NOTIFICATION` | `GET/POST/PUT/DELETE /admin/platform-notifications` |
| Phân quyền nhân viên | `MANAGE_RBAC` | `GET /admin/permission-catalog` (web chưa gọi: danh sách 13 quyền có sẵn ở `shared/auth/permissions.ts`), `GET /admin/staff`, `GET /admin/staff/email-check`, `POST /admin/staff/invitations`, `POST …/invitations/resend`, `PUT …/permissions`, `POST …/lock|unlock`, `DELETE /admin/staff/{id}` |
| Tài khoản | — | `GET/PATCH /admin/me`, `PUT /me/password`, `GET /me/sessions`, `DELETE /me/sessions?scope=others` |

---

## 15. Danh mục mã lỗi

Định dạng `GNE-<MIỀN>-<HTTP><STT>` — phần `<HTTP>` luôn trùng mã HTTP trả về (từ v1.3). Cột **Nguồn**: `LLD` = có từ LLD 1.0; `mới` = do API này thêm — **đã bổ sung vào LLD 12.1 và Document_Vi 3.7.1 (TLCN v1.3)**.

| Mã | HTTP | Ý nghĩa | Nguồn |
|---|---|---|---|
| `GNE-VAL-4220` | 422 | Sai định dạng / Bean Validation (chi tiết trong `errors[]`) | LLD |
| `GNE-SEC-4010` | 401 | Access token hết hạn / sai chữ ký; refresh token bị dùng lại | LLD |
| `GNE-SEC-4030` | 403 | Thiếu quyền trên tài nguyên | LLD |
| `GNE-SEC-4031` | 403 | Phân quyền không hợp lệ (cấp `MANAGE_RBAC` cho STAFF) | LLD |
| `GNE-RAT-4290` | 429 | Vượt giới hạn tần suất (`Retry-After`) | LLD |
| `GNE-AUTH-4001` | 400 | OAuth `state` / `nonce` / `id_token` không hợp lệ | mới |
| `GNE-AUTH-4011` | 401 | Sai email / mật khẩu (`remaining_attempts`) | LLD |
| `GNE-AUTH-4012` | 401 | Tài khoản chỉ có Google / Zalo, chưa thiết lập mật khẩu — không tính lần sai (`reason = PASSWORD_NOT_SET`, `provider`) | mới (v1.4 — có trong `ErrorCode.java`) |
| `GNE-AUTH-4031` | 403 | Tài khoản bị đình chỉ (khóa tạm dùng `4230`) | LLD |
| `GNE-AUTH-4032` | 403 | Email phía Google/Zalo chưa xác minh — không liên kết | mới |
| `GNE-AUTH-4033` | 403 | Tài khoản nội bộ STAFF / ADMIN không đăng nhập / liên kết Google, Zalo (câu báo không nói lý do) | mới 2026-11-20 |
| `GNE-AUTH-4091` | 409 | Email đã được đăng ký | LLD |
| `GNE-AUTH-4092` | 409 | Tài khoản Google đã gắn với người dùng khác | mới |
| `GNE-AUTH-4093` | 409 | Không gỡ được cách đăng nhập duy nhất | mới |
| `GNE-AUTH-4094` | 409 | Email mới đã thuộc tài khoản khác | mới |
| `GNE-AUTH-4096` | 409 | Tài khoản không ở trạng thái khóa tạm, không cần mở khóa | mới |
| `GNE-AUTH-4097` | 409 | Không thu hồi được phiên hiện tại bằng `/me/sessions/{id}` (dùng `DELETE /auth/sessions/current`) | mới (v1.3) |
| `GNE-AUTH-4098` | 409 | Liên kết Google ở trang tài khoản: email Google khác email tài khoản Genie (`account_email`) | mới (v1.4 — có trong `ErrorCode.java`) |
| `GNE-AUTH-4095` | 409 | Tài khoản chỉ có Google, cần thiết lập mật khẩu trước khi đổi email | mới |
| `GNE-AUTH-4101` | 410 | OTP quá hạn 5 phút | LLD |
| `GNE-AUTH-4102` | 410 | `reset_token` hết hạn | mới |
| `GNE-AUTH-4103` | 410 | Lời mời nhân viên hết hạn | mới |
| `GNE-AUTH-4221` | 422 | Sai OTP lần thứ 5, challenge bị hủy | LLD |
| `GNE-AUTH-4222` | 422 | Sai OTP (`remaining_attempts`) | mới |
| `GNE-AUTH-4223` | 422 | Mật khẩu mới trùng mật khẩu hiện tại / gần nhất | mới |
| `GNE-AUTH-4224` | 422 | Email mới trùng email hiện tại | mới |
| `GNE-AUTH-4230` | 423 | Khóa đăng nhập 15 phút (`locked_until`, `locked_by`) | LLD |
| `GNE-USR-4091` | 409 | Còn đơn đang xử lý hoặc shop còn tiền, chưa xóa được tài khoản (`active_order_codes`, `wallet_balance`, `escrow_held`) | mới |
| `GNE-USR-4092` | 409 | Không xóa được địa chỉ mặc định | mới |
| `GNE-USR-4093` | 409 | Địa chỉ đã có trong sổ (`existing_address_id`) | mới |
| `GNE-CAT-4041` | 404 | Danh mục không tồn tại / đã ẩn | mới |
| `GNE-CAT-4042` | 404 | Sản phẩm không còn bán | mới |
| `GNE-CAT-4091` | 409 | Trùng slug (toàn sàn) / tên cùng cha (`details.field`, `existing_category`) | mới |
| `GNE-CAT-4092` | 409 | Danh mục còn danh mục con / sản phẩm / đang được dùng (`details.reason`) | mới |
| `GNE-CAT-4093` | 409 | Sản phẩm đang bị sàn khóa | mới |
| `GNE-CAT-4094` | 409 | Sản phẩm còn đơn đang xử lý | mới |
| `GNE-CAT-4095` | 409 | Trùng mã thuộc tính trong cùng nhánh ngành (`details.category_id`, `category_name`) | mới (v1.3) |
| `GNE-CAT-4096` | 409 | Sản phẩm đang chờ duyệt — chỉ xem, không sửa | mới (plan C1, 2026-11-26) |
| `GNE-CAT-4097` | 409 | Trạng thái sản phẩm / đề xuất không cho thao tác này | mới (plan C1) |
| `GNE-CAT-4221` | 422 | Đã có 5 đề xuất danh mục đang chờ | mới |
| `GNE-CAT-4222` | 422 | Ngành bắt buộc giấy tờ chứng thực | mới |
| `GNE-CAT-4223` | 422 | Thiếu thông số bắt buộc của ngành (`missing_specs`) | mới |
| `GNE-CAT-4224` | 422 | Gửi duyệt sản phẩm khi shop chưa cấu hình kho lấy hàng | mới (plan C1) |
| `GNE-INV-4090` | 409 | Hết tồn kho lúc giữ chỗ | LLD |
| `GNE-INV-4091` | 409 | Hết suất Flash Sale | LLD |
| `GNE-INV-4093` | 409 | Giữ chỗ đã hết hạn 15 phút | LLD |
| `GNE-INV-4094` | 409 | Số lượng vượt tồn khả dụng trong giỏ (`stock`) | mới |
| `GNE-ORD-4092` | 409 | Đơn đã qua bước được hủy | LLD |
| `GNE-ORD-4093` | 409 | Shop tạm nghỉ / đã từ chối đơn | LLD |
| `GNE-ORD-4094` | 409 | Mua sản phẩm của chính shop mình | LLD |
| `GNE-ORD-4095` | 409 | Đơn chưa giao, chưa xác nhận nhận hàng được | mới |
| `GNE-ORD-4031` | 403 | Tài khoản nội bộ (`STAFF` / `ADMIN`) dùng giỏ hàng / đặt hàng | mới (v1.6) |
| `GNE-ORD-4041` | 404 | Đơn không tồn tại hoặc không thuộc người gọi (shop bán / người mua) | mới (v1.3; người mua v1.12) |
| `GNE-PAY-4021` | 402 | Cổng thanh toán từ chối giao dịch | LLD |
| `GNE-PAY-4092` | 409 | IPN / webhook trùng (trả 200 cho cổng) | LLD |
| `GNE-PAY-4093` | 409 | Ký quỹ đã giải ngân / hoàn, không phong tỏa được | mới |
| `GNE-PAY-4094` | 409 | Phiên không còn chờ thanh toán (đã hoàn tất / hết hạn) — thanh toán lại / đổi phương thức | mới (v1.11) |
| `GNE-PAY-4095` | 409 | Đơn có lệnh hoàn đang chạy, không phong tỏa ký quỹ được (policy 9.3) | mới (sổ cái L01) |
| `GNE-PAY-4096` | 409 | Giao dịch ngân hàng đã dùng cho phiếu tất toán khác | mới (sổ cái L06) |
| `GNE-PAY-4097` | 409 | Phiếu tất toán không ở bước cho phép thao tác này (hủy phiếu đã ghi sổ / đã hủy) | mới (sổ cái L06) |
| `GNE-PAY-4222` | 422 | Số tất toán vượt số dư của tài khoản | mới (sổ cái L06) |
| `GNE-LOG-4093` | 409 | Khoản đòi hãng không ở bước cho phép thao tác này | mới (sổ cái L03) |
| `GNE-PAY-4041` | 404 | Phiên thanh toán không tồn tại hoặc không thuộc người gọi | mới (v1.11) |
| `GNE-VCH-4041` | 404 | Mã voucher không tồn tại / đã hết hạn | mới |
| `GNE-VCH-4091` | 409 | Voucher đã được lưu | mới |
| `GNE-VCH-4092` | 409 | Trùng mã voucher | mới |
| `GNE-VCH-4093` | 409 | Voucher đã có lượt dùng, không xóa được | mới |
| `GNE-VCH-4094` | 409 | Không sửa / xóa được ở trạng thái hiện tại (`details.locked_fields`) | mới (v1.10) |
| `GNE-PAY-4221` | 422 | Tổng khách trả dưới mức tối thiểu của phương thức (`details.method, amount, min_amount`) | mới (v1.20) |
| `GNE-VCH-4221` | 422 | Voucher không áp dụng được (hết hạn, chưa đạt tối thiểu, vượt 85%…) | LLD |
| `GNE-PRO-4091` | 409 | Đã điểm danh hôm nay | mới |
| `GNE-PRO-4092` | 409 | Đổi Điểm lấy voucher đang có trong Kho Voucher (còn lượt dùng) hoặc đã dùng hết lượt / người (`details.reason = "USAGE_LIMIT_REACHED"`) | mới |
| `GNE-PRO-4221` | 422 | Giá Flash không thấp hơn ≥ 15% / số suất không hợp lệ | mới |
| `GNE-PRO-4222` | 422 | Không đủ Điểm | mới |
| `GNE-PRO-4223` | 422 | Quá số sản phẩm tối đa / quá hạn đăng ký Flash Sale | mới |
| `GNE-PRO-4224` | 422 | Lên lịch Flash Sale khi chưa có sản phẩm được duyệt | mới |
| `GNE-PRO-4093` | 409 | Đã giữ / mua suất Flash Sale của sản phẩm này trong chiến dịch (1 suất / người) | mới (v1.13) |
| `GNE-PRO-4094` | 409 | Khung giờ Flash Sale trùng chiến dịch sàn khác chưa kết thúc | mới (v1.13) |
| `GNE-PRO-4095` | 409 | Chiến dịch Flash Sale không ở trạng thái cho phép (`details.status`) | mới (v1.13) |
| `GNE-PRO-4225` | 422 | Số dư Điểm lệch băm — tạm khóa dùng Điểm khi đặt hàng | mới (v1.13) |
| `GNE-SUP-4041` | 404 | Không tìm thấy yêu cầu trả hàng (hoặc không phải của người gọi) | mới (v1.14) |
| `GNE-SUP-4091` | 409 | Đã yêu cầu bổ sung bằng chứng một lần | mới |
| `GNE-SUP-4092` | 409 | Quá hạn 7 ngày / đơn đã có yêu cầu trả hàng đang mở | mới |
| `GNE-SUP-4093` | 409 | Yêu cầu trả hàng không ở bước cho phép thao tác (kể cả mở lại phán quyết DENY / đã hoàn) | mới (v1.14) |
| `GNE-SUP-4094` | 409 | Không hỏi được VNPay là tiền đã hoàn hay chưa; nhân viên tự kiểm trên cổng rồi gửi `gateway_check` | mới (v1.24) |
| `GNE-SUP-4221` | 422 | Thiếu ảnh hoặc video bằng chứng | mới |
| `GNE-SUP-4222` | 422 | Số lượng / số tiền trả vượt phần đã mua / đã hoàn | mới (v1.14) |
| `GNE-SOC-4031` | 403 | Thẻ đơn / sản phẩm không thuộc hội thoại | mới |
| `GNE-SOC-4091` | 409 | Đã đánh giá dòng hàng này | mới |
| `GNE-SOC-4092` | 409 | Khách chưa xác nhận đã nhận hàng, hoặc đơn đang trả hàng / đã hủy: chưa đánh giá được | mới |
| `GNE-SOC-4093` | 409 | Đã báo cáo đánh giá này | mới |
| `GNE-SOC-4094` | 409 | Shop đã phản hồi đánh giá | mới |
| `GNE-SOC-4095` | 409 | Theo dõi shop của chính mình | mới |
| `GNE-SOC-4096` | 409 | Nhắn tin với shop của chính mình | mới (v1.9) |
| `GNE-SOC-4221` | 422 | Phản hồi chứa số điện thoại | mới |
| `GNE-VND-4031` | 403 | Shop chưa `VERIFIED` (cổng KYC) | mới |
| `GNE-VND-4041` | 404 | Gian hàng không tồn tại, chưa duyệt KYC hoặc đã ngừng hoạt động (trang shop công khai 5.11) | mới (v1.5) |
| `GNE-VND-4091` | 409 | Đổi tên shop quá 1 lần / 30 ngày | mới |
| `GNE-VND-4092` | 409 | Còn đơn chưa bàn giao, chưa bật chế độ nghỉ được | mới |
| `GNE-VND-4093` | 409 | Tài khoản đã có shop | mới |
| `GNE-VND-4094` | 409 | Tên shop đã được dùng | mới |
| `GNE-VND-4095` | 409 | Hồ sơ KYC đang được xử lý / đã duyệt | mới |
| `GNE-VND-4096` | 409 | Đã gửi yêu cầu nhân viên xem xét hồ sơ KYC | mới (v1.3) |
| `GNE-VND-4221` | 422 | Phải bật ít nhất 1 hãng vận chuyển | mới |
| `GNE-VND-4222` | 422 | Bật tự trả lời mà không có nội dung | mới |
| `GNE-VND-4223` | 422 | Hồ sơ KYC thiếu giấy tờ (`missing`) | mới |
| `GNE-VND-4224` | 422 | Ngày mở lại của chế độ nghỉ phải trong 30 ngày tới | mới (v1.3) |
| `GNE-WAL-4001` | 400 | Số dư khả dụng không đủ | LLD |
| `GNE-WAL-4221` | 422 | Dưới mức rút tối thiểu 100.000₫ | mới |
| `GNE-WAL-4032` | 403 | Tài khoản nhận tiền chưa xác minh chính chủ | LLD |
| `GNE-WAL-4222` | 422 | Tên chủ tài khoản không khớp CCCD | mới |
| `GNE-WAL-4092` | 409 | Duyệt chi cho shop chưa `VERIFIED` | mới |
| `GNE-WAL-4091` | 409 | Còn lệnh rút đang chờ, chưa xóa tài khoản nhận tiền | mới |
| `GNE-WAL-4041` | 404 | Không tìm thấy lệnh rút tiền | mới (v1.18) |
| `GNE-WAL-4093` | 409 | Shop đang có lệnh rút chờ xử lý (1 lệnh mở / ví) | mới (v1.18) |
| `GNE-WAL-4094` | 409 | Lệnh rút không ở bước cho phép thao tác | mới (v1.18) |
| `GNE-WAL-4095` | 409 | Ví đang khóa để kiểm tra (hash số dư lệch) | mới (v1.18) |
| `GNE-LOG-4091` | 409 | Đơn đã có vận đơn | mới |
| `GNE-LOG-4092` | 409 | Không có hãng vận chuyển phù hợp (hãng chưa bật / không phục vụ tuyến) | mới |
| `GNE-LOG-4221` | 422 | Bảng kê COD không cân | mới |
| `GNE-LOG-5021` | 502 | Hãng vận chuyển lỗi khi tạo vận đơn | mới |
| `GNE-LOG-5022` | 502 | GHN lỗi khi đồng bộ kho lấy hàng | mới |
| `GNE-CMP-4041` | 404 | Chiến dịch không tồn tại, chưa bắt đầu hoặc đã kết thúc (5.18) | mới |
| `GNE-BNR-4091` | 409 | Xóa banner đang hiển thị / đã lên lịch | mới |
| `GNE-BNR-4221` | 422 | Vị trí banner đã đủ 8 banner đang hiển thị | mới |
| `GNE-BNR-4222` | 422 | Liên kết banner ngoài miền sàn | mới |
| `GNE-NOT-4091` | 409 | Thông báo sàn đã phát, không sửa được | mới |
| `GNE-NOT-4221` | 422 | Danh sách người nhận rỗng hoặc có email không tồn tại (`unknown_emails`) | mới (v1.3) |
| `GNE-ADM-4091` | 409 | Email nhân viên đã được dùng | mới |
| `GNE-ADM-4092` | 409 | Không thao tác (xóa / khóa / sửa quyền) trên chính mình hoặc Admin cuối cùng | mới (v1.3; mở rộng v1.6) |
| `GNE-ADM-4093` | 409 | Gửi lại lời mời cho nhân viên đã kích hoạt | mới (v1.6) |
| `GNE-ADM-4221` | 422 | Email nhân viên không thuộc tên miền được phép (`STAFF_EMAIL_DOMAINS`) | mới (sửa v1.6) |
| `GNE-SYS-4040` | 404 | Không tìm thấy tài nguyên (đường dẫn / id không tồn tại hoặc không thuộc người gọi) | mới (v1.4 — `ErrorCode.java`) |
| `GNE-SYS-4050` | 405 | Phương thức HTTP không được hỗ trợ | mới (v1.4) |
| `GNE-SYS-5000` | 500 | Lỗi hệ thống không lường trước (không lộ stack trace; có `request_id`) | mới (v1.4) |
| `GNE-SYS-5030` | 503 | Không kiểm được Idempotency-Key / Redis không phản hồi (OTP, đăng ký tạm, `state` OAuth) / dịch vụ ngoài chưa cấu hình | LLD |
| `GNE-DB-5002` | 500 | Deadlock giao dịch tài chính (đã tự thử lại) | LLD |
| `GNE-MINIO-5003` | 500 | Presigned URL hết hạn khi tải tệp (kho tệp nay là Silo — giữ tên mã) | LLD |

---

## 16. Enum & mã lý do

### 16.1 Enum dùng trong API (đúng Phụ lục A ENTITY.md)

| Enum | Giá trị |
|---|---|
| `UserRole` | `CUSTOMER, VENDOR, STAFF, ADMIN` |
| `AccountStatus` | `UNVERIFIED, ACTIVE, LOCKED, SUSPENDED, ANONYMIZED, DELETED` |
| `Gender` | `MALE, FEMALE, OTHER, PREFER_NOT_TO_SAY` |
| `BusinessType` | `INDIVIDUAL, HOUSEHOLD, BUSINESS` |
| `KycStatus` | `NOT_SUBMITTED, PENDING, AI_PROCESSING, MANUAL_REVIEW, VERIFIED, REJECTED, SUPPLEMENT_REQUESTED` |
| `ProductStatus` | `DRAFT, PENDING_APPROVAL, PUBLISHED, HIDDEN, REJECTED, FLAGGED, DELETED` |
| `ProductCondition` | `NEW, USED, REFURBISHED` |
| `ShippingPayer` | `BUYER, SELLER` |
| `AttributeDataType` | `TEXT, NUMBER, BOOLEAN, ENUM, MULTI_ENUM, DATE` |
| `ModerationDecision` | `APPROVE, REJECT, NEED_REVIEW` |
| `OrderStatus` (20) | `PENDING_PAYMENT, PAID, CONFIRMED, PREPARING, READY_FOR_PICKUP, DELIVERING, DELIVERED, DELIVERY_FAILED, RETURNING, RETURNED_AWAITING_ACTION, RETURNED_TO_VENDOR, COMPLETED, RETURN_REQUESTED, RETURN_APPROVED, RETURN_REJECTED, PARTIALLY_REFUNDED, REFUNDED, CANCELLED, CANCELLED_BY_VENDOR, AUTO_CANCELLED` |
| `SessionStatus` | `INITIATED, PAYMENT_PENDING, COMPLETED, FAILED, EXPIRED` |
| `PaymentMethod` | `VNPAY, VIETQR, COD` |
| `PaymentRefundStatus` | `PENDING, SUCCESS, FAILED` |
| `CarrierType` | `GHN, GHTK, VIETTEL_POST, JNT_EXPRESS, GENIE_EXPRESS` |
| `ShipmentTrackingStatus` | `AWAITING_PICKUP, PICKED_UP, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED, FAILED, RETURNING, RETURNED, LOST` |
| `RefundRequestType` | `RETURN_AND_REFUND, REFUND_ONLY` |
| `RefundResolution` | `APPROVE_WITH_RETURN, APPROVE_REFUND_ONLY` |
| `RefundStatus` | `REQUESTED, AWAITING_EVIDENCE, SHOP_REJECTED, DISPUTED, AWAITING_RETURN_SHIPMENT, RETURN_FAILED, APPROVED, REJECTED, REFUNDED` |
| `VoucherType` | `SHOP, PLATFORM, FREESHIP` |
| `DiscountType` | `PERCENTAGE, FIXED_AMOUNT, FREESHIP` (`FREESHIP` chỉ voucher sàn) |
| `VoucherScope` | `ALL, CATEGORY, PRODUCT` |
| `FundingParty` | `PLATFORM, VENDOR, CO_SPONSOR` (`CO_SPONSOR` không dùng nữa, chỉ còn ở voucher cũ) |
| `FlashSaleStatus` | `DRAFT, SCHEDULED, ACTIVE, ENDED` |
| `CoinTransactionType` | `CHECK_IN, ORDER_CASHBACK, REVIEW_BONUS, USED_AT_CHECKOUT, ORDER_REFUND, VOUCHER_REDEEM, EXPIRED` |
| `MessageType` | `TEXT, IMAGE, PRODUCT_CARD, ORDER_CARD` |
| `ReviewReportReason` | `SPAM, OFFENSIVE, FAKE_PURCHASE` |
| `TrafficSource` | `SEARCH, HOME_FEED, PROMOTION, SHOP_PAGE, EXTERNAL_LINK` |
| `BannerPosition` | `HOME_TOP_CAROUSEL, HOME_TOP_SIDE, HOME_MIDDLE, CATEGORY_TOP, FLASH_SALE_TOP, POPUP` |
| `PlatformNotificationTarget` | `ALL, CUSTOMER, VENDOR, SPECIFIC_USERS` |
| `NotificationType` | `ORDER_STATUS_CHANGED, KYC_APPROVED, KYC_REJECTED, PAYMENT_SUCCESS, PAYMENT_FAILED, ESCROW_RELEASED, WALLET_CREDITED, SYSTEM_ALERT, REFUND_PROCESSED, NEW_PLATFORM_VOUCHER, NEW_VENDOR_VOUCHER, NEW_ORDER_FOR_VENDOR, FLASH_SALE_REMINDER, NEW_DEVICE_LOGIN, PRODUCT_APPROVED, PRODUCT_REJECTED` (+ `PLATFORM_ANNOUNCEMENT` cho dòng từ `platform_notifications`) |
| `WithdrawalStatus` | `PENDING, APPROVED, PROCESSING, COMPLETED, REJECTED` |
| `FinancialEventType` | `ESCROW_IN, COMMISSION, PLATFORM_VOUCHER, FREESHIP_COST, COIN_COST, ESCROW_RELEASE, PAYOUT_ACCRUE, PAYOUT_SETTLE, REFUND, GATEWAY_FEE` |
| `AuditAction` | `LOGIN_SUCCESS, LOGIN_FAILED, ACCOUNT_LOCKED, ACCOUNT_SUSPENDED, ACCOUNT_REACTIVATED, KYC_SUBMITTED, KYC_APPROVED, KYC_REJECTED, ORDER_STATUS_CHANGED, ESCROW_RELEASED, PAYOUT_APPROVED, PAYOUT_REJECTED, REFUND_PROCESSED, REVIEW_HIDDEN, COMMISSION_UPDATED, PERMISSION_GRANTED, PERMISSION_REVOKED, RBAC_ROLE_CHANGED, STAFF_INVITED, PII_ANONYMIZED, ACCESS_DENIED, PRODUCT_MODERATED, CATEGORY_CREATED, CATEGORY_UPDATED, CATEGORY_ACTIVATED, CATEGORY_DEACTIVATED, CATEGORY_DELETED, CATEGORY_ATTRIBUTE_CHANGED, CATEGORY_PROPOSAL_REVIEWED, WITHDRAWAL_REQUESTED` (đủ danh sách: ENTITY Phụ lục A) |
| `StaffPermission` (13) | `VIEW_DASHBOARD, REVIEW_KYC, MANAGE_CATALOG, MODERATE_REVIEW, HANDLE_DISPUTE, PROCESS_PAYOUT, UPDATE_COMMISSION, VIEW_FINANCE, MANAGE_VOUCHER, MANAGE_PLATFORM_NOTIFICATION, VIEW_AUDIT_LOG, MANAGE_USER, MANAGE_RBAC` |
| `StaffTitle` | `MODERATOR, CS_SPECIALIST, FINANCE_OFFICER` (+ `CUSTOM` ở API khi quyền đã chỉnh khác bộ mặc định) |

### 16.2 Enum chỉ có ở API (gom / hiển thị, không lưu DB)

| Enum | Giá trị | Dùng ở |
|---|---|---|
| `OtpPurpose` | `REGISTER, LOGIN, PASSWORD_RESET, PASSWORD_CHANGE, ACCOUNT_DELETION, WITHDRAWAL, PAYOUT_ACCOUNT_UPDATE, PAYOUT_ACCOUNT_DELETE, SHOP_REGISTRATION, EMAIL_CHANGE, ACCOUNT_UNLOCK, OAUTH_SIGNUP, STAFF_ACTIVATION` | 0.7, 2.11 |
| `StaffStatus` | `ACTIVE, LOCKED, PENDING_ACTIVATION, INVITATION_EXPIRED` — ánh xạ từ `users.status` + khóa Redis lời mời (11.18) | 11.18 |
| `CustomerOrderAction` | `PAY, CANCEL, TRACK, CHAT, CONFIRM_RECEIPT, REQUEST_RETURN, VIEW_RETURN, REVIEW, BUY_AGAIN, REFUND_RETURNED` | 7.1, 7.2 |
| `VendorOrderAction` | `CONFIRM, REJECT, PREPARE, HAND_OVER, PRINT_LABEL` | 10.3 |
| `VendorScope` | `ALL, SELECTED, EXCLUDED` — phạm vi shop của Freeship Voucher | 11.14 |
| `AtFaultParty` | `VENDOR, CARRIER` — bên chịu ship khi trả hàng | 10.4, 11.4 |
| `VoucherState` | `AVAILABLE, UPCOMING, USED, EXPIRED` | `$Voucher` |
| `ManagedVoucherStatus` | `ACTIVE, SCHEDULED, ENDED, DISABLED` | 10.7, 11.14 |
| `BannerState` | `LIVE, SCHEDULED, ENDED, OFF` | 11.16 |
| `WalletEntryState` | `HELD, AVAILABLE, PAYOUT_PENDING, PAYOUT_DONE, REFUNDED` | 10.10 |
| `DisputeOutcome` | `REFUND_NOW, RETURN_THEN_REFUND, DENY, CARRIER_FAULT` | 11.4 |
| `KycDocumentType` | `ID_FRONT, ID_BACK, BUSINESS_LICENSE, BUSINESS_REGISTRATION, SELFIE, TAX_NOTICE` | 10.12, 11.3 |
| `RiskLevel` | `LOW, MEDIUM, HIGH` | 11.3 |
| `NotificationCategory` | `ORDER, PROMOTION, SYSTEM, CHAT` | 3.12 |
| `AuditCategory` | `AUTH, KYC, FINANCE, MODERATION, SECURITY, CONFIG` — ánh xạ từ `AuditAction`: **AUTH** = `LOGIN_SUCCESS, LOGIN_FAILED, PASSWORD_CHANGED, PASSWORD_RESET, EMAIL_CHANGED, OAUTH_LINKED, OAUTH_UNLINKED, SESSION_REVOKED, ACCOUNT_DELETION_REQUESTED, ACCOUNT_DELETION_CANCELLED` · **KYC** = `KYC_SUBMITTED, KYC_APPROVED, KYC_REJECTED, KYC_SUPPLEMENT_REQUESTED, KYC_REQUEUED, KYC_DOCUMENT_VIEWED` · **FINANCE** = `ESCROW_RELEASED, PAYOUT_APPROVED, PAYOUT_REJECTED, REFUND_PROCESSED, ORDER_STATUS_CHANGED, PAYOUT_ACCOUNT_CHANGED, WITHDRAWAL_REQUESTED` · **MODERATION** = `REVIEW_HIDDEN, PRODUCT_MODERATED` · **SECURITY** = `ACCOUNT_LOCKED, ACCOUNT_SUSPENDED, ACCOUNT_REACTIVATED, ACCESS_DENIED, PII_ANONYMIZED` · **CONFIG** = `COMMISSION_UPDATED, PERMISSION_GRANTED, PERMISSION_REVOKED, RBAC_ROLE_CHANGED, STAFF_INVITED, BANNER_CREATED, BANNER_UPDATED, BANNER_ACTIVATED, BANNER_DEACTIVATED, BANNER_DELETED, CATEGORY_*` (+ `BANNER_CHANGED` chỉ còn ở bản ghi cũ, trước V24) | 11.10 |

### 16.3 Ánh xạ trạng thái đơn → tab

| Tab khách (`status_group`) | `OrderStatus` |
|---|---|
| `TO_PAY` — Chờ thanh toán | `PENDING_PAYMENT` |
| `SHIPPING` — Vận chuyển | `PAID` (chưa giao), `CONFIRMED`, `PREPARING`, `READY_FOR_PICKUP`, `DELIVERING`, `DELIVERY_FAILED` |
| `TO_RECEIVE` — Chờ giao hàng | `DELIVERED`; `PAID` của đơn COD đã giao (`delivered_at ≠ null`) |
| `COMPLETED` — Hoàn thành | `COMPLETED` |
| `RETURN` — Trả hàng / Hoàn tiền | `RETURN_REQUESTED, RETURN_APPROVED, RETURN_REJECTED, RETURNING, RETURNED_AWAITING_ACTION, RETURNED_TO_VENDOR, PARTIALLY_REFUNDED, REFUNDED` |
| `CANCELLED` — Đã huỷ | `CANCELLED, CANCELLED_BY_VENDOR, AUTO_CANCELLED` |

| Tab shop (`tab`) | `OrderStatus` |
|---|---|
| `NEW` — Mới | `PENDING_PAYMENT` của đơn COD; `PAID` của đơn online chưa xác nhận |
| `TO_PREPARE` — Chờ chuẩn bị | `CONFIRMED, PREPARING` |
| `DELIVERING` — Đang giao | `READY_FOR_PICKUP, DELIVERING, DELIVERY_FAILED, RETURNING` |
| `DELIVERED` — Đã giao | `DELIVERED, COMPLETED`; `PAID` của đơn COD đã giao |
| `CANCELLED` — Đã hủy | `CANCELLED, CANCELLED_BY_VENDOR, AUTO_CANCELLED` |
| `RETURNS` — Hoàn hàng | `RETURNED_AWAITING_ACTION` (`status = RETURN_PENDING`), `RETURNED_TO_VENDOR`, các trạng thái trả hàng / hoàn tiền |
| Trả hàng | dùng `GET /seller/refund-requests` |

### 16.4 Mã lý do (client dịch theo ngôn ngữ)

| Nhóm | Mã → nhãn tiếng Việt trên giao diện |
|---|---|
| Hủy đơn (khách) | `CHANGE_OF_MIND` Đổi ý · `CHANGE_ADDRESS` Muốn đổi địa chỉ · `CHANGE_VARIANT` Muốn đổi sản phẩm / phân loại · `FOUND_BETTER_PRICE` Tìm được giá tốt hơn · `OTHER` Lý do khác |
| Từ chối đơn (shop) | `OUT_OF_STOCK` Hết hàng thực tế · `WRONG_PRICE` Sai giá niêm yết · `CANNOT_DELIVER_AREA` Không giao tới khu vực · `OTHER` |
| Hủy đơn (hệ thống) | `PAYMENT_TIMEOUT` Quá hạn thanh toán · `HANDOVER_TIMEOUT` Shop không giao hàng đúng hạn · `CARRIER_LOST` Hàng thất lạc |
| Trả hàng | `DAMAGED_IN_TRANSIT` Bể vỡ do vận chuyển · `WRONG_SIZE_COLOR` Sai kích thước/màu · `COUNTERFEIT` Hàng giả/nhái · `MISSING_ACCESSORIES` Thiếu phụ kiện · `NOT_RECEIVED` Không nhận được hàng · `NOT_AS_DESCRIBED` Không đúng mô tả · `DEFECTIVE` Sản phẩm lỗi. Chỉ hệ thống dùng, khách không chọn được: `ORDER_CANCELLED` Đơn đã hủy sau khi thanh toán · `DELIVERY_FAILED_RETURNED` Giao không thành công · `CARRIER_LOST` Hàng thất lạc |
| Từ chối KYC | `BLURRY_DOCUMENT` Ảnh mờ · `INFO_MISMATCH` Thông tin không khớp · `EXPIRED_DOCUMENT` Giấy tờ hết hạn · `SUSPECTED_FORGERY` Nghi giả mạo · `MISSING_LICENSE` Thiếu GPKD · `OTHER` |
| Từ chối / khóa sản phẩm | `MISSING_SAFETY_CERT` Thiếu chứng nhận an toàn · `POLICY_VIOLATION` Vi phạm chính sách · `BAD_IMAGE` Ảnh không đạt · `MISLEADING_DESCRIPTION` Mô tả sai · `UNREASONABLE_PRICE` Giá bất hợp lý · `PROHIBITED_ITEM` Hàng cấm · `OTHER` Khác (bắt buộc ghi chú — 2026-11-26) |
| Từ chối rút tiền | `ACCOUNT_MISMATCH` Tài khoản không khớp hồ sơ · `OPEN_DISPUTE` Có khiếu nại đang mở · `SUSPICIOUS` Giao dịch bất thường · `OTHER` |
| Đình chỉ người dùng | `COUNTERFEIT_SELLER` Bán hàng giả · `ABNORMAL_RETURNS` Hoàn hàng bất thường · `REVIEW_SPAM` Spam đánh giá · `FRAUD` Lừa đảo · `OTHER` |

---

## 17. Chênh lệch với ENTITY/LLD & quyết định thiết kế

### 17.1 Trường màn hình cần mà ENTITY.md v1.2 chưa có — **đã bổ sung ở ENTITY.md v1.3** (cả 10 file `java-code/`, GIAI_NGHIA_ENTITY.md, LLD mục 5; migration: đã nằm sẵn trong `V1…V12` của repo — viết 1-1 từ ENTITY.md v1.3)

| Màn hình cần | Entity | Đã thêm |
|---|---|---|
| Mô tả ở đầu trang danh mục | `Category` | `Category.description` (NULLABLE, ≤ 500) |
| Nhãn địa chỉ "Nhà riêng / Văn phòng" | `Address` | `Address.label` + enum `AddressLabel` |
| "Đánh giá ẩn tên" | `ProductReview` | `ProductReview.isAnonymous` |
| Duyệt / từ chối từng sản phẩm Flash Sale | `FlashSaleItem` | `FlashSaleItem.status` + enum `FlashSaleItemStatus` |
| Hẹn giờ phát thông báo sàn (LLD đã có cron "Phát thông báo hẹn giờ") | `PlatformNotification` | `PlatformNotification.sendAt`, `recipientUserIdsJson` |
| Thẻ đơn hàng trong chat | `Message` | `Message.orderId` (+ quan hệ #101 `Message → Order`) |
| Phiên đối soát COD | (chưa có) | Entity `CodRemittance` — bảng `cod_remittances` (ENTITY.md mục 6.8) + enum `CodRemittanceStatus` |
| Huy hiệu "Shop Yêu Thích", "Shop đã xác minh" nổi bật ở trang chủ | `VendorProfile` | `VendorProfile.isFavorite` (sàn gắn); "Shop đã xác minh" ở trang chủ tính từ `ratingAvg` + `isMall` |
| Voucher nổi bật ở trang chủ | `Voucher` | Dùng `priority` sẵn có (không thêm trường) |

### 17.2 Điểm API khác LLD 1.0 mục 8.5 — có chủ đích (**LLD 1.1 mục 8.5, Document_Vi, implement.md Phần 17, sơ đồ tuần tự, Usecase.md đã đổi theo**)

| LLD | API này | Lý do |
|---|---|---|
| `POST /auth/login`, `/auth/refresh`, `/auth/logout` | `POST /auth/sessions`, `POST /auth/sessions/refresh`, `DELETE /auth/sessions/current` | Phiên đăng nhập là tài nguyên; khớp `GET/DELETE /me/sessions` của màn Thiết bị |
| `POST /auth/register` + `/register/verify` | `POST /auth/registrations` + `POST /auth/otp-challenges/{id}/verify` | Một cơ chế OTP chung cho đăng ký / đăng nhập OTP / quên mật khẩu (màn OTP dùng chung) |
| OTP gửi kèm từng API (đổi mật khẩu, rút tiền…) | `POST /me/otp-challenges` + header `X-OTP-Challenge-Id`, `X-OTP-Code` | Một luật step-up cho mọi thao tác nhạy cảm, dùng được cả với `DELETE` |
| `POST /storage/upload` + `POST /…/media/confirm` | `POST /uploads/presigned-urls` + `object_key` trong request nghiệp vụ | Bỏ bước confirm riêng, bớt 1 round-trip |
| `GET /public/search` | `GET /public/products?q=` | Tìm kiếm và lọc danh mục / shop là cùng một tài nguyên với bộ lọc khác nhau |
| `POST /shops/{vendorId}/follow`, `POST /me/wishlist` | `PUT/DELETE /me/following/{shop_id}`, `PUT/DELETE /me/wishlist/{product_id}` | `PUT` idempotent — bấm tim 2 lần không lỗi |
| `POST /checkout` | `POST /me/checkout-sessions` | Tài nguyên là phiên thanh toán (CheckoutSession) |
| `POST /admin/kyc/{id}/{approve,reject,supplement}` | `/admin/kyc-submissions/{id}/approve|reject|request-supplement|requeue` | Thêm "Đưa lại vào hàng chờ" mà màn hình có |
| `GET /admin/dashboard` | 4 endpoint `dashboard/finance|gmv-chart|operations|growing-shops` | Mỗi khối có bộ lọc riêng (kỳ báo cáo, khoảng biểu đồ, ngành + phân trang) và quyền riêng (`VIEW_FINANCE`) |
| `POST /admin/cod/reconcile` (CSV) | `cod-remittances/{id}/reconciliation-preview` + `/confirm` | Màn hình xem trước kết quả đối chiếu rồi mới xác nhận |

### 17.3 Quyết định thiết kế khác

1. **Mã đơn trên trang Thanh toán:** server chỉ cấp mã khi tạo phiên (6.10) → trang Thanh toán hiện "Đơn 1/2" (đã sửa `storefront/Checkout.jsx`); mã thật hiện ở trang kết quả.
2. **Sổ giao dịch ví của shop** (10.10) là *bản chiếu hợp nhất* từ `escrow_ledgers` (dòng `SALE` đang giữ) và `wallet_transactions` (`RELEASE`, `PAYOUT`, `REFUND`) — `WalletTransactionType` không có `SALE` vì tiền chưa vào ví.
3. **Thông báo** gộp 3 bảng (`notifications`, `platform_notifications` + `user_platform_notification_reads`, `admin_notifications`) vào một luồng `GET /me/notifications`, phân biệt bằng tiền tố `id`.
4. **Đếm giỏ, thông báo, chat** trả trong `GET /me` một lần, sau đó chỉ cập nhật qua WebSocket — không poll.
5. **Sản phẩm `FLAGGED`** hiện là "Chờ duyệt" với shop (10.5); chỉ Admin thấy kết quả Gemini.
6. **Giá Flash Sale** gắn theo `product_id` (đúng `FlashSaleItem.productId`); ô chọn trên giao diện đã đổi thành "Sản phẩm".
7. **Tài khoản nhận tiền khi rút**: giao diện TLCN cũ cho nhập lại tài khoản mỗi lần rút; API dùng tài khoản đã xác minh ở Cài đặt (UC-VND-07) — đúng màn Ví hiện tại.
8. **Trang chính sách & trang chiến dịch** là nội dung tĩnh ở frontend, không có API.

### 17.4 Chốt khi dựng hợp đồng Swagger (v1.3)

Khi sinh OpenAPI (`genie-api-spec`) từ tài liệu này, các chỗ còn hở được chốt như sau — tài liệu và Swagger UI giờ trùng nhau:

| Chỗ | Chốt |
|---|---|
| 3 mã ví lệch định dạng | `GNE-WAL-4002` → `GNE-WAL-4221`, `GNE-WAL-4033` → `GNE-WAL-4222`, `GNE-WAL-4034` → `GNE-WAL-4092` (đã đổi cả LLD 12.1, Document_Vi 3.7.1) |
| Lỗi chưa có mã | Thêm `GNE-AUTH-4097` (3.6), `GNE-ORD-4041` (10.3), `GNE-VND-4224` (10.11), `GNE-VND-4096` (10.12), `GNE-CAT-4095` (11.11), `GNE-NOT-4221` (11.17), `GNE-ADM-4092` (11.18) |
| Phản hồi 6.3, 7.6, 7.8 | `{ item, cart_item_count }`; khối `refund_request`; `{ status: REJECTED }` |
| Tin nhắn 8.3 | Có `client_message_id` |
| `type` thông báo 3.12 | Chuỗi — `NotificationType` / `PLATFORM_ANNOUNCEMENT` / `AdminNotificationType` theo nguồn |
| Webhook & nội bộ (12) | Payload SePay, `{carrier}` viết thường, body KYC nội bộ, health không bọc phong bì |
| Mở shop (0.7 ↔ 9) | Dùng luồng OTP riêng của mục 9, không dùng header `X-OTP-*` |

---


### 17.5 Đồng bộ với mã nguồn (v1.4 — 2026-11-16)

**a) Backend AUTH đã hiện thực — khác spec 1.3 (spec đã sửa theo code):**

| Chỗ | Spec 1.3 | Hiện thực (spec 1.4) | Lý do |
|---|---|---|---|
| 2.1 đăng ký | Tạo `users` `UNVERIFIED` ngay | Giữ tạm ở Redis 15 phút, tạo `users` khi OTP đúng | Không ghi rác vào PostgreSQL (plan AUTH D2, D3) |
| 2.5 đăng nhập | Tài khoản chỉ Google → `401 4011` | `401 GNE-AUTH-4012`, không tính lần sai | Không khóa oan, hướng dẫn đúng cách đăng nhập |
| 2.6 làm mới | Không kèm `user` | Kèm `user` | Web tải lại trang chỉ còn cookie |
| 2.9 / 2.10 OAuth | Client gửi `redirect_uri` | Callback cố định, `next` lưu trong `state` | Chống open redirect, trùng URI khai ở Google |
| 3.3 liên kết | Không có bước lấy URL | `POST /me/identities/{provider}/authorize` | Trình duyệt chuyển hướng không mang access token |
| 3.3 liên kết | Gắn bất kỳ Gmail nào | Email Google phải trùng email tài khoản (`4098`) | Một người = một tài khoản = một email |
| 3.3 gỡ liên kết | Không body | Body `current_password` | Thao tác nhạy cảm |
| 3.3 `provider` | `GOOGLE` | `google` (chữ thường) | Thống nhất path |
| 3.7 xóa tài khoản | Đăng xuất mọi phiên | Đăng xuất thiết bị khác, giữ phiên hiện tại | Khách cần thấy băng đỏ và nút hủy |

**b) Giao diện `web/` (đang chạy mock) gọi đường dẫn khác spec — giữ spec, sửa mã khi nối backend** (`docs/web-backend-handoff.md` mục 2):

| Mã web đang gọi | Theo spec |
|---|---|
| ~~`GET /me/wishlist/ids`~~ | `GET /me/wishlist/product-ids` — **đã sửa** (cùng `POST /me/wishlist` → `PUT`; plan 2026-11-16 wishlist W04.01) |
| ~~`GET/POST/DELETE /me/shop-follows…`~~ | `GET /me/following`, `PUT/DELETE /me/following/{shop_id}`, `GET /me/following/shop-ids` — **đã sửa** (plan 2026-11-16 theo dõi gian hàng F04.01) |
| `GET /public/search/suggest` | `GET /public/search/suggestions` — ✅ web đã sửa (plan 2026-11-17) |
| `GET /public/feed` | `GET /public/recommendations` — ✅ web đã sửa (plan 2026-11-17) |
| `GET /public/products/{id}/related` | `GET /public/products/{id}/similar` — ✅ web đã sửa (plan 2026-11-17) |
| `GET /public/products/facets` | `GET /public/products?…&include_facets=true` — ✅ web đã sửa (plan 2026-11-17) |
| `POST /me/notifications/{id}/read`, `POST /me/notifications/read-all` | `PATCH /me/notifications/{id}`, `POST /me/notifications/mark-all-read` |
| `POST /reviews/{id}/helpful` | `PUT / DELETE /reviews/{id}/helpful-vote` |
| `POST /public/banners/{id}/events` | `POST /public/banner-events` |
| `GET /public/shops/{id}/vouchers` | `GET /public/vouchers?shop_id=` |
| `POST/DELETE /me/identities/GOOGLE` | `…/google` — **đã sửa** trong mã (2026-11-16) |

**c) Spec bổ sung theo giao diện:** 6 endpoint ở mục 5.18; trường `product_slug` ở dòng giỏ (6.1) và `$OrderItem`. Thông báo loại đơn hàng đã có `link: { "type": "ORDER", "id": … }` — web dùng `link.id` thay cho tách số từ mã `TR-…`. `category_name` ở dòng giỏ chỉ là trường của mock (tính voucher phía client) — **không** đưa vào spec.

## 18. Chức năng bổ sung & độ phủ

**Độ phủ (rà ngày 2026-11-08):** 87/87 use case có endpoint hoặc tác vụ nền tương ứng (mục 12.2); mọi nút có thao tác dữ liệu trên Storefront, Auth, Seller Center, Admin Console đều có endpoint. Không cần API: nút mô phỏng demo ("Mô phỏng: …"), chọn giao diện / theme, "Xem với vai trò" (Admin demo), chia sẻ (deeplink phía client), in phiếu (`window.print`), trang chính sách tĩnh, "Tải ứng dụng".


Các mục trước đây "chưa có màn hình" nay đã có cả giao diện lẫn API:

| Chức năng | UC | Giao diện đã thêm | Endpoint |
|---|---|---|---|
| Cảm xúc đánh giá trong Phân tích của shop | UC-AI-07 | `vendor/VendorPages.jsx` — khối "Cảm xúc đánh giá" | `GET /seller/analytics/sentiment` (10.9) |
| Nhãn "AI: Tiêu cực" + ưu tiên hàng chờ | UC-AI-07, UC-SOC-05 | `admin/Disputes.jsx` (Kiểm duyệt đánh giá) | `sentiment` trong `GET /admin/review-reports` (11.5) |
| Từ khóa xu hướng khi ô tìm kiếm trống | UC-CAT-04 | `storefront/Header.jsx` | `GET /public/search/trending` (5.4b) |
| Đổi email đăng nhập | UC-AUTH-08 | `storefront/Account.jsx` — modal "Đổi email đăng nhập" | `POST /me/email-change-requests` (+ `/confirm`) (3.2) |
| Phong tỏa / gỡ phong tỏa ký quỹ | UC-SUP-03 (`EscrowLedger.freeze()`) | `admin/Disputes.jsx` — nút trên thẻ tranh chấp | `POST /admin/escrows/{id}/freeze|unfreeze` (11.4) |
| Chi tiết đơn phía shop | UC-LOG-01 | `vendor/Fulfillment.jsx` — nút "Chi tiết" | `GET /seller/orders/{id}` (10.3) |
| Mở khóa tài khoản qua email | UC-AUTH-02 | `auth/index.html` — nút "Xác minh qua email" | `POST /auth/otp-challenges {ACCOUNT_UNLOCK}` (2.2) |
| Tìm nhanh đơn / sản phẩm | UC-LOG-16, UC-CAT-10 | `vendor/VendorShell.jsx` — dropdown ô tìm kiếm | `GET /seller/search` (10.1b) |
| Tác vụ nền & email | UC-ORD-08, 12, PAY-07, NOT-03 | — | Mục 12.2 |
| Xóa banner | UC-ADM-12 | `admin/Banners.jsx` — nút "Xóa" khi Đã tắt / Đã kết thúc | `DELETE /admin/banners/{id}` (11.16) |
