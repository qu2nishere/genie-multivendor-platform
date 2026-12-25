# Từ điển chữ trên giao diện

Dùng khi viết chữ người dùng nhìn thấy: `web/src/i18n/`, email, thông báo trong ứng dụng, câu báo lỗi của backend, trang chính sách.
Tài liệu kỹ thuật và tên trong code giữ nguyên thuật ngữ gốc.

## 1. Một khái niệm, một tên

| Không dùng | Người mua | Người bán | Admin |
|---|---|---|---|
| Escrow, ký quỹ | Genie đang giữ tiền | Tiền Genie đang giữ | Tiền đang giữ |
| GMV, Gross | Không dùng | Doanh thu | Tổng giá trị đơn |
| Net | Không dùng | Shop thực nhận | Shop thực nhận |
| Commission | Không dùng | Phí hoa hồng | Phí hoa hồng |
| KYC, eKYC | Không dùng | Xác minh danh tính, hồ sơ xác minh | KYC |
| Vendor, Seller, nhà bán | Shop | Shop | Người bán, shop |
| Seller Center | Kênh Người bán | Kênh Người bán | Kênh Người bán |
| Admin Console, Admin Portal | Không dùng | Không dùng | Trang quản trị |
| 3PL, carrier, ĐVVC | Đơn vị vận chuyển | Đơn vị vận chuyển | Đơn vị vận chuyển |
| SKU | Phân loại | Mã phân loại (SKU) | Mã phân loại (SKU) |
| CK, ND, HSD, CTK, VĐ | Viết đủ chữ | Viết đủ chữ | Viết đủ chữ |
| CTR | Không dùng | Tỷ lệ bấm | Tỷ lệ bấm |
| RBAC | Không dùng | Không dùng | Phân quyền |
| Webhook, API, log, cổng (gateway) | Không dùng | Không dùng | Nói việc xảy ra: "ngân hàng báo tiền ra" |
| Mã quyền, mã trạng thái | Không dùng | Không dùng | Tên tiếng Việt; mã là chữ phụ khi cần tra cứu |

Chức danh nhân viên: Kiểm duyệt viên, Chăm sóc khách hàng, Nhân viên tài chính.

Thương hiệu: "Genie", "Điểm Genie" hoặc "Điểm" (không "Xu"), "Chính hãng" (không "Mall").

## 2. Cách viết

- Gọi tên theo việc người dùng làm, không theo cách hệ thống chạy.
- Báo lỗi nói hai điều: chuyện gì xảy ra, làm gì tiếp.
- Dấu thanh đặt ở nguyên âm đầu: khóa, hủy, xóa, hóa đơn, thỏa thuận, tùy chọn. Không viết "khoá", "huỷ", "tuỳ".
- "đăng nhập" không "login"; "tải lên" không "upload"; "ảnh cho điện thoại" không "ảnh mobile".
- Giờ ngày: `14:30, 24/12/2026`. Tiền: `1.250.000₫`. Luôn qua `shared/lib/format.ts`, không ghép tay.
- Không ghi cứng hạn, mức tiền, năm: lấy từ API hoặc tính lúc hiển thị.
- Màn Admin tài chính buộc phải dùng từ chuyên môn (sổ cái, bút toán, tất toán) thì có một dòng giải thích ở đầu trang.

## 3. Thêm từ mới

Thêm vào bảng mục 1 trước, rồi thêm từ bị cấm vào `RULES` của `scripts/check-wording.mjs` (chạy trong `npm run verify` và CI), rồi dùng cùng một tên ở mọi màn. Thêm khóa ở `vi.json` thì thêm luôn ở `en.json`.
