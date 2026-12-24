# File gọi API mẫu

Mỗi file là một chuỗi yêu cầu HTTP cho một nhóm chức năng, có cả ca đúng và ca sai. Mở bằng VS Code (extension **REST Client**) hoặc
IntelliJ, chạy từ trên xuống. Cần backend profile `local` và dữ liệu mẫu ([hướng dẫn chạy](../huong-dan-chay-local.md)), mật khẩu chung `Genie@123`.

- Khối có `# @name` tự chuyển token và id cho khối sau. File không có thì chép giá trị vào dòng `@tên = <…>`.
- Ngày viết bằng `{{$datetime …}}` để không hết hạn. Đừng ghi ngày cứng.
- Mỗi địa chỉ chỉ được đăng nhập 10 lần / phút: chạy nhiều file liền nhau mà gặp `429` thì chờ một phút.
- Danh sách đầy đủ API: [openapi.json](../openapi/openapi.json) hoặc Swagger `http://localhost:8080/swagger-ui.html`.

| File | Use case |
|---|---|
| [auth-account](auth-account.http) · [auth-email-change](auth-email-change.http) | UC-AUTH-01, 02, 03, 04, 06, 08, 09, 10, 11 |
| [vendor-registration](vendor-registration.http) · [vendor-kyc](vendor-kyc.http) · [admin-kyc](admin-kyc.http) | UC-VND-01, 02, 03 mở shop, KYC; UC-VND-04 duyệt hồ sơ |
| [vendor-settings](vendor-settings.http) · [vendor-pickup-address](vendor-pickup-address.http) | UC-VND-05, 07, 21 cài đặt shop, kho lấy hàng |
| [catalog-search](catalog-search.http) · [catalog-category](catalog-category.http) · [c1-product-listing](c1-product-listing.http) | UC-CAT-01, 02, 04 → 07, 09 → 16, 18 |
| [admin-commission-proposals](admin-commission-proposals.http) · [seller-search-and-campaigns](seller-search-and-campaigns.http) | UC-CAT-14, 17; tìm nhanh của shop, trang chiến dịch |
| [order-cart](order-cart.http) · [checkout-promotions](checkout-promotions.http) · [buyer-orders](buyer-orders.http) | UC-ORD-01, 04, 06 → 12 |
| [payments](payments.http) · [admin-finance](admin-finance.http) · [wallet](wallet.http) | UC-PAY-01, 03, 05, 06, 07; đòi hãng, tất toán, trả trùng; UC-VND-20, UC-ADM-04, 05 |
| [shipping](shipping.http) | UC-LOG-01, 02, 03, 15, 16 |
| [refunds](refunds.http) | UC-SUP-01 → 04 |
| [vouchers](vouchers.http) · [flash-sales](flash-sales.http) · [coins](coins.http) | UC-PRO-01 → 10 |
| [chat](chat.http) · [reviews](reviews.http) · [shop-follow](shop-follow.http) · [wishlist](wishlist.http) | UC-SOC-01 → 06, UC-VND-06, UC-AI-07, UC-CAT-08 |
| [notifications](notifications.http) | UC-NOT-01, 05 |
| [reports](reports.http) · [admin-audit-log](admin-audit-log.http) · [admin-banner](admin-banner.http) · [admin-staff-users](admin-staff-users.http) | UC-VND-08, 19; UC-ADM-01, 02, 03, 06, 07, 12 |

`kyc-contract/` là hợp đồng JSON giữa backend và AI Worker (test tự động đọc). `data/` là file CSV đối soát COD mẫu.
