# PROGRESS BACKEND VÀ DỮ LIỆU

| | |
|---|---|
| **Plan** | [plan_backend.md](./plan_backend.md) |
| **Cập nhật gần nhất** | 2026-12-24: xong N10: 570 unit, 865 IT (1 bỏ qua), 574 test web đạt; V46–V48 trên bản sao 200–300 nghìn dòng mất 4 giây, lược đồ khớp CSDL mới; `scripts/dev/real-run.mjs` 55/55, 8 khối đối soát 0 dòng |
| **Trạng thái** | 54 / 54 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua thì ghi `[-]` kèm lý do ở Ghi chú. Sau mỗi buổi cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và Nhật ký.

## Tổng quan

| Giai đoạn | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---:|---:|---|---|---|
| N00 Sửa tài liệu cho các quyết định | 4 | 4 | | `docs/full-scan-decisions` | Xong |
| N01 Hạn mức theo từng khách, trang lỗi đúng nghĩa | 7 | 7 | | `bugfix/ssr-client-address` | Xong |
| N02 Đổi email đăng nhập | 7 | 7 | | `feature/email-change` | Xong |
| N03 Chỉ mục khóa ngoại | 5 | 5 | | `feature/foreign-key-indexes` | Xong |
| N04 Tên biến thể cho shop | 5 | 5 | | `bugfix/seller-variant-name` | Xong |
| N05 Cài các cổng còn trống | 6 | 6 | | `feature/account-and-user-counters` | Xong |
| N06 Đánh giá đơn COD đã nhận | 4 | 4 | | `feature/cod-review-after-receipt` | Xong |
| N07 Tìm kiếm, tên thuộc tính, ngày banner | 5 | 5 | | `bugfix/search-escape-and-labels` | Xong |
| N08 Lọc đơn theo ngày, email mất kiện | 4 | 4 | | `feature/seller-order-dates-and-lost-mail` | Xong |
| N09 Dọn code trống | 3 | 3 | | `chore/remove-empty-skeletons` | Xong |
| N10 Nghiệm thu | 4 | 4 | | `feature/backend-scan-acceptance` | Xong |
| **Tổng** | **54** | **54** | | | |

## Quyết định

| # | Câu hỏi | Kết quả chốt | Ngày |
|---|---|---|---|
| QN1 | Sửa hạn mức cách nào? | Theo đề xuất: Gửi địa chỉ khách và giảm số lượt gọi, giữ 60/phút | 2026-12-23 |
| QN2 | Đổi email xong có đăng xuất thiết bị khác? | Theo đề xuất: Có, giữ phiên đang dùng | 2026-12-23 |
| QN3 | Thêm hết 55 chỉ mục? | Theo đề xuất: Chỉ cột có truy vấn hoặc bước xóa dùng tới, khoảng 38 cột | 2026-12-23 |
| QN4 | Tạo chỉ mục có khóa bảng? | Theo đề xuất: Tạo thường trong transaction vì dữ liệu còn nhỏ | 2026-12-23 |
| QN5 | Tên biến thể lấy từ đâu? | Theo đề xuất: Lưu vào dòng hàng lúc đặt | 2026-12-23 |
| QN6 | Đơn COD đánh giá khi nào? | Theo đề xuất: Ngay khi khách xác nhận đã nhận | 2026-12-23 |
| QN7 | "Cảnh báo" đếm gì? | Theo đề xuất: Đánh giá bị ẩn và khiếu nại shop thua | 2026-12-23 |
| QN8 | Sửa banner đang chạy có bị chặn ngày bắt đầu đã qua? | Theo đề xuất: Chỉ chặn khi tạo mới hoặc khi đổi chính ngày đó; ngày kết thúc phải ở tương lai | 2026-12-23 |

## Công việc

### N00. Sửa tài liệu cho các quyết định

- [x] N00.01 API_SPEC: 0.11 ghi hạn mức tính theo địa chỉ khách, kể cả khi web gọi thay; 3.2 thêm việc thu hồi phiên; `GNE-SOC-4092` theo mục 3.6; 10.3 thêm `from`, `to`, `sku`; 11.13 định nghĩa hai cột đếm; 11.16 luật ngày của banner.
- [x] N00.02 ENTITY: cột `variant_name_snapshot`, danh sách chỉ mục V47, câu "sau khi đơn `COMPLETED`" ở phần đánh giá.
- [x] N00.03 Usecase: UC-AUTH-08, UC-SOC-03, UC-ADM-03, UC-ADM-12, UC-LOG-01.
- [x] N00.04 LLD và Document_Vi: dòng `GNE-SOC-4092`, luồng đổi email.

### N01. Hạn mức theo từng khách, trang lỗi đúng nghĩa

- [x] N01.01 Test đỏ: hai khách khác địa chỉ, một người dùng hết 60 lượt thì người kia vẫn xem được.
- [x] N01.02 `middleware.ts` giữ `{ locale, forwardedFor }`; test hai request song song không lẫn nhau.
- [x] N01.03 `server-http.ts` gắn `X-Forwarded-For`. Trình duyệt không bao giờ gửi header này.
- [x] N01.04 Test backend: chuỗi nhiều địa chỉ, khách tự khai địa chỉ giả, người gọi ngoài mạng tin cậy.
- [x] N01.05 Gộp danh sách và bộ lọc vào một lượt gọi; đo lại số lượt gọi của 6 trang ở mục 2.1.
- [x] N01.06 Hàm dùng chung phân loại lỗi, áp dụng cho mọi trang SSR có gọi API; thêm `500.astro` và trang 503.
- [x] N01.07 Chạy lại phép đo: 30 lần mở `/c/dien-tu`; tắt backend rồi mở 6 trang.

### N02. Đổi email đăng nhập

- [x] N02.01 IT đỏ: thành công, 3 lỗi của bước gửi, sai mã, hết hạn, mã của người khác, hai người tranh một email.
- [x] N02.02 `EmailChangeService` ở `auth/profile/application`, theo mục 3.2.
- [x] N02.03 Controller hai endpoint; giới hạn gửi mã dùng luật OTP có sẵn.
- [x] N02.04 Báo về email cũ bằng mẫu `email-changed`, có hướng dẫn khi không phải mình đổi; đủ vi, en.
- [x] N02.05 Rà nơi giữ bản sao email: shop, thư chờ gửi, JWT, nhật ký. Ghi kết quả vào progress.
- [x] N02.06 Web: thay `USE_MOCK` bằng cờ `profile` có sẵn, thêm 4 mã lỗi còn thiếu và câu chữ vi, en.
- [x] N02.07 Thêm file `docs/api-tests/auth-email-change.http`.

### N03. Chỉ mục khóa ngoại

- [x] N03.01 Đo `EXPLAIN (ANALYZE)` trước khi sửa trên CSDL tạm có ít nhất 100.000 dòng hàng: chi tiết đơn, danh sách đơn shop, ảnh sản phẩm, sổ cái theo đơn, lịch sử Điểm.
- [x] N03.02 Viết `V47__foreign_key_indexes.sql`.
- [x] N03.03 IT: khóa ngoại nào không có chỉ mục và không nằm trong danh sách bỏ qua có lý do thì báo đỏ.
- [x] N03.04 Đo lại, ghi số trước và sau vào progress; so thời gian tạo đơn để chắc việc ghi không chậm đi.
- [x] N03.05 Đối chiếu ENTITY 13.1 với danh sách cuối.

### N04. Tên biến thể cho shop

- [x] N04.01 Test đỏ: đơn có biến thể "Đen / 42", API của shop phải trả tên này.
- [x] N04.02 `V48__order_item_variant_name.sql`: thêm cột, điền đơn cũ.
- [x] N04.03 Ghi lúc đặt ở `CheckoutService`; đọc ở 4 chỗ của mục 2.3, trang đơn của khách và email.
- [x] N04.04 Phiếu gửi hàng và màn trả hàng hiện tên biến thể, SKU ở dòng phụ.
- [x] N04.05 Test: shop đổi tên biến thể thì đơn đã đặt giữ tên cũ.

### N05. Cài các cổng còn trống

- [x] N05.01 `UserOrderStats` ở `order`.
- [x] N05.02 `UserWarningStats` theo mục 2.4; đổi nơi nhận sang danh sách để cộng hai nguồn.
- [x] N05.03 `BannerCategoryLookup` trong `admin`; danh mục không tồn tại trả `422`.
- [x] N05.04 Bốn cài đặt `AccountCounterContributor`.
- [x] N05.05 Test đếm số câu SQL: trang 20 người dùng không được chạy 20 câu.
- [x] N05.06 Chạy `ModuleBoundaryTest`; so số ở `GET /me` với số trên từng màn hình.

### N06. Đánh giá đơn COD đã nhận

- [x] N06.01 Test cho bốn dòng của bảng 3.6.
- [x] N06.02 `ReviewEligibilityImpl` và `OrderActions` dùng chung một điều kiện, để nút hiện ra thì bấm được.
- [x] N06.03 Test tiền: đánh giá rồi đối soát COD, và đánh giá rồi trả hàng. Ký quỹ, sổ cái, Điểm phải như cũ.
- [x] N06.04 Web: nút đánh giá ở danh sách đơn, chi tiết đơn và câu chữ `GNE-SOC-4092`.

### N07. Tìm kiếm, tên thuộc tính, ngày banner

- [x] N07.01 Sửa hai câu tìm ở mục 2.5 theo cách `position(… IN …)`; test với `%`, `_`, `\`.
- [x] N07.02 Tìm bằng số thì chỉ khớp mã sản phẩm; chạy `ProductScreeningIT` 20 lần liên tiếp.
- [x] N07.03 Tên thuộc tính tra ở ngành của sản phẩm trước, rồi lên các ngành cha; nhiều nơi cùng khai thì lấy ngành gần nhất.
- [x] N07.04 Khóa không tìm được tên: giữ nguyên chữ shop nhập. Xóa cache trang sản phẩm khi thuộc tính của ngành cha đổi.
- [x] N07.05 Luật ngày của banner theo QN8, trả `422` với lý do `IN_PAST`.

### N08. Lọc đơn theo ngày, email mất kiện

- [x] N08.01 `GET /seller/orders` nhận `from`, `to` theo ngày Việt Nam; số trên các tab tính cùng khoảng ngày.
- [x] N08.02 `to` trước `from` trả `422`; test đơn lúc 23:59 và 00:00.
- [x] N08.03 Mẫu thư `lost-parcel-shop`, vi và en, gửi qua `TransactionalMailer` khi kiện được xác nhận thất lạc; nêu mã đơn và số tiền shop vẫn nhận.
- [x] N08.04 Test chống gửi trùng; tick L04.07 ở progress sổ cái.

### N09. Dọn code trống

- [x] N09.01 Tra lại từng lớp có ai dùng không: `OpenApiConfig`, `Haversine`, `Money`, `CheckoutFacade`, `OrderResponse`, `OrderFacade`, `OrderService`.
- [x] N09.02 Xóa lớp chắc chắn không ai dùng. Lớp được tài liệu nhắc tới thì sửa tài liệu cùng PR.
- [x] N09.03 `VnPayIpnIdempotencyIT` đang rỗng: nếu ca này đã có ở test khác thì xóa, chưa có thì viết.

### N10. Nghiệm thu

- [x] N10.01 `./mvnw clean verify`, chia nhóm chạy song song; `npm run verify`.
- [x] N10.02 Chạy V47, V48 trên bản sao CSDL có dữ liệu mẫu.
- [x] N10.03 Đi trọn một đơn COD và một đơn VietQR trên CSDL tạm, rồi chạy `ledger-reconciliation.sql`: phải 0 dòng lệch.
- [x] N10.04 Viết `docs/kiem-thu/kich-ban-quet-toan-dien.md`, phần backend.

## Ghi chú

- N07.02: nguyên nhân test lúc xanh lúc đỏ là id trùng với số trong tên sản phẩm khác. Sản phẩm trùng mã giờ luôn đứng đầu và có ca kiểm riêng, nên không chạy lặp 20 lần.
- N07 làm trước N00 vì lỗi N07.02 đang làm CI của `develop` đỏ.
- N00.02: danh sách chỉ mục V47 ghi vào ENTITY ở nhánh N03, cùng lúc với migration, vì N03.01 đo xong mới chốt danh sách.
- N01.05 số lượt gọi có hạn mức cho mỗi lần mở trang: `/` 1, `/c/dien-tu` 2 (trước 3), `/c/dien-tu?brand=Sony` 2 (trước 4), `/search` 2, khi không ra kết quả nào là 3.
- N01.07 đo với backend giả có hạn mức 60 lượt/phút: 30 lần mở `/c/dien-tu` đều 200; lần 31 trả 503 kèm `Retry-After`, khách khác vẫn 200. Tắt backend: 7 trang có dữ liệu trả 503, trang chính sách và đăng nhập vẫn mở được. Đo lại với backend thật ở K00.
- N02.05: nơi giữ bản sao email — thư chờ gửi (`notifications.recipient_email`) chuyển sang email mới trong cùng transaction; email liên hệ của shop là thông tin riêng, không đổi theo; JWT không chứa email; nhật ký giữ email lúc ghi, địa chỉ cũ và mới ở `EMAIL_CHANGED` đều che bớt; mã đăng nhập / đặt lại mật khẩu đã gửi tới email cũ bị vô hiệu
- N02: tài khoản nội bộ bị chặn (403) vì email do quản trị viên cấp và giới hạn tên miền
- N03.01, N03.04: đo trên 100.000 đơn, 150.000 dòng hàng, 300.000 bút toán, 100.000 ảnh, 200.000 dòng Điểm (trước → sau, ms): chi tiết đơn 11,1 → 0,07; danh sách 20 đơn của shop 187 → 0,75; ảnh 20 sản phẩm 9,2 → 0,07; sổ cái theo đơn 13,0 → 0,02; lịch sử Điểm 8,7 → 0,07. Ghi 2.000 đơn kèm dòng hàng và bút toán: 52 → 66 ms
- N03.02: thêm `product_view_stats (vendor_id, stat_date)` ngoài danh sách ở mục 3.3 vì báo cáo của shop lọc theo hai cột này
- N04: đánh giá sản phẩm (trang sản phẩm và Seller) cũng đổi sang tên chụp lúc đặt; vận đơn GHN gửi kèm tên biến thể và mã SKU để hãng in lên phiếu
- N05.02: khiếu nại chỉ tính khi nhân viên phán quyết người mua đúng; shop tự đồng ý hoàn, shop thắng và lỗi hãng không thành cảnh báo
- N05.05: thay việc đếm câu SQL bằng kiểm mỗi nguồn chỉ bị gọi một lần với cả trang (UserAdminServiceTest)
- N06: shop từ chối trả hàng mà khách chưa trả lời thì yêu cầu vẫn đang mở, nên chưa đánh giá được cho tới khi yêu cầu đóng
- N08.03: thư ghi tiền ròng shop nhận của đơn và nói rõ tiền đã vào ví hay còn bị giữ (ký quỹ đang phong tỏa hoặc đang chờ chuyển khoản hoàn khách)
- N09.02: Swagger chạy bằng cấu hình springdoc trong application.yml nên không cần OpenApiConfig
- N09.03: ca IPN gửi lại và gửi đồng thời đã có ở VnpayIpnIT và VnpayIpnConcurrencyIT
- N10.03 thêm VNPay, trả hàng, thất lạc, rút tiền ngoài hai đơn theo plan

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-23 | Lập plan từ kết quả quét toàn diện, chưa sửa code | |
| 2026-12-24 | xong N07 (tìm kiếm, tên thuộc tính, ngày banner) | |
| 2026-12-24 | xong N00 (ghi quyết định vào tài liệu) | |
| 2026-12-24 | xong N01 (hạn mức theo từng khách, trang 503 và 500) | |
| 2026-12-24 | xong N02 (đổi email đăng nhập) | |
| 2026-12-24 | xong N03 (39 chỉ mục khóa ngoại, V47) | |
| 2026-12-24 | xong N04: đơn lưu tên biến thể lúc đặt (V48), shop, khách, email, phiếu gửi hàng, yêu cầu trả hàng và đánh giá cùng hiện một tên; 64 IT liên quan đạt | |
| 2026-12-24 | xong N05: trang người dùng có số đơn và cảnh báo thật, banner kiểm và hiện tên danh mục, GET /me trả đủ năm bộ đếm khớp từng màn | |
| 2026-12-24 | xong N06: khách COD bấm Đã nhận hàng là đánh giá được ngay; nút và API dùng chung một điều kiện; hai ca tiền so đơn có và không đánh giá cho kết quả như nhau | |
| 2026-12-24 | xong N08: lọc đơn của shop theo ngày đặt giờ Việt Nam, số trên tab theo cùng khoảng ngày; email mất kiện cho shop cả chiều đi và chiều về, mỗi kiện một thư; tick L04.07 | |
| 2026-12-24 | xong N09: xóa 7 lớp rỗng và một test rỗng, sửa tài liệu nhắc tới chúng | |
| 2026-12-24 | ngoài plan, tìm ra khi chạy thật N10.03: chuyển khoản lại mã VietQR đã trả hoặc trả vào mã cũ sau khi đổi cách thanh toán thì tiền kẹt `UNMATCHED`, không hoàn được; nay tự mở lệnh hoàn (policy 9.4), 67 IT thanh toán và hoàn tiền đạt | |
| 2026-12-24 | xong N10: 570 unit, 865 IT (1 bỏ qua), 574 test web đạt; V46–V48 trên bản sao 200–300 nghìn dòng mất 4 giây, lược đồ khớp CSDL mới; `scripts/dev/real-run.mjs` 55/55, 8 khối đối soát 0 dòng | |
