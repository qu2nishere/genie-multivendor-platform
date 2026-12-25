# TIẾN ĐỘ: LỖI NGHIỆP VỤ

| | |
|---|---|
| Plan | [plan_logic.md](./plan_logic.md) |
| Cập nhật | 2026-12-25 |
| Trạng thái | Xong (48/48) |

`[ ]` chưa làm · `[~]` đang làm · `[x]` xong · `[-]` bỏ, kèm lý do

## Tổng quan

| Giai đoạn | Nội dung | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---|---|---|---|---|---|
| SL00 | Test đỏ trước khi sửa | 3 | 3 | | `bugfix/sync-red-tests` | Xong |
| SL01 | Không bán hàng của shop đã khóa | 9 | 9 | | `bugfix/suspended-shop-purchasable` | Xong |
| SL02 | Trạng thái và lời nhắn khi trả hàng | 8 | 8 | | `bugfix/refund-close-reason` | Xong |
| SL03 | Trạng thái hoạt động thật của shop | 4 | 4 | | `bugfix/shop-presence` | Xong |
| SL04 | Nói đúng việc hệ thống làm khi xác minh | 5 | 5 | | `bugfix/kyc-honest-capture` | Xong |
| SL05 | Số liệu và nhãn sai lẻ | 5 | 5 | | `bugfix/labels-and-periods` | Xong |
| SL06 | Phép kiểm để lỗi không quay lại | 3 | 3 | | `feature/enum-label-check` | Xong |
| SL07 | Đơn shop không bàn giao | 11 | 11 | | `feature/overdue-handover` | Xong |
| **Tổng** | | **48** | **48** | | | |

## Công việc

### SL00. Test đỏ trước khi sửa

- [x] **SL00.01** Viết test tái hiện lỗi 1: thêm hàng vào giỏ, đình chỉ chủ shop, gọi xem giỏ, xem trước, đặt hàng, mua lại
- [x] **SL00.02** Viết test tái hiện lỗi 3 đến 6 bằng cách dựng từng trạng thái rồi so nội dung hiện ra *(gồm trong RefundClosureTest và refund.rules.test)*
- [x] **SL00.03** Lỗi nào test không đỏ thì ghi "không tái hiện được" ở progress và bỏ khỏi plan, không sửa theo phỏng đoán *(lỗi nào cũng tái hiện được)*

### SL01. Không bán hàng của shop đã khóa

- [x] **SL01.01** `ShopBuyInfo` thêm `boolean open`; `ShopFacade.buyInfo` tính bằng `UserFacade.activeAmong` (một truy vấn cho cả lô) và `kycStatus == VERIFIED`
- [x] **SL01.02** `PurchaseRules.reasonFor`: shop không có hoặc không `open` thì trả `PRODUCT_UNAVAILABLE`, xét ngay sau kiểm biến thể
- [x] **SL01.03** `CheckoutService.rejectUnavailable`: tách món không còn bán khỏi món hết hàng, trả `GNE-CAT-4042`
- [x] **SL01.04** Web: checkout nhận `GNE-CAT-4042` thì tải lại giỏ, làm nổi món bị loại, giữ địa chỉ, voucher và ghi chú đã nhập
- [x] **SL01.05** Yêu thích: `purchasable` xét thêm shop còn bán, nạp theo lô
- [x] **SL01.06** Thêm sự kiện `UserSuspendedEvent` ở `auth/profile/event`; module `order` nghe sau commit, gửi thông báo cho khách có đơn chưa bàn giao của shop đó: "Shop {tên} tạm ngừng hoạt động. Bạn có thể hủy đơn {mã} để nhận lại tiền." Mỗi đơn một lần, khóa rồi mở rồi khóa lại không gửi trùng trong ngày *(sự kiện tên AccountSuspendedEvent cho khớp AccountReactivatedEvent)*
- [x] **SL01.07** Test tích hợp: khóa rồi mở khóa thì mua lại được; đình chỉ hết hạn thì mua lại được; hai shop trong một giỏ, shop kia không bị ảnh hưởng; đặt hàng cùng lúc với khóa shop không để lại tồn bị giữ
- [x] **SL01.08** Khối Flash Sale: thêm điều kiện sản phẩm `PUBLISHED`, chủ shop `ACTIVE`, hồ sơ `VERIFIED` vào câu truy vấn, lọc **trước** khi cắt theo `limit` để không thiếu thẻ *(hết cache 30 giây thì hàng khóa biến mất)*
- [x] **SL01.09** Tài liệu cùng PR: API_SPEC 3.10, 6.1, 6.8, 6.10; UC-ORD-01, UC-ORD-07, UC-ADM-03 trong Usecase.md; không đổi bảng nên ENTITY.md giữ nguyên

### SL02. Trạng thái và lời nhắn khi trả hàng

- [x] **SL02.01** Hàm thuần `RefundCloseReason.of(...)` theo bảng 3.2, test đủ bốn nhánh và mốc đúng 48 giờ
- [x] **SL02.02** `BuyerOrderQuery.refund` và `RefundQueries` trả `close_reason`, `message_from`; bỏ `resolution_note` do hệ thống tự ghi khỏi ô lời nhắn
- [x] **SL02.03** Web: DTO, kiểu miền, mapper, mock của `refunds` và `orders` nhận hai trường mới
- [x] **SL02.04** `REFUND_TONE` đủ chín trạng thái, khai báo kiểu `Record<RefundStatus, …>` để thiếu là lỗi biên dịch; `isOpenRefund` lấy đúng tập `RefundStatus.OPEN` của backend
- [x] **SL02.05** Thêm `CARRIER_LOST` vào `SYSTEM_REFUND_REASONS`, `refunds.auto.*`, `refunds.reason.*`; thêm `refunds.reason.ORDER_CANCELLED`; đủ vi và en
- [x] **SL02.06** Backend thêm `CARRIER_LOST` vào `RefundReasonCode` (chỉ hệ thống dùng, khách không chọn được); cập nhật API_SPEC 16 và ENTITY phụ lục
- [x] **SL02.07** Dòng "nhân viên sàn chuyển khoản về tài khoản bạn đã cung cấp" chỉ hiện khi yêu cầu còn có thể được hoàn; ẩn với `REJECTED`, `RETURN_FAILED`, `REFUNDED`
- [x] **SL02.08** Soát cùng lỗi ở Kênh Người bán (`seller-orders`), Admin (`admin-disputes`), email và thông báo trong ứng dụng

### SL03. Trạng thái hoạt động thật của shop

- [x] **SL03.01** `PublicShopService.shop` và `ProductDetailService` lấy `is_online` từ `OnlineUsers.isOnline(ownerId)` **sau** khi đọc cache, giống cách đang tính tạm nghỉ
- [x] **SL03.02** Web: chỉ hiện "Đang hoạt động" khi `is_online = true` và shop không nghỉ; không hoạt động thì không hiện gì, không ghi "Offline"
- [x] **SL03.03** Bỏ chữ "Online" ở `shop.head.meta`; `ShopStrip`, trang sản phẩm dùng cùng một hàm quyết định
- [x] **SL03.04** Test: chủ shop kết nối, ngắt kết nối, mở hai tab đóng một; cache đang ấm vẫn trả đúng

### SL04. Nói đúng việc hệ thống làm khi xác minh

- [x] **SL04.01** `CameraModal`: bỏ ba bước nháy mắt, quay trái, quay phải
- [x] **SL04.02** Xóa `LIVENESS`, các khóa `seller-onboarding.kyc.camera.step`, `tasks.*`, `did`, `ready` và test liên quan
- [x] **SL04.03** Màn KYC của Admin bỏ hai dòng Quốc huy, Vân tay khi giá trị trống
- [x] **SL04.04** Nhãn tín hiệu `LIVENESS_SUSPECT` đổi thành "Ảnh chân dung chưa đủ rõ, cần người xem lại": đúng với điều AI Worker đang đo
- [x] **SL04.05** Tài liệu: UC-VND-02, UC-VND-03, ENTITY 1.6, `server-python/README.md` ghi rõ `livenessScore` hiện là điểm chất lượng ảnh; thêm giới hạn vào kyc-viec-chua-lam.md

### SL05. Số liệu và nhãn sai lẻ

- [x] **SL05.01** Doanh thu 12 tháng: nhãn lấy từ mốc đầu và mốc cuối của dữ liệu trả về, dạng "Từ {from} đến {to}"; không có mốc nào thì ẩn
- [x] **SL05.02** Sản phẩm `REJECTED` ghi "Bị từ chối"; tab `HIDDEN_OR_LOCKED` đổi tên thành "Ẩn, khóa, bị từ chối" cho đúng nội dung
- [x] **SL05.03** Thanh điều hướng Admin: Tất toán dùng biểu tượng khác Sổ cái
- [x] **SL05.04** Bốn video mẫu trả 404: thêm một tệp MP4 rất nhỏ trong `web/public/media/mock/` và trỏ cả bốn vào đó *(dùng WebM vì Chromium của Playwright không có bộ giải mã H.264)*
- [x] **SL05.05** Quét mọi chuỗi có năm hoặc ngày ghi cứng trong `vi.json`, `en.json`, `web/src/features/**`; ghi từng chỗ vào nhật ký, sửa chỗ nào sẽ sai theo thời gian

### SL06. Phép kiểm để lỗi không quay lại

- [x] **SL06.01** Test đọc enum Java (cách làm giống `audit-labels.test.ts`) rồi so với nhãn vi, en cho: `RefundStatus`, `RefundReasonCode`, lý do hủy đơn, `OrderStatus`, trạng thái vận đơn, `ProductStatus`, `KycStatus`, trạng thái lệnh rút, trạng thái voucher, Flash Sale, phiếu tất toán, khoản đòi hãng, `AuditAction`, chức danh nhân viên
- [x] **SL06.02** Playwright mở mọi trang trong `pages.spec.ts`, đỏ khi chữ hiện ra có dạng khóa dịch (`a.b.c`) hoặc mã `CHU_HOA_GACH_DUOI`
- [x] **SL06.03** Test backend liệt kê các nơi quyết định "mua được" và chạy cùng một bộ trạng thái shop, để tìm kiếm, trang sản phẩm, giỏ, yêu thích, Flash Sale luôn cùng kết quả

### SL07. Đơn shop không bàn giao

- [x] **SL07.01** Ghi H vào `orders.shipping_expected_at` ngay khi xác nhận (shop bấm hoặc hệ thống tự xác nhận); khi bấm chuẩn bị thì lấy mốc muộn hơn giữa H cũ và 24 giờ
- [x] **SL07.02** Tác vụ mỗi giờ `OverdueHandoverJob` tìm đơn `CONFIRMED`, `PREPARING` quá H và chưa có vận đơn, gửi hai lượt nhắc
- [x] **SL07.03** Tự hủy ở H + 7 ngày
- [x] **SL07.04** Gom phần hủy chung của `reject` thành một hàm dùng cho cả hai đường, để hoàn tiền và trả voucher không lệch nhau
- [x] **SL07.05** Đơn shop giao lại sau khi hàng hoàn về: đã phát sinh phí ship nên hoàn theo `DELIVERY_FAILED_RETURNED` (policy 10.5), không theo `ORDER_CANCELLED`
- [x] **SL07.06** Trang đơn của khách: báo trễ, ngày sẽ tự hủy, nút hủy đã có
- [x] **SL07.07** Kênh Người bán: đơn trễ lên đầu danh sách, có nhãn và ngày sẽ tự hủy; thẻ việc cần làm ở Tổng quan đếm đơn trễ
- [x] **SL07.08** Email và thông báo trong ứng dụng cho ba mốc, tiếng Việt và tiếng Anh
- [x] **SL07.09** Tham số `genie.order.handover-*` (48 giờ, 7 ngày, chu kỳ chạy); giao diện lấy ngày từ API, không ghi cứng số 7
- [x] **SL07.10** Test tích hợp: đúng mốc và trước mốc một phút; VNPay, VietQR, COD; phiên nhiều shop chỉ hủy đơn trễ; tạo vận đơn cùng lúc với tự hủy; khách bấm hủy cùng lúc; hàng đặt trước; đơn giao lại; đơn cũ tồn đọng; đối soát sổ cái ra 0 dòng
- [x] **SL07.11** Tài liệu trong cùng PR: theo dòng SL07 ở plan_tai_lieu.md, giai đoạn TL08. Sửa policy tiền **trước** khi viết code

## Nhật ký

| Ngày | Việc | PR |
|---|---|---|
| 2026-12-24 | Lập plan; bổ sung SL07 (tự hủy sau 7 ngày trễ) và TL08 (tài liệu đi cùng thay đổi). Chưa sửa code | |
| 2026-12-25 | SL00, SL01: 7 test đỏ trước khi sửa (đơn của shop bị khóa đặt thành công thật), xanh sau khi sửa. Khối Flash Sale dùng cache 30 giây sẵn có nên không thêm đường xóa cache riêng | |
| 2026-12-25 | SL02: `RefundClosure` ở `common/domain` dùng chung cho đơn mua và trả hàng (không đặt được ở `support` vì `order` không import). Test IT so hai API ở 5 đường đóng. SL02.08: thông báo và email đã nói đúng lý do, không phải sửa. Nhánh `bugfix/refund-close-reason` | |
| 2026-12-25 | SL07 xong (V49, OverdueHandoverJob, thư ORDER_HANDOVER_LATE; IT + web xanh). Sửa kèm: đơn đang chờ giao lại không ai hủy được; shop thấy 'Shop đã từ chối' kèm mã khi khách hủy; mã lý do lộ ra ở thông báo và thẻ đơn | |
| 2026-12-25 | SL03 xong (OnlineUsers sau cache, ShopPresenceIT). Sửa kèm: shop mới hiện 'Phản hồi 0%' và 'Phản hồi' trống | |
| 2026-12-25 | SL04 xong; web + pytest khuôn mặt xanh. Sửa kèm tài liệu ghi ngưỡng khớp mặt 0,85 trong khi mã dùng 0,363 | |
| 2026-12-25 | SL05 xong. Quét năm ghi cứng: chân trang (nay lấy năm hiện tại), doanh thu 12 tháng; còn lại là dữ liệu mẫu hoặc ví dụ nhập, không sai theo thời gian | |
| 2026-12-25 | SL06: test nhãn cho 45 enum và 2 danh sách mã; Playwright bắt mã thô; test các lối mua cùng kết quả. Tìm thêm 1 lỗi: màn duyệt rút tiền hiện mã khi hồ sơ shop đang AI_PROCESSING, MANUAL_REVIEW, NOT_SUBMITTED | |
| 2026-12-25 | SL00.03: lỗi nào cũng tái hiện được bằng test đỏ, không phải bỏ mục nào. Chạy thật tìm thêm trang đã nhớ đệm vẫn mở sau khi khóa shop, đã sửa | |
