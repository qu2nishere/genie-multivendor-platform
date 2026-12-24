# TIẾN ĐỘ: TRANG CHÍNH SÁCH

| | |
|---|---|
| Plan | [plan_chinh_sach.md](./plan_chinh_sach.md) |
| Cập nhật | 2026-12-25 |
| Trạng thái | Đang làm (27/30) |

`[ ]` chưa làm · `[~]` đang làm · `[x]` xong · `[-]` bỏ, kèm lý do

## Tổng quan

| Giai đoạn | Nội dung | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---|---|---|---|---|---|
| CS01 | Trang người mua | 8 | 8 | | `docs/policy-pages-buyer` | Xong |
| CS02 | Trang giới thiệu và pháp lý | 7 | 7 | | `docs/policy-pages-company` | Xong |
| CS03 | Quy chế và Kênh Người bán | 8 | 8 | | `docs/policy-pages-seller` | Xong |
| CS04 | Phép kiểm trang chính sách | 3 | 3 | | `feature/policy-content-check` | Xong |
| CS05 | Đối chiếu phần pháp lý | 4 | 1 | | — | Đang làm |
| **Tổng** | | **30** | **27** | | | |

## Công việc

### CS01. Trang người mua

- [x] **CS01.01** `help-center` (dòng 16): bỏ 24/7, hotline, Live Chat góc phải, liên kết Facebook `href="#"`, thông báo đẩy qua ứng dụng, "Reconciliation", "PAID"
- [x] **CS01.02** `buying-guide` (dòng 23): bỏ "Cart Splitting", "Voucher Stacking", "soft lock", "Grand Total", "Search Bar", "SePay"
- [x] **CS01.03** `shipping` (dòng 30): bỏ "3PL", "SLA", "SHIPPED", "ShipsFrom", "Hub"
- [x] **CS01.04** `returns` (dòng 37): bỏ "3PL", "DOA", "FMCG", "SePay", "Arbitration"
- [x] **CS01.05** `warranty` (dòng 44): ghi rõ bảo hành do shop hoặc hãng thực hiện, Genie không có chức năng theo dõi bảo hành
- [x] **CS01.06** `consumer-protection` (dòng 51): "200%" thành 100%; bỏ "xóa hàng nghìn sản phẩm nhái mỗi ngày", "kho bạc Genie", hotline, 24/7. Mô tả đúng: AI đọc trước, người duyệt quyết định đăng bán
- [x] **CS01.07** `dispute-resolution` (dòng 58): thay "Hoàn tiền một phần" bằng "Hoàn tiền phần hàng bị trả"; shop im lặng 48 giờ thì tự đồng ý, **trừ** lý do lỗi vận chuyển phải chờ nhân viên xác nhận
- [x] **CS01.08** `cod` (dòng 126 trở đi), `vnpay-vietqr` (dòng 133): bỏ "SePay", "ký quỹ"; "huỷ" thành "hủy"

### CS02. Trang giới thiệu và pháp lý

- [x] **CS02.01** `about` (dòng 71): bỏ "hàng đầu Việt Nam", "hàng triệu người mua", "hàng trăm nghìn người bán", "1–3 ngày", "không cần giải thích", "Gấp đôi", ứng dụng điện thoại
- [x] **CS02.02** `careers` (dòng 78): dự án học tập không tuyển dụng, đăng tin tuyển là sai sự thật
- [x] **CS02.03** `terms` (dòng 85): tài khoản đăng ký bằng email, Google hoặc Zalo, không phải số điện thoại; bỏ "ứng dụng", "SePay"
- [x] **CS02.04** `privacy` (dòng 92): kiểm từng loại dữ liệu có thu thật không
- [x] **CS02.05** `cookie-policy` (dòng 99): hệ thống chỉ dùng cookie phiên đăng nhập, dấu đã đăng nhập, ngôn ngữ, cùng bộ nhớ trình duyệt cho giỏ, giao diện
- [x] **CS02.06** `intellectual-property` (dòng 106): chỉ nêu kênh khiếu nại có thật (email); mốc 24 giờ chỉ giữ nếu nhóm cam kết xử lý
- [x] **CS02.07** `shop-chinh-hang` (dòng 113): bỏ lặp "Shop Chính Hãng (Shop Chính Hãng)", "Đổi ý", shipper tận nhà, thẻ "Priority", "VAT đầy đủ"

### CS03. Quy chế và Kênh Người bán

- [x] **CS03.01** `marketplace-regulations` (dòng 146): bỏ cam kết 99,5%, 1800 xxxx, "điểm uy tín", "ứng dụng Genie"
- [x] **CS03.02** `prohibited-items` (dòng 153): bỏ trừ điểm; xử lý thật là từ chối, khóa sản phẩm, đình chỉ tài khoản
- [x] **CS03.03** `anti-fraud` (dòng 160): bỏ hệ thống nhiều lớp 24/7, phân tích hành vi, chargeback
- [x] **CS03.04** `advertising-policy` (dòng 166, 167): bỏ "(LazAds)" và toàn bộ phần quảng cáo trả phí
- [x] **CS03.05** `product-safety` (dòng 174): bỏ Push, SMS; thu hồi sản phẩm: nhân viên khóa sản phẩm và gửi thông báo sàn
- [x] **CS03.06** `seller-terms` (dòng 187): bỏ SLA 97%, 95%, 2%, 4.0, điểm uy tín, phạt hủy quá 3 lần
- [x] **CS03.07** `commission-rates` (dòng 194): "Gross Amount", "Net Amount" thành "Tiền hàng", "Shop thực nhận"
- [x] **CS03.08** `thanh-toan-dam-bao-vendor-policy` (dòng 201), `tax-policy` (dòng 208): sửa tên nút, "Seller Center", số 1900 xxxx

### CS04. Phép kiểm trang chính sách

- [x] **CS04.01** Test đọc mọi trang: không có `xxxx`, `href="#"`, `24/7`, `200%`, `LazAds`, `SePay`, `3PL`, `Push`, và các từ cấm của CU07
- [x] **CS04.02** Test so các con số với nguồn: 5.000₫, 1.000₫, 100.000₫, 85%, 50%, 48 giờ, 7 ngày, 15 phút, 3,5% đến 8%
- [x] **CS04.03** Mỗi trang có đúng một tiêu đề chính, bảng cuộn được ở 360 px, liên kết nội bộ mở được

### CS05. Đối chiếu phần pháp lý

- [~] **CS05.01** Dữ liệu cá nhân: trang ghi Nghị định 13/2023/NĐ-CP *(chờ người đọc văn bản gốc)*
- [~] **CS05.02** Thuế: trang ghi Thông tư 40/2021/TT-BTC *(chưa rõ NĐ 117 còn áp dụng phần khấu trừ)*
- [~] **CS05.03** Thương mại điện tử: trang dẫn "Luật Thương mại điện tử 2025 (hiệu lực từ 01/07/2026)" cùng Nghị định 52/2013. Kiểm tên, số hiệu, ngày hiệu lực *(chờ người đọc văn bản gốc)*
- [x] **CS05.04** Kết quả ghi vào BAO_CAO_HE_THONG_CHINH_SACH_HOP_DONG_PHAP_LY_v1.0.md kèm liên kết văn bản

## Bảng đối chiếu con số

| Trang | Con số | Nguồn | Khớp |
|---|---|---|---|
| help-center, shipping, seller-terms | Xác nhận 24 giờ; bàn giao 48 giờ; tự hủy sau 7 ngày trễ; báo trước 24 giờ | Policy tiền 10.7, bảng 14.1 | Có |
| help-center, buying-guide, vnpay-vietqr | Chờ thanh toán 15 phút | Bảng 14.1 (`reservation-ttl`) | Có |
| buying-guide, advertising-policy | Trần giảm 85%; Điểm tối đa 50% | Bảng 14.1 (`StackingEngine`) | Có |
| buying-guide, vnpay-vietqr, cod | VNPay từ 5.000₫; VietQR từ 1.000₫ | Policy thanh toán tối thiểu | Có |
| returns, dispute-resolution, terms | 7 ngày yêu cầu, 48 giờ mỗi lượt, 7 ngày gửi hàng trả | Policy tiền 10.1 | Có |
| returns, vnpay-vietqr | VNPay 3 - 15 ngày làm việc; VietQR, COD 3 ngày làm việc | Policy tiền 10.2 | Có |
| shipping, cod | Giao không thành công: shop quyết định trong 48 giờ | Policy tiền 10.5 | Có |
| consumer-protection, shop-chinh-hang | Hàng giả hoàn 100% phần khiếu nại | UC-SUP-03 | Có |
| commission-rates, seller-terms | Hoa hồng 3,5% đến 8%, mặc định 5%; ví dụ 346.350₫ | Bảng 14.1; test `policies.data.test.ts` | Có |
| seller-terms, thanh-toan-dam-bao | Rút từ 100.000₫; giữ tiền 7 ngày | Bảng 14.1 | Có |
| advertising-policy | Flash Sale giảm ít nhất 15% | `FlashSaleItem.meetsDiscountRule` | Có |
| cookie-policy | Phiên đăng nhập 7 ngày; ngôn ngữ 1 năm | `refresh-token-ttl`, `locale.ts` | Có |
| privacy | Hủy yêu cầu xóa tài khoản trong 30 ngày | `AccountDeletionService.GRACE_PERIOD` | Có |
| terms, seller-terms, anti-fraud | Đình chỉ 7 ngày, 30 ngày, không thời hạn | `UserAdminService.DURATIONS` | Có |

## Nhật ký

| Ngày | Việc | PR |
|---|---|---|
| 2026-12-24 | Lập plan, chưa sửa code | |
| 2026-12-25 | CS01: tách mỗi trang một tệp content/<slug>.html, viết lại tám trang người mua theo policy tiền và code; thêm mốc trễ bàn giao 7 ngày | |
| 2026-12-25 | CS02: viết lại sáu trang giới thiệu, pháp lý; bỏ trang Tuyển dụng (301 về Giới thiệu) và dòng "Ứng dụng di động sắp ra mắt" ở chân trang | |
| 2026-12-25 | CS03: viết lại tám trang quy chế và Người bán; bỏ quảng cáo trả phí, điểm uy tín, chỉ số phạt; điền bảng đối chiếu con số | |
| 2026-12-25 | CS05: tra văn bản hiện hành, ghi phần 14 báo cáo pháp lý; còn chờ người trong nhóm đọc văn bản gốc | |
| 2026-12-25 | CS04: test so 13 trang với hằng số backend, cấm chữ bịa và liên kết hỏng, Playwright kiểm một h1 và bảng cuộn ở 360 px; CI web chạy khi backend đổi | |
