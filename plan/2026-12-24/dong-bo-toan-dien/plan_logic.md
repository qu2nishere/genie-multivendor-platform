# PLAN SỬA LỖI NGHIỆP VỤ

| | |
|---|---|
| Ngày lập | 2026-12-24 |
| Mã task | `SLxx.yy` |
| Theo dõi | [progress_logic.md](./progress_logic.md) |
| Mục lục bộ plan | [README.md](./README.md) |
| Nguồn chuẩn | [Usecase.md](../../../docs/Document/diagrams/UseCaseDiagram/Usecase.md), [policy tiền](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) mục 10 và 11, [API_SPEC.md](../../../docs/Document/document/API_SPEC.md) |
| Kiểm thử | [Bộ kịch bản toàn diện](../../../docs/kiem-thu/toan-dien/README.md) |
| Phạm vi | Lỗi làm người dùng mua sai, hiểu sai hoặc thấy thông tin không có thật |
| Ngoài phạm vi | Đổi chữ thuần túy ([plan_chu_giao_dien.md](./plan_chu_giao_dien.md)), trang chính sách ([plan_chinh_sach.md](./plan_chinh_sach.md)) |
| Migration | Không cần; số kế tiếp vẫn là `V49` |
| Trạng thái | Chưa làm |

## 1. Tóm tắt

| # | Lỗi | Người dùng gặp gì | Mức độ | Giai đoạn |
|---|---|---|---|---|
| 1 | Giỏ và đặt hàng không xét chủ shop bị khóa | Hàng của shop bị khóa vẫn mua được nếu đã nằm trong giỏ; tiền vào nhưng không ai giao | Nghiêm trọng | SL01 |
| 2 | Trang Yêu thích để nút mua cho hàng của shop bị khóa | Bấm mua hàng không còn bán | Cao | SL01 |
| 3 | Yêu cầu trả hàng `RETURN_FAILED` không có nhãn | Khách thấy chữ `refunds.status.RETURN_FAILED.label` | Cao | SL02 |
| 4 | Hoàn tiền do mất hàng không có nội dung | Khách và nhân viên thấy khóa dịch thô | Cao | SL02 |
| 5 | Yêu cầu bị đóng luôn ghi "Bạn đã chấp nhận shop từ chối" | Sai ở 3 trong 4 trường hợp, khách tưởng bị xử ép | Cao | SL02 |
| 6 | Ghi chú của sàn và của hệ thống hiện dưới "Shop nhắn" | Khách trách nhầm shop | Trung bình | SL02 |
| 7 | Trang shop luôn ghi "Online"; API luôn trả `is_online = false` | Thông tin không có thật | Trung bình | SL03 |
| 8 | Màn chụp ảnh bảo "Kiểm tra người thật" nhưng chỉ đếm số lần bấm | Tuyên bố bảo mật không có thật | Cao | SL04 |
| 9 | Bảng kiểm tra KYC có hai dòng không bao giờ có kết quả | Nhân viên tưởng AI lỗi | Thấp | SL04 |
| 10 | "Từ 06/2025 đến 05/2026" ghi cứng; sản phẩm bị từ chối ghi "Đã ẩn"; hai mục trùng biểu tượng; 4 video mẫu 404 | Số liệu và trạng thái sai | Trung bình | SL05 |
| 11 | Khối Flash Sale ở trang chủ vẫn hiện sản phẩm đã ẩn, bị khóa hoặc của shop bị khóa | Bấm vào thì gặp trang không tìm thấy | Cao | SL01 |
| 12 | Shop nhận đơn rồi không bàn giao: không có gì xảy ra khi quá hạn 24 giờ | Tiền của khách bị giữ mãi nếu khách không tự biết đường hủy | Cao | SL07 |

Lỗi 1, 2, 11, 12 tìm thấy khi đọc code ngày 2026-12-24, chưa có trong báo cáo quét. Cả mười hai lỗi xác nhận bằng cách đọc code; bước đầu của mỗi giai đoạn là viết test đỏ để tái hiện.

| Giai đoạn | Nội dung | Phụ thuộc |
|---|---|---|
| SL00 | Test đỏ cho từng lỗi | Không |
| SL01 | Không bán hàng của shop đã khóa | SL00 |
| SL02 | Trạng thái và lời nhắn khi trả hàng | SL00 |
| SL03 | Trạng thái hoạt động thật của shop | Không |
| SL04 | Nói đúng việc hệ thống làm khi xác minh | Không |
| SL05 | Số liệu và nhãn sai lẻ | Không |
| SL06 | Phép kiểm để lỗi không quay lại | SL01 đến SL05 |
| SL07 | Đơn shop không bàn giao: nhắc, rồi tự hủy sau 7 ngày trễ | SL01 |

## 2. Nguyên nhân trong code

| Lỗi | Chỗ gây ra |
|---|---|
| 1 | [PurchaseRules.java](../../../server-spring/src/main/java/com/genie/order/cart/application/PurchaseRules.java) chỉ xét sản phẩm, biến thể, shop nghỉ, chủ shop, tồn. `ShopFacade.ShopBuyInfo` không mang trạng thái tài khoản. Tìm kiếm, trang sản phẩm, trang shop, voucher có lọc `u.status = 'ACTIVE'`, giỏ và checkout thì không |
| 2 | [WishlistQueryService.java](../../../server-spring/src/main/java/com/genie/catalog/wishlist/application/WishlistQueryService.java): `purchasable` = đang bán + còn tồn + shop không nghỉ |
| 3 | [refund.rules.ts](../../../web/src/features/refunds/domain/refund.rules.ts): `REFUND_TONE` thiếu `RETURN_FAILED`, `APPROVED`; `isOpenRefund` coi `RETURN_FAILED` là còn mở; `vi.json`, `en.json` thiếu khóa |
| 4 | `SYSTEM_REFUND_REASONS` ở [RefundBlock.tsx](../../../web/src/features/refunds/ui/RefundBlock.tsx) thiếu `CARRIER_LOST`; `SupportCancellationRefunds` ghi `reason = cause.name()` còn enum `RefundReasonCode` không có giá trị này |
| 5 | `RefundRequest.java` đặt `REJECTED` ở bốn đường (khách chấp nhận, khách im lặng, không bổ sung bằng chứng, sàn bác) nhưng API không nói đường nào |
| 6 | `RefundQueries.shopMessage` và `BuyerOrderQuery.refund` đưa `resolution_note` vào ô lời nhắn của shop, bất kể ai viết |
| 7 | `PublicShopService`, `ProductDetailService` truyền cứng `false`; web in chữ cố định |
| 8 | `LIVENESS` ở `seller-onboarding/domain/kyc.rules.ts`, `CameraModal.tsx`; `liveness_score` của AI Worker thật ra là điểm chất lượng ảnh (`selfie_quality`) |
| 9 | `AI_CHECKS` ở `admin-kyc/domain/kyc.rules.ts`; `server-python/app/kyc/scoring.py` luôn để trống `national_emblem`, `fingerprint` |
| 11 | [PublicFlashSaleService.java](../../../server-spring/src/main/java/com/genie/promotion/flashsale/application/PublicFlashSaleService.java) chỉ lọc suất `APPROVED`; `ProductCardAssembler` không lọc vì các nơi gọi khác đã lọc trước. Ẩn, khóa sản phẩm không đổi trạng thái suất |
| 12 | `OrderLifecycleService.prepare` đặt `shipping_expected_at` = 24 giờ nhưng không tác vụ nào đọc mốc này; `AutoConfirmOrdersJob` còn tự xác nhận thay shop vắng mặt nên đơn nằm mãi ở `CONFIRMED` |

## 3. Thiết kế

### 3.1. Shop còn bán được

Một shop **còn bán** khi tài khoản chủ shop `ACTIVE` **và** hồ sơ `VERIFIED`. Đây đúng là điều kiện của trang tìm kiếm, nên khách không gặp cảnh nơi này bán, nơi kia không.

| Nơi | Khi shop không còn bán |
|---|---|
| Giỏ (6.1), xem trước (6.8), mua lại, gộp giỏ | `unavailable_reason = PRODUCT_UNAVAILABLE`; không thêm giá trị enum mới |
| Đặt hàng (6.10) | `404 GNE-CAT-4042`, `details.unavailable_cart_item_ids`. Hiện món không còn bán bị gộp vào "vừa hết hàng" (`GNE-INV-4090`), câu báo sai nguyên nhân |
| Yêu thích (3.10) | `is_purchasable = false` |
| Phiên đã đặt, chưa trả tiền | Giữ nguyên, khách tự hủy hoặc để hết hạn 15 phút |
| Đơn chưa bàn giao | Không hủy ngay: shop có thể được mở khóa lại. Khách nhận thông báo và hủy được để lấy lại 100% tiền; quá hạn bàn giao 7 ngày thì tự hủy theo SL07 |
| Đơn đang giao, yêu cầu trả hàng, tiền của shop | Giữ luật cũ |

### 3.2. Vì sao yêu cầu trả hàng bị đóng

API thêm hai trường, suy ra từ dữ liệu có sẵn, không thêm cột:

| `close_reason` | Điều kiện khi `status = REJECTED` (xét từ trên xuống) | Câu cho khách |
|---|---|---|
| `PLATFORM_DENIED` | `resolved_by_staff_id` có giá trị | Genie đã xem xét và không chấp nhận yêu cầu. Đơn hàng được hoàn thành. |
| `EVIDENCE_TIMEOUT` | `shop_rejected_at` trống | Đã quá 48 giờ mà chưa có bằng chứng bổ sung nên yêu cầu tự đóng. |
| `COMPLAINT_TIMEOUT` | `resolved_at ≥ shop_rejected_at + 48 giờ` | Shop từ chối và đã quá 48 giờ khiếu nại nên yêu cầu tự đóng. |
| `ACCEPTED_REJECTION` | Còn lại | Bạn đã chấp nhận shop từ chối. Đơn hàng được hoàn thành. |

| `message_from` | Khi nào | Nhãn |
|---|---|---|
| `SHOP` | `AWAITING_EVIDENCE`, `SHOP_REJECTED`, `REJECTED` với `ACCEPTED_REJECTION` | Shop nhắn: |
| `PLATFORM` | `REJECTED` với `PLATFORM_DENIED` | Genie nhắn: |
| trống | Hệ thống tự đóng, `RETURN_FAILED` | Không hiện lời nhắn, câu giải thích đã đủ |

`RETURN_FAILED`: nhãn "Trả hàng không thành", câu "Đã quá 7 ngày mà bạn chưa gửi hàng nên yêu cầu tự đóng. Đơn hàng được hoàn thành và không hoàn tiền."

`CARRIER_LOST` (khách): "Đơn vị vận chuyển làm thất lạc kiện hàng. Genie hoàn {amount} về phương thức thanh toán của bạn, bạn không cần làm gì thêm." Nhãn lý do ở màn nhân viên: "Hàng thất lạc". `ORDER_CANCELLED`: "Đơn đã hủy sau khi thanh toán".

## 4. Công việc

### SL00. Test đỏ trước khi sửa

**Nhánh** `bugfix/sync-red-tests` · không mở PR riêng, gộp vào nhánh của từng giai đoạn.

- **SL00.01** Viết test tái hiện lỗi 1: thêm hàng vào giỏ, đình chỉ chủ shop, gọi xem giỏ, xem trước, đặt hàng, mua lại. Ghi kết quả thật vào nhật ký.
- **SL00.02** Viết test tái hiện lỗi 3 đến 6 bằng cách dựng từng trạng thái rồi so nội dung hiện ra.
- **SL00.03** Lỗi nào test không đỏ thì ghi "không tái hiện được" ở progress và bỏ khỏi plan, không sửa theo phỏng đoán.

### SL01. Không bán hàng của shop đã khóa

**Nhánh** `bugfix/suspended-shop-purchasable` · **PR** `fix(order): block purchases from suspended or unverified shops`

- **SL01.01** `ShopBuyInfo` thêm `boolean open`; `ShopFacade.buyInfo` tính bằng `UserFacade.activeAmong` (một truy vấn cho cả lô) và `kycStatus == VERIFIED`.
- **SL01.02** `PurchaseRules.reasonFor`: shop không có hoặc không `open` thì trả `PRODUCT_UNAVAILABLE`, xét ngay sau kiểm biến thể. Bổ sung test đơn vị cho thứ tự các lý do.
- **SL01.03** `CheckoutService.rejectUnavailable`: tách món không còn bán khỏi món hết hàng, trả `GNE-CAT-4042`. Thứ tự ưu tiên khi có nhiều loại: hàng của mình, không còn bán, shop nghỉ, hết hàng.
- **SL01.04** Web: checkout nhận `GNE-CAT-4042` thì tải lại giỏ, làm nổi món bị loại, giữ địa chỉ, voucher và ghi chú đã nhập. Sửa cả dữ liệu mẫu ở `*.mock.ts`.
- **SL01.05** Yêu thích: `purchasable` xét thêm shop còn bán, nạp theo lô. Thẻ hiện "Không còn bán".
- **SL01.06** Thêm sự kiện `UserSuspendedEvent` ở `auth/profile/event`; module `order` nghe sau commit, gửi thông báo cho khách có đơn chưa bàn giao của shop đó: "Shop {tên} tạm ngừng hoạt động. Bạn có thể hủy đơn {mã} để nhận lại tiền." Mỗi đơn một lần, khóa rồi mở rồi khóa lại không gửi trùng trong ngày.
- **SL01.07** Test tích hợp: khóa rồi mở khóa thì mua lại được; đình chỉ hết hạn thì mua lại được; hai shop trong một giỏ, shop kia không bị ảnh hưởng; đặt hàng cùng lúc với khóa shop không để lại tồn bị giữ.
- **SL01.08** Khối Flash Sale: thêm điều kiện sản phẩm `PUBLISHED`, chủ shop `ACTIVE`, hồ sơ `VERIFIED` vào câu truy vấn, lọc **trước** khi cắt theo `limit` để không thiếu thẻ. Xóa cache khi ẩn, khóa sản phẩm và khi đình chỉ shop; suất đã duyệt giữ nguyên, bán lại được khi mở khóa.
- **SL01.09** Tài liệu cùng PR: API_SPEC 3.10, 6.1, 6.8, 6.10; UC-ORD-01, UC-ORD-07, UC-ADM-03 trong Usecase.md; không đổi bảng nên ENTITY.md giữ nguyên.

**Xong khi:** TC-PRO06-08, TC-ORD01-12, TC-ORD07-09, TC-CAT08-07, TC-ADM03-03, TC-ADM03-04 và E2E-04 đạt.

**Ca biên phải có test:** chủ shop bị khóa vô thời hạn; hồ sơ KYC bị đưa lại về chờ duyệt; giỏ khách vãng lai gộp sau khi shop bị khóa; Flash Sale đang chạy của shop bị khóa; phiên chờ thanh toán VietQR của shop bị khóa mà tiền vẫn về (đơn được ghi nhận, khách được báo và hủy được).

### SL02. Trạng thái và lời nhắn khi trả hàng

**Nhánh** `bugfix/refund-close-reason` · **PR** `fix(support): tell customers why a return request was closed`

- **SL02.01** Hàm thuần `RefundCloseReason.of(...)` theo bảng 3.2, test đủ bốn nhánh và mốc đúng 48 giờ.
- **SL02.02** `BuyerOrderQuery.refund` và `RefundQueries` trả `close_reason`, `message_from`; bỏ `resolution_note` do hệ thống tự ghi khỏi ô lời nhắn. Hai nơi dùng cùng một luật, có test so hai kết quả.
- **SL02.03** Web: DTO, kiểu miền, mapper, mock của `refunds` và `orders` nhận hai trường mới. Thiếu trường (bản cũ) thì dùng câu chung "Yêu cầu đã đóng."
- **SL02.04** `REFUND_TONE` đủ chín trạng thái, khai báo kiểu `Record<RefundStatus, …>` để thiếu là lỗi biên dịch; `isOpenRefund` lấy đúng tập `RefundStatus.OPEN` của backend.
- **SL02.05** Thêm `CARRIER_LOST` vào `SYSTEM_REFUND_REASONS`, `refunds.auto.*`, `refunds.reason.*`; thêm `refunds.reason.ORDER_CANCELLED`; đủ vi và en.
- **SL02.06** Backend thêm `CARRIER_LOST` vào `RefundReasonCode` (chỉ hệ thống dùng, khách không chọn được); cập nhật API_SPEC 16 và ENTITY phụ lục. Cột `reason` không có ràng buộc `CHECK` thì không cần migration; có thì mở `V49`.
- **SL02.07** Dòng "nhân viên sàn chuyển khoản về tài khoản bạn đã cung cấp" chỉ hiện khi yêu cầu còn có thể được hoàn; ẩn với `REJECTED`, `RETURN_FAILED`, `REFUNDED`.
- **SL02.08** Soát cùng lỗi ở Kênh Người bán (`seller-orders`), Admin (`admin-disputes`), email và thông báo trong ứng dụng.

**Xong khi:** TC-SUP02-07 đến TC-SUP02-10, TC-SUP03-04, TC-SUP03-07, TC-LOG03-09 đạt ở tiếng Việt và tiếng Anh.

### SL03. Trạng thái hoạt động thật của shop

**Nhánh** `bugfix/shop-presence` · **PR** `fix(vendor): show real shop presence on public pages`

- **SL03.01** `PublicShopService.shop` và `ProductDetailService` lấy `is_online` từ `OnlineUsers.isOnline(ownerId)` **sau** khi đọc cache, giống cách đang tính tạm nghỉ. Bản cache giữ thêm id chủ shop, không đưa id này ra API.
- **SL03.02** Web: chỉ hiện "Đang hoạt động" khi `is_online = true` và shop không nghỉ; không hoạt động thì không hiện gì, không ghi "Offline".
- **SL03.03** Bỏ chữ "Online" ở `shop.head.meta`; `ShopStrip`, trang sản phẩm dùng cùng một hàm quyết định.
- **SL03.04** Test: chủ shop kết nối, ngắt kết nối, mở hai tab đóng một; cache đang ấm vẫn trả đúng.

**Xong khi:** TC-CAT16-03 đạt.

### SL04. Nói đúng việc hệ thống làm khi xác minh

**Nhánh** `bugfix/kyc-honest-capture` · **PR** `fix(seller-ui): replace fake liveness steps with photo guidance`

Hệ thống có đối chiếu mã QR, dãy ký tự mặt sau và khuôn mặt. Hệ thống **không** kiểm được người thật trước máy quay. Làm kiểm người thật đúng nghĩa cần chụp nhiều khung hình và chấm ở máy chủ, để cho bản DATN.

- **SL04.01** `CameraModal`: bỏ ba bước nháy mắt, quay trái, quay phải. Thay bằng ba gợi ý tĩnh: mặt nằm trong khung; đủ sáng, không đeo kính râm hay khẩu trang; giữ máy ngang tầm mắt. Nút Chụp bấm được ngay; có Chụp lại và xem trước.
- **SL04.02** Xóa `LIVENESS`, các khóa `seller-onboarding.kyc.camera.step`, `tasks.*`, `did`, `ready` và test liên quan.
- **SL04.03** Màn KYC của Admin bỏ hai dòng Quốc huy, Vân tay khi giá trị trống. Trường trong API và CSDL giữ nguyên.
- **SL04.04** Nhãn tín hiệu `LIVENESS_SUSPECT` đổi thành "Ảnh chân dung chưa đủ rõ, cần người xem lại": đúng với điều AI Worker đang đo.
- **SL04.05** Tài liệu: UC-VND-02, UC-VND-03, ENTITY 1.6, `server-python/README.md` ghi rõ `livenessScore` hiện là điểm chất lượng ảnh; thêm giới hạn vào [kyc-viec-chua-lam.md](../../../docs/kiem-thu/kyc-viec-chua-lam.md).

**Xong khi:** TC-VND02-05, TC-VND03-11 đạt; tìm trong `vi.json` không còn "người thật".

### SL05. Số liệu và nhãn sai lẻ

**Nhánh** `bugfix/labels-and-periods` · **PR** `fix(web): correct period labels and product status text`

- **SL05.01** Doanh thu 12 tháng: nhãn lấy từ mốc đầu và mốc cuối của dữ liệu trả về, dạng "Từ {from} đến {to}"; không có mốc nào thì ẩn.
- **SL05.02** Sản phẩm `REJECTED` ghi "Bị từ chối"; tab `HIDDEN_OR_LOCKED` đổi tên thành "Ẩn, khóa, bị từ chối" cho đúng nội dung. Tham số trên đường dẫn giữ nguyên.
- **SL05.03** Thanh điều hướng Admin: Tất toán dùng biểu tượng khác Sổ cái. Thêm test không có hai mục cùng nhóm trùng biểu tượng.
- **SL05.04** Bốn video mẫu trả 404: thêm một tệp MP4 rất nhỏ trong `web/public/media/mock/` và trỏ cả bốn vào đó.
- **SL05.05** Quét mọi chuỗi có năm hoặc ngày ghi cứng trong `vi.json`, `en.json`, `web/src/features/**`; ghi từng chỗ vào nhật ký, sửa chỗ nào sẽ sai theo thời gian.

**Xong khi:** TC-VND08-02, TC-CAT11-07 đạt; mở mọi trang ở chế độ dữ liệu mẫu không có yêu cầu 404.

### SL06. Phép kiểm để lỗi không quay lại

**Nhánh** `feature/enum-label-check` · **PR** `test(web): fail when a backend enum has no label`

- **SL06.01** Test đọc enum Java (cách làm giống `audit-labels.test.ts`) rồi so với nhãn vi, en cho: `RefundStatus`, `RefundReasonCode`, lý do hủy đơn, `OrderStatus`, trạng thái vận đơn, `ProductStatus`, `KycStatus`, trạng thái lệnh rút, trạng thái voucher, Flash Sale, phiếu tất toán, khoản đòi hãng, `AuditAction`, chức danh nhân viên.
- **SL06.02** Playwright mở mọi trang trong `pages.spec.ts`, đỏ khi chữ hiện ra có dạng khóa dịch (`a.b.c`) hoặc mã `CHU_HOA_GACH_DUOI`. Danh sách ngoại lệ nằm trong test, mỗi mục có lý do.
- **SL06.03** Test backend liệt kê các nơi quyết định "mua được" và chạy cùng một bộ trạng thái shop, để tìm kiếm, trang sản phẩm, giỏ, yêu thích, Flash Sale luôn cùng kết quả.

**Xong khi:** gỡ thử một nhãn thì test đỏ và chỉ đúng tên giá trị thiếu.

### SL07. Đơn shop không bàn giao

**Nhánh** `feature/overdue-handover` · **PR** `feat(order): remind and auto-cancel orders that are never handed over`

**Hạn bàn giao (H)** là mốc shop phải giao kiện cho đơn vị vận chuyển:

| Tình huống | H |
|---|---|
| Đã xác nhận, shop chưa bấm chuẩn bị | 48 giờ sau khi xác nhận |
| Shop bấm chuẩn bị, hoặc bấm giao lại hàng hoàn về | 24 giờ sau khi bấm (đang có trong code) |
| Đơn có hàng đặt trước | Không sớm hơn lúc xác nhận cộng số ngày chuẩn bị dài nhất trong đơn |

| Mốc | Shop | Khách |
|---|---|---|
| H | Nhắc bàn giao, nhãn "Trễ bàn giao" | Báo shop trễ, chọn chờ tiếp hoặc hủy |
| H + 6 ngày | Cảnh báo đơn sẽ tự hủy sau 24 giờ | Báo đơn sẽ tự hủy và được hoàn tiền |
| **H + 7 ngày** | Đơn tự hủy, tính vào tỷ lệ hủy của shop | Đã trả thì nhận lại 100% kể cả phí ship; COD thì đơn đóng |

Cách ghi khi tự hủy: `CANCELLED_BY_VENDOR`, `cancelled_by = SYSTEM`, `cancel_reason = HANDOVER_TIMEOUT`. Bảng chuyển trạng thái hiện tại đã cho phép, không thêm enum. Hai mốc đã nhắc / đã cảnh báo lưu ở `orders` (`V49`). Hàng về kho, voucher, Điểm và suất Flash Sale đi đúng đường của "shop từ chối đơn".

- **SL07.01** Ghi H vào `orders.shipping_expected_at` ngay khi xác nhận (shop bấm hoặc hệ thống tự xác nhận); khi bấm chuẩn bị thì lấy mốc muộn hơn giữa H cũ và 24 giờ. Đơn cũ chưa có mốc thì tính 48 giờ từ `confirmed_at`.
- **SL07.02** Tác vụ mỗi giờ `OverdueHandoverJob` tìm đơn `CONFIRMED`, `PREPARING` quá H và chưa có vận đơn, gửi hai lượt nhắc. Chạy lại không gửi trùng.
- **SL07.03** Tự hủy ở H + 7 ngày. Khóa đơn rồi kiểm lại: còn đúng trạng thái, không có vận đơn, không đang tạo vận đơn, và lượt cảnh báo cuối đã gửi **ít nhất 24 giờ**. Điều kiện cuối giúp lần chạy đầu tiên, hoặc sau khi máy chủ ngừng lâu, không hủy hàng loạt đơn cũ mà chưa báo ai.
- **SL07.04** Gom phần hủy chung của `reject` thành một hàm dùng cho cả hai đường, để hoàn tiền và trả voucher không lệch nhau. Mỗi đơn một transaction; một đơn lỗi không chặn đơn khác.
- **SL07.05** Đơn shop giao lại sau khi hàng hoàn về: đã phát sinh phí ship nên hoàn theo `DELIVERY_FAILED_RETURNED` (policy 10.5), không theo `ORDER_CANCELLED`. Kiểm luôn đường khách tự hủy đơn loại này có đang chọn đúng nguyên nhân không.
- **SL07.06** Trang đơn của khách: báo trễ, ngày sẽ tự hủy, nút hủy đã có. Sau khi hủy ghi "Đơn tự hủy vì shop không giao hàng đúng hạn", không ghi "Shop đã từ chối".
- **SL07.07** Kênh Người bán: đơn trễ lên đầu danh sách, có nhãn và ngày sẽ tự hủy; thẻ việc cần làm ở Tổng quan đếm đơn trễ.
- **SL07.08** Email và thông báo trong ứng dụng cho ba mốc, tiếng Việt và tiếng Anh. Đơn đã trả tiền dùng mẫu thư có số tiền hoàn.
- **SL07.09** Tham số `genie.order.handover-*` (48 giờ, 7 ngày, chu kỳ chạy); giao diện lấy ngày từ API, không ghi cứng số 7.
- **SL07.10** Test tích hợp: đúng mốc và trước mốc một phút; VNPay, VietQR, COD; phiên nhiều shop chỉ hủy đơn trễ; tạo vận đơn cùng lúc với tự hủy; khách bấm hủy cùng lúc; hàng đặt trước; đơn giao lại; đơn cũ tồn đọng; đối soát sổ cái ra 0 dòng.
- **SL07.11** Tài liệu trong cùng PR: theo dòng SL07 ở [plan_tai_lieu.md](./plan_tai_lieu.md), giai đoạn TL08. Sửa policy tiền **trước** khi viết code.

**Xong khi:** TC-ORD10-11, TC-LOG01-08 đến TC-LOG01-14 đạt; `ledger-reconciliation.sql` không ra dòng nào.

## 5. Rủi ro

| Rủi ro | Cách xử lý |
|---|---|
| Kiểm thêm trạng thái chủ shop làm giỏ chậm đi | Một truy vấn cho cả lô, đo trước và sau với giỏ 100 dòng |
| Bản web cũ gặp mã lỗi mới ở bước đặt hàng | `GNE-CAT-4042` đã có câu báo ở web; vẫn đọc hiểu được khi chưa có xử lý riêng |
| Thông báo hàng loạt khi khóa shop lớn | Gửi sau commit, chia lô, chỉ đơn chưa bàn giao |
| Tự hủy nhầm đơn hàng loạt | Bắt buộc có cảnh báo trước 24 giờ; giới hạn số đơn mỗi lượt; ghi nhật ký từng đơn; tắt được bằng cấu hình |
| Hãng vận chuyển hỏng nhiều ngày làm shop không tạo được vận đơn | 7 ngày đủ dài để đổi cách xử lý; Admin tắt tác vụ khi có sự cố diện rộng |
| Đổi nhãn làm test Playwright cũ đỏ | Sửa test cùng PR, không nới điều kiện |
