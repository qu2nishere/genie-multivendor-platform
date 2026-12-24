# PLAN BACKEND VÀ DỮ LIỆU

| | |
|---|---|
| **Ngày lập** | 2026-12-23 |
| **Nguồn chuẩn** | [API_SPEC.md](../../../docs/Document/document/API_SPEC.md), [ENTITY.md](../../../docs/Document/diagrams/ClassDiagram/ENTITY.md), [Usecase.md](../../../docs/Document/diagrams/UseCaseDiagram/Usecase.md) |
| **Theo dõi** | [progress_backend.md](./progress_backend.md) |
| **Mục lục bộ plan** | [README.md](./README.md) |
| **Phạm vi** | `server-spring`, migration, phần gọi API phía máy chủ của `web`, tài liệu của các thay đổi này |
| **Ngoài phạm vi** | Thông báo giảm giá, ứng dụng di động, use case mới |
| **Tổng** | 54 task, 11 giai đoạn, 11 PR |
| **Trạng thái** | Đã chốt mục 4 theo đề xuất (2026-12-23), chưa làm |

Viết tắt: `BE/` = `server-spring/src/main/java/com/genie/` · `BT/` = `server-spring/src/test/java/com/genie/` · `DB/` = `server-spring/src/main/resources/db/migration/` · `WEB/` = `web/src/`.

## 1. Tóm tắt

| # | Lỗi | Hậu quả | Giai đoạn |
|---|---|---|---|
| 1 | Web gọi API thay khách nhưng không gửi địa chỉ của khách | Mọi khách chung hạn mức 60 lượt/phút. Đo thật: mở `/c/dien-tu` 30 lần thì 10 lần cuối trả lỗi 500 | N01 |
| 2 | Lỗi backend bị hiểu nhầm | `/c/…`, `/shop/…`, `/campaign/…` báo 404; `/`, `/search`, `/p/…` trả 500 với trang trắng | N01 |
| 3 | Thiếu `POST /me/email-change-requests` | Khách bấm đổi email thì báo "Có lỗi xảy ra" (UC-AUTH-08) | N02 |
| 4 | Khoảng 55 khóa ngoại chưa có chỉ mục | Đơn hàng, sổ cái, ảnh sản phẩm phải quét cả bảng, càng nhiều dữ liệu càng chậm | N03 |
| 5 | Màn đơn của shop đọc `sku_snapshot` | Người đóng gói thấy mã SKU thay vì "Đen / 42" | N04 |
| 6 | Bốn cổng dữ liệu chưa ai cài | Số đơn, Cảnh báo, tên danh mục banner, bộ đếm ở `GET /me` luôn trống hoặc bằng 0 | N05 |
| 7 | Đánh giá đòi đơn `COMPLETED` | Khách COD bấm "Đã nhận hàng" rồi vẫn phải đợi hãng nộp tiền mới đánh giá được | N06 |
| 8 | Hai câu tìm ghép chữ thẳng vào `LIKE` | Gõ `%` ra cả danh sách; tìm theo id khớp nhầm tên, làm một test lúc xanh lúc đỏ | N07 |
| 9 | Tên thuộc tính chỉ tra ở đúng ngành của sản phẩm | Thuộc tính khai ở ngành cha không ra tên, trang hiện `size`, `material` | N07 |
| 10 | Banner không chặn ngày đã qua | Tạo được banner hết hạn ngay khi lưu | N07 |
| 11 | Shop không lọc được đơn theo ngày; mất kiện không có email cho shop | Khó tra đơn cũ; shop dễ bỏ sót | N08 |
| 12 | Còn 7 lớp trống và một file test rỗng | Người mới tưởng đã có chức năng | N09 |

**Đã soát và đúng:** trình duyệt gọi thẳng API thì được tính riêng từng địa chỉ; các câu tìm còn lại đã xử lý ký tự đặc biệt; đối soát sổ cái sau khi chạy thử một đơn trọn vòng không lệch đồng nào.

| Giai đoạn | Nội dung | Phụ thuộc | Migration |
|---|---|---|---|
| N00 | Sửa tài liệu cho các quyết định | | |
| N01 | Hạn mức theo từng khách, trang lỗi đúng nghĩa | | |
| N02 | Đổi email đăng nhập | N00 | |
| N03 | Chỉ mục khóa ngoại | N00 | V47 |
| N04 | Tên biến thể cho shop | N00 | V48 |
| N05 | Cài các cổng còn trống | N00 | |
| N06 | Đánh giá đơn COD đã nhận | N00 | |
| N07 | Tìm kiếm, tên thuộc tính, ngày banner | | |
| N08 | Lọc đơn theo ngày, email mất kiện | N00 | |
| N09 | Dọn code trống | N02 đến N08 | |
| N10 | Nghiệm thu | Tất cả | |

## 2. Nguyên nhân trong code

### 2.1 Hạn mức dùng chung (lỗi 1, 2)

- `BE/catalog/search/api/PublicProductSearchController.java:39` đặt 60 lượt/phút, khóa `rl:search:{ip}`. `PublicSearchController` dùng chung khóa này.
- [server-http.ts](../../../web/src/shared/api/server-http.ts) không gửi địa chỉ khách, nên backend chỉ thấy địa chỉ của máy chạy web.
- Backend đã đọc `X-Forwarded-For` khi người gọi nằm trong mạng nội bộ, và nginx đã đặt header này. Chỉ thiếu đoạn web gửi tiếp sang backend.
- Mỗi lần mở trang tốn nhiều lượt gọi: `/` 2, `/search` 2, `/shop/5` 2, `/c/dien-tu` 3, `/c/…?brand=` 4. Một phần do `scopeFacets` trong [product.api.ts](../../../web/src/features/product/infrastructure/product.api.ts) gọi riêng để lấy bộ lọc.
- `/c/[slug].astro`, `/shop/[id].astro`, `/campaign/[slug].astro` bắt mọi lỗi rồi trả 404. Chưa có `pages/500.astro`.

### 2.2 Đổi email (lỗi 3)

Đã có sẵn: `OtpPurpose.EMAIL_CHANGE`, `AuditAction.EMAIL_CHANGED`, mẫu thư `email-changed`, mã lỗi `GNE-AUTH-4094`, `4095`, `4224`, đặc tả ở API_SPEC 3.2, màn hình `EmailChangeModal.tsx`. Còn thiếu controller và service. Web dùng thẳng `USE_MOCK` nên phép kiểm cờ không thấy; `error-codes.ts` thiếu `GNE-AUTH-4095`, `4096`, `4097`, `4224`.

### 2.3 Tên biến thể (lỗi 5)

`order_items` không lưu tên biến thể. Phía khách tra qua `VariantFacade`; phía shop đọc `sku_snapshot` ở `SellerOrderQuery.java:76`, `OrderRefundFacade.java:72` và `RefundQueries.java:160, 283`.

### 2.4 Cổng chưa cài (lỗi 6)

| Cổng | Nơi khai báo | Nơi cài được mà không tạo vòng phụ thuộc |
|---|---|---|
| `UserOrderStats` | `admin/users` | `order` (thêm cạnh `order → admin`) |
| `UserWarningStats` | `admin/users` | Phần khiếu nại ở `support`. Phần đánh giá: `admin` gọi facade của `social`, vì `social → admin` sẽ tạo vòng |
| `BannerCategoryLookup` | `admin/banner` | Cài ngay trong `admin` bằng `CategoryFacade`, vì `catalog → admin` sẽ tạo vòng |
| `AccountCounterContributor` | `auth/profile` | `order`, `notification`, `social`, `promotion` |

### 2.5 Các lỗi còn lại

- **Tên thuộc tính:** `ProductDetailService.specs()` lọc `category_id = ?`, trong khi dữ liệu mẫu khai `size`, `material` ở ngành gốc.
- **Tìm kiếm:** `ModerationQueueService.java:141` và `PlatformNotificationQueryService.java:86`. Test bị ảnh hưởng: `ProductScreeningIT.case12`.
- **Đánh giá:** `ReviewEligibilityImpl.java` chỉ xét `status = 'COMPLETED'`; `OrderActions.java` chỉ trả nút `REVIEW` ở trạng thái đó.
- **Mất kiện:** task L04.07 của plan sổ cái còn dở, mới có thông báo trong ứng dụng.

## 3. Thiết kế sau khi sửa

### 3.1 Hạn mức theo từng khách

```
Trình duyệt → nginx (ghi X-Forwarded-For) → web SSR → backend
                                             └ gửi tiếp nguyên chuỗi, không thêm bớt
```

- `middleware.ts` mở rộng bộ nhớ theo request đang dùng cho ngôn ngữ: `{ locale, forwardedFor }`.
- `http.ts` tự gắn header khi chạy ở máy chủ, vì nhiều feature không đi qua `server-http.ts`. Không có chuỗi (máy dev, không qua nginx) thì gửi địa chỉ của kết nối. Web **không tự chọn** địa chỉ nào là của khách; backend giữ việc đó để khách không giả được địa chỉ.
- Trong một lần dựng trang, hai khối gọi cùng một địa chỉ thì chỉ gọi backend một lần. Mục tiêu: trang danh mục tối đa 2 lượt gọi tới hai API có hạn mức.

| Backend trả về | Trang trả về |
|---|---|
| 404 | 404, trang "không tìm thấy" |
| 429 | 503 kèm `Retry-After`, trang "Đang có nhiều lượt truy cập, thử lại sau ít giây" |
| 5xx, hết giờ, mất kết nối | 503, trang "Hệ thống đang bận", có nút thử lại |
| Lỗi trong code web | `500.astro`, có đầu trang và nút về trang chủ |

Trang 503 và 500 không được gọi API, nếu không sẽ lỗi lần nữa.

### 3.2 Đổi email

| Bước | Xử lý |
|---|---|
| `POST /me/email-change-requests` | Chuẩn hóa chữ thường. Trùng email hiện tại → `4224`; đã có người dùng → `4094`; chưa có mật khẩu → `4095`. Gửi mã tới email **mới** |
| `POST …/{challenge_id}/confirm` | Kiểm mã, khóa dòng `users`, kiểm trùng lần nữa, ghi email mới và `email_verified` |
| Cùng transaction | Ghi nhật ký `EMAIL_CHANGED`, che bớt địa chỉ cũ và mới |
| Sau khi lưu | Báo về email **cũ**, thu hồi các phiên khác, giữ phiên đang dùng |

Hai người xác nhận cùng một email: chỉ mục `uk_users_email_lower` chặn người sau, trả `4094`. Liên kết Google không đổi vì nhận diện bằng `sub`. Phải rà các nơi đang giữ bản sao email, gồm email của shop và thư đang chờ gửi.

### 3.3 Chỉ mục khóa ngoại (V47)

Chỉ thêm cho khóa có câu truy vấn hoặc bước xóa cần tới. Cột cho phép trống dùng chỉ mục một phần `WHERE … IS NOT NULL`.

| Nhóm | Cột |
|---|---|
| Đơn và kho | `order_items(order_id)`, `order_items(product_variant_id)`, `orders(checkout_session_id)`, `checkout_sessions(user_id)`, `stock_reservations(order_id)`, `stock_reservations(product_variant_id)`, `cart_items(product_variant_id)`, `order_discounts(voucher_id)` |
| Tiền | `financial_ledger(order_id)`, `financial_ledger(vendor_id)`, `payment_transactions(order_id)`, `payment_refunds(payment_transaction_id)`, `payment_refunds(customer_id)`, `coin_transactions(user_id)`, `withdrawal_requests(wallet_transaction_id)` |
| Danh mục | `product_images(product_id)`, `product_images(variant_id)`, `products(brand_id)`, `categories(parent_id)`, `user_wishlists(product_id)` |
| Khuyến mãi | `voucher_usages(order_id)`, `voucher_usages(user_id)`, `user_vouchers(voucher_id)`, `voucher_products(product_id)`, `voucher_categories(category_id)`, `voucher_excluded_products(product_id)`, `voucher_excluded_categories(category_id)`, `flash_sale_items(product_id)`, `flash_sale_purchases(campaign_id)`, `flash_sale_purchases(product_variant_id)`, `flash_sale_purchases(user_id)` |
| Còn lại | `shop_follows(vendor_id)`, `messages(sender_id)`, `product_reviews(customer_id)`, `review_reports(reporter_id)`, `refund_request_items(order_item_id)`, `refund_requests(requested_by_user_id)`, `staff_permissions(staff_user_id)` |

Bỏ qua các cột chỉ để tra cứu như `created_by`, `approved_by_admin_id`, `granted_by_admin_id`. N03.01 đo `EXPLAIN` rồi mới chốt danh sách cuối.

### 3.4 Tên biến thể (V48)

Thêm `order_items.variant_name_snapshot VARCHAR(255)`, cho phép trống. Đơn mới lưu tên lúc đặt. Đơn cũ được điền từ `product_variants.variant_name`; nếu shop đã đổi tên thì đơn cũ mang tên hiện tại, và ENTITY phải ghi rõ điều này. Thiếu cả hai thì hiện SKU. API vẫn trả SKU ở trường riêng vì shop cần nó để lấy hàng.

### 3.5 Bộ đếm

| Số | Cách tính |
|---|---|
| Số đơn | Đơn khách đã đặt, không tính đơn `CANCELLED` |
| Cảnh báo của khách | Số đánh giá bị nhân viên ẩn |
| Cảnh báo của shop | Số khiếu nại bị phân xử shop có lỗi |
| `cart_items` | Số dòng trong giỏ |
| `unread_notifications` | Chỉ đếm `channel = 'IN_APP'`, vì bảng này chứa cả thư chờ gửi |
| `unread_chats`, `following_shops`, `available_vouchers` | Dùng lại đúng câu đếm của từng màn hình |

Cổng của trang người dùng nhận cả danh sách id và chạy một câu cho cả trang.

### 3.6 Đánh giá đơn COD

| Trạng thái | Đánh giá được? |
|---|---|
| `COMPLETED` | Có, như hiện nay |
| Đã giao, khách đã bấm "Đã nhận hàng", không có yêu cầu trả hàng đang mở | **Có, mới thêm** |
| Đã giao, khách chưa bấm | Không |
| Đang trả hàng, đã hủy, đã hoàn | Không |

Việc này không đụng tới tiền của đơn. Khách vẫn trả hàng được trong 7 ngày; 50 Điểm thưởng ảnh không thu hồi, giống luật đang có.

## 4. Quyết định đã chốt

| # | Câu hỏi | Chốt | Đã cân nhắc |
|---|---|---|---|
| QN1 | Sửa hạn mức cách nào? | Gửi địa chỉ khách và giảm số lượt gọi, giữ 60/phút | Tăng hạn mức: bot dùng chung vẫn chặn được khách thật |
| QN2 | Đổi email xong có đăng xuất thiết bị khác? | Có, giữ phiên đang dùng | Giữ hết: nếu bị chiếm tài khoản thì kẻ kia vẫn còn phiên |
| QN3 | Thêm hết 55 chỉ mục? | Chỉ cột có truy vấn hoặc bước xóa dùng tới, khoảng 38 cột | Thêm hết: ghi chậm hơn mà không ai đọc |
| QN4 | Tạo chỉ mục có khóa bảng? | Tạo thường trong transaction vì dữ liệu còn nhỏ | `CONCURRENTLY`: phải tách khỏi transaction, lỗi giữa chừng để lại chỉ mục hỏng |
| QN5 | Tên biến thể lấy từ đâu? | Lưu vào dòng hàng lúc đặt | Tra lúc xem: shop đổi tên thì đơn cũ đổi theo |
| QN6 | Đơn COD đánh giá khi nào? | Ngay khi khách xác nhận đã nhận | Đợi đối soát: có thể mất nhiều ngày |
| QN7 | "Cảnh báo" đếm gì? | Đánh giá bị ẩn và khiếu nại shop thua | Lập bảng vi phạm riêng: vượt phạm vi |
| QN8 | Sửa banner đang chạy có bị chặn ngày bắt đầu đã qua? | Chỉ chặn khi tạo mới hoặc khi đổi chính ngày đó. Bắt đầu sớm nhất là hôm nay (không bắt buộc sau giờ hiện tại, để tạo được banner chạy ngay); kết thúc phải ở tương lai | Luôn chặn: không sửa được banner đang chạy |

## 5. Công việc

### N00. Sửa tài liệu cho các quyết định

**Nhánh** `docs/full-scan-decisions` · **PR** `docs(api): record decisions from the full scan`

- **N00.01** API_SPEC: 0.11 ghi hạn mức tính theo địa chỉ khách, kể cả khi web gọi thay; 3.2 thêm việc thu hồi phiên; `GNE-SOC-4092` theo mục 3.6; 10.3 thêm `from`, `to`, `sku`; 11.13 định nghĩa hai cột đếm; 11.16 luật ngày của banner.
- **N00.02** ENTITY: cột `variant_name_snapshot`, danh sách chỉ mục V47, câu "sau khi đơn `COMPLETED`" ở phần đánh giá.
- **N00.03** Usecase: UC-AUTH-08, UC-SOC-03, UC-ADM-03, UC-ADM-12, UC-LOG-01.
- **N00.04** LLD và Document_Vi: dòng `GNE-SOC-4092`, luồng đổi email.

**Xong khi:** đọc tài liệu là biết code sắp đổi thế nào, không còn chỗ mâu thuẫn.

### N01. Hạn mức theo từng khách, trang lỗi đúng nghĩa

**Nhánh** `bugfix/ssr-client-address` · **PR** `fix(web): forward visitor address on server-side requests`

- **N01.01** Test đỏ: hai khách khác địa chỉ, một người dùng hết 60 lượt thì người kia vẫn xem được.
- **N01.02** `middleware.ts` giữ `{ locale, forwardedFor }`; test hai request song song không lẫn nhau.
- **N01.03** `server-http.ts` gắn `X-Forwarded-For`. Trình duyệt không bao giờ gửi header này.
- **N01.04** Test backend: chuỗi nhiều địa chỉ, khách tự khai địa chỉ giả, người gọi ngoài mạng tin cậy.
- **N01.05** Gộp danh sách và bộ lọc vào một lượt gọi; đo lại số lượt gọi của 6 trang ở mục 2.1.
- **N01.06** Hàm dùng chung phân loại lỗi, áp dụng cho mọi trang SSR có gọi API; thêm `500.astro` và trang 503.
- **N01.07** Chạy lại phép đo: 30 lần mở `/c/dien-tu`; tắt backend rồi mở 6 trang.

**Xong khi:** hai khách không ảnh hưởng nhau; tắt backend thì không trang nào báo "không tìm thấy" hay trắng.

### N02. Đổi email đăng nhập

**Nhánh** `feature/email-change` · **PR** `feat(auth): add sign-in email change`

- **N02.01** IT đỏ: thành công, 3 lỗi của bước gửi, sai mã, hết hạn, mã của người khác, hai người tranh một email.
- **N02.02** `EmailChangeService` ở `auth/profile/application`, theo mục 3.2.
- **N02.03** Controller hai endpoint; giới hạn gửi mã dùng luật OTP có sẵn.
- **N02.04** Báo về email cũ bằng mẫu `email-changed`, có hướng dẫn khi không phải mình đổi; đủ vi, en.
- **N02.05** Rà nơi giữ bản sao email: shop, thư chờ gửi, JWT, nhật ký. Ghi kết quả vào progress.
- **N02.06** Web: thay `USE_MOCK` bằng cờ `profile` có sẵn, thêm 4 mã lỗi còn thiếu và câu chữ vi, en.
- **N02.07** Thêm file `docs/api-tests/auth-email-change.http`.

**Xong khi:** đổi email trên giao diện, đăng nhập lại bằng email mới; email cũ nhận được thư báo.

### N03. Chỉ mục khóa ngoại

**Nhánh** `feature/foreign-key-indexes` · **PR** `perf(db): index foreign keys used by queries`

- **N03.01** Đo `EXPLAIN (ANALYZE)` trước khi sửa trên CSDL tạm có ít nhất 100.000 dòng hàng: chi tiết đơn, danh sách đơn shop, ảnh sản phẩm, sổ cái theo đơn, lịch sử Điểm.
- **N03.02** Viết `V47__foreign_key_indexes.sql`.
- **N03.03** IT: khóa ngoại nào không có chỉ mục và không nằm trong danh sách bỏ qua có lý do thì báo đỏ.
- **N03.04** Đo lại, ghi số trước và sau vào progress; so thời gian tạo đơn để chắc việc ghi không chậm đi.
- **N03.05** Đối chiếu ENTITY 13.1 với danh sách cuối.

**Xong khi:** 5 câu truy vấn trên dùng chỉ mục, không còn quét cả bảng.

### N04. Tên biến thể cho shop

**Nhánh** `bugfix/seller-variant-name` · **PR** `fix(order): show variant name to sellers`

- **N04.01** Test đỏ: đơn có biến thể "Đen / 42", API của shop phải trả tên này.
- **N04.02** `V48__order_item_variant_name.sql`: thêm cột, điền đơn cũ.
- **N04.03** Ghi lúc đặt ở `CheckoutService`; đọc ở 4 chỗ của mục 2.3, trang đơn của khách và email.
- **N04.04** Phiếu gửi hàng và màn trả hàng hiện tên biến thể, SKU ở dòng phụ.
- **N04.05** Test: shop đổi tên biến thể thì đơn đã đặt giữ tên cũ.

**Xong khi:** shop, khách, email và phiếu gửi hàng cùng hiện một tên.

### N05. Cài các cổng còn trống

**Nhánh** `feature/account-and-user-counters` · **PR** `feat(admin): fill user and account counters`

- **N05.01** `UserOrderStats` ở `order`.
- **N05.02** `UserWarningStats` theo mục 2.4; đổi nơi nhận sang danh sách để cộng hai nguồn.
- **N05.03** `BannerCategoryLookup` trong `admin`; danh mục không tồn tại trả `422`.
- **N05.04** Bốn cài đặt `AccountCounterContributor`.
- **N05.05** Test đếm số câu SQL: trang 20 người dùng không được chạy 20 câu.
- **N05.06** Chạy `ModuleBoundaryTest`; so số ở `GET /me` với số trên từng màn hình.

**Xong khi:** người có 3 đơn hiện 3, và `GET /me` khớp với giỏ, chuông, chat.

### N06. Đánh giá đơn COD đã nhận

**Nhánh** `feature/cod-review-after-receipt` · **PR** `feat(social): allow reviews after cod receipt`

- **N06.01** Test cho bốn dòng của bảng 3.6.
- **N06.02** `ReviewEligibilityImpl` và `OrderActions` dùng chung một điều kiện, để nút hiện ra thì bấm được.
- **N06.03** Test tiền: đánh giá rồi đối soát COD, và đánh giá rồi trả hàng. Ký quỹ, sổ cái, Điểm phải như cũ.
- **N06.04** Web: nút đánh giá ở danh sách đơn, chi tiết đơn và câu chữ `GNE-SOC-4092`.

**Xong khi:** khách COD bấm "Đã nhận hàng" rồi đánh giá được ngay.

### N07. Tìm kiếm, tên thuộc tính, ngày banner

**Nhánh** `bugfix/search-escape-and-labels` · **PR** `fix(catalog): escape search input and resolve attribute names`

- **N07.01** Sửa hai câu tìm ở mục 2.5 theo cách `position(… IN …)`; test với `%`, `_`, `\`.
- **N07.02** Gõ mã sản phẩm thì đúng mã đứng đầu, sau đó mới tới tên có chứa dãy số đó; test dựng sẵn ca nhầm thay vì chạy lặp để cầu may.
- **N07.03** Tên thuộc tính tra ở ngành của sản phẩm trước, rồi lên các ngành cha; nhiều nơi cùng khai thì lấy ngành gần nhất.
- **N07.04** Khóa không tìm được tên: giữ nguyên chữ shop nhập. Xóa cache trang sản phẩm khi thuộc tính của ngành cha đổi.
- **N07.05** Luật ngày của banner theo QN8, trả `422` với lý do `IN_PAST`.

**Xong khi:** trang giày hiện "Kích cỡ", "Chất liệu"; gõ `%` không ra cả danh sách.

### N08. Lọc đơn theo ngày, email mất kiện

**Nhánh** `feature/seller-order-dates-and-lost-mail` · **PR** `feat(order): filter seller orders by date and mail lost parcels`

- **N08.01** `GET /seller/orders` nhận `from`, `to` theo ngày Việt Nam; số trên các tab tính cùng khoảng ngày.
- **N08.02** `to` trước `from` trả `422`; test đơn lúc 23:59 và 00:00.
- **N08.03** Mẫu thư `lost-parcel-shop`, vi và en, gửi qua `TransactionalMailer` khi kiện được xác nhận thất lạc; nêu mã đơn và số tiền shop vẫn nhận.
- **N08.04** Test chống gửi trùng; tick L04.07 ở progress sổ cái.

**Xong khi:** shop lọc được đơn theo ngày và nhận đúng một email cho mỗi kiện mất.

### N09. Dọn code trống

**Nhánh** `chore/remove-empty-skeletons` · **PR** `chore(common): remove unused skeletons`

- **N09.01** Tra lại từng lớp có ai dùng không: `OpenApiConfig`, `Haversine`, `Money`, `CheckoutFacade`, `OrderResponse`, `OrderFacade`, `OrderService`.
- **N09.02** Xóa lớp chắc chắn không ai dùng. Lớp được tài liệu nhắc tới thì sửa tài liệu cùng PR.
- **N09.03** `VnPayIpnIdempotencyIT` đang rỗng: nếu ca này đã có ở test khác thì xóa, chưa có thì viết.

**Xong khi:** không còn lớp nào chỉ có vỏ; build và ArchUnit xanh.

### N10. Nghiệm thu

**Nhánh** `feature/backend-scan-acceptance` · **PR** `test(order): cover backend scan fixes end to end`

- **N10.01** `./mvnw clean verify`, chia nhóm chạy song song; `npm run verify`.
- **N10.02** Chạy V47, V48 trên bản sao CSDL có dữ liệu mẫu.
- **N10.03** Đi trọn một đơn COD và một đơn VietQR trên CSDL tạm, rồi chạy `ledger-reconciliation.sql`: phải 0 dòng lệch.
- **N10.04** Viết `docs/kiem-thu/kich-ban-quet-toan-dien.md`, phần backend.

**Xong khi:** mọi test xanh, sổ cái không lệch.

## 6. Rủi ro

| Rủi ro | Cách giảm |
|---|---|
| Khách giả `X-Forwarded-For` để né hạn mức | Backend chỉ tin chuỗi do máy trong mạng nội bộ gửi và đọc từ phải sang; có test N01.04 |
| V47 khóa bảng lúc triển khai | Chạy lúc ít khách; đo thời gian ở N10.02 |
| V48 điền tên hiện tại cho đơn cũ | Ghi rõ trong ENTITY; API vẫn trả SKU để đối chiếu |
| Cạnh phụ thuộc mới tạo vòng | Bảng 2.4 đã tính trước; `ModuleBoundaryTest` chặn |
| Đổi email rồi mất quyền vào tài khoản | Mã phải gửi tới email mới trước khi đổi; email cũ được báo |
