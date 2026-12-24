# Kịch bản kiểm thử: sửa lỗi sau rà soát 2026-12-23

> Plan và tiến độ: [plan](../../plan/2026-12-23/ra-soat/plan_sua_loi_ra_soat.md) · [progress](../../plan/2026-12-23/ra-soat/progress_sua_loi_ra_soat.md)
> Chuẩn bị môi trường: [huong-dan-chay-local.md](../huong-dan-chay-local.md)

## 1. Chuẩn bị

| Nơi | Giá trị |
|---|---|
| `web/.env` | Dòng `PUBLIC_REAL_API` chép nguyên từ `web/.env.example`, rồi tắt và chạy lại `npm run dev`. Kiểm bằng `node scripts/check-api-flags.mjs`: không còn dòng cảnh báo |
| `.env` | `GENIE_SEED_DEMO=true`, `PAYMENT_MODE=stub`, `CARRIER_MODE=stub` |
| CSDL | Backend tự chạy `V46` khi khởi động. Nếu CSDL có mã nhật ký lạ thì `V46` dừng: chạy `SELECT DISTINCT action_type FROM system_logs` để xem trước |
| Tài khoản | Khách kiêm chủ shop TechZone `mai.tran@gmail.com`, Admin mẫu; mật khẩu `Genie@123` |

## 2. Ca thử tay

Cột **Lỗi** là số thứ tự ở mục 1 của plan. Cột **Kết quả** do người chạy điền.

| Mã | Lỗi | Vai | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-RS-01 | 1 | Admin | Mở lần lượt Giao dịch ngân hàng, Hàng thất lạc & đòi hãng, Tất toán; mở DevTools › Network | Mỗi màn gọi `localhost:8080/api/v1/admin/…`; số liệu khớp CSDL, không phải dữ liệu mẫu | Đạt 2026-12-24: 3 trang mở với backend thật, không lỗi API; chờ người bấm |
| TC-RS-02 | 2 | Admin | Tạo voucher sàn, phạm vi theo ngành, mở nhánh Điện tử, chỉ chọn một ngành con | Chọn được cả 3 cấp; câu xác nhận nêu đúng ngành con; mã không áp dụng cho ngành con khác của Điện tử | Chưa bấm với backend thật; cây 3 cấp có test Playwright trên dữ liệu mẫu |
| TC-RS-03 | 3 | Shop | Tạo voucher shop theo ngành | Cây có đủ cấp 1, 2, 3; chọn cấp 1 thì áp dụng cho mọi ngành bên dưới | Cây ngành hiện khi mở form với backend thật 2026-12-24; chờ người tạo mã |
| TC-RS-04 | 4 | Admin | Tạo voucher có 2 ngành loại trừ, lưu, mở sửa, thêm ngành thứ ba, lưu, mở lại | Còn đủ 3 ngành loại trừ | Đạt khi chạy script 2026-12-24 (`AD-6`); chờ người bấm |
| TC-RS-05 | 5 | Admin, shop | Chọn áp dụng một ngành con rồi loại trừ ngành cha của nó | Form không cho lưu; gọi thẳng API nhận `422`, lý do `OVERLAP` | Đạt khi chạy script 2026-12-24 (`AD-7`); chờ người bấm |
| TC-RS-06 | 6 | Admin | Danh mục: tạo, đổi tên, ẩn, xóa một ngành; sửa một thuộc tính. Mở Nhật ký hệ thống | Mỗi thao tác có một dòng, nêu người làm và giá trị cũ → mới | Đạt khi chạy script 2026-12-24 (`AD-4`); chờ người bấm |
| TC-RS-07 | 7 | Dev | `UPDATE system_logs SET ip_address = NULL WHERE id = 1;` rồi `DELETE FROM system_logs WHERE id = 1;` | Cả hai câu báo lỗi, dòng nhật ký còn nguyên | Đạt 2026-12-24 (`AD-5`) |
| TC-RS-08 | 8 | Admin | Hoa hồng › khối "Shop có mức riêng": đặt TechZone 3%, có lý do; thử 9%; sau đó bỏ mức riêng | 3% lưu được và shop nhận thông báo; 9% bị từ chối; bỏ mức riêng thì quay về hoa hồng theo ngành. Nhật ký hiện cũ → mới | Đạt khi chạy script 2026-12-24 (`AD-8`); chờ người bấm |
| TC-RS-09 | 8 | Khách, shop | Đặt một đơn trước và một đơn sau khi đổi mức ở TC-RS-08 | Đơn cũ giữ tỷ lệ cũ, đơn mới dùng 3% | Đạt khi chạy script 2026-12-24 (`AD-8`); chờ người bấm |
| TC-RS-10 | 9 | Khách, shop | Khách chấm 5 sao nhưng viết lời chê rõ (cần AI Worker thật). Shop mở Đánh giá › Cần chú ý | Đánh giá nằm trong tab, có nhãn "AI nhận thấy tiêu cực"; số trên tab bằng số dòng | Đạt khi chạy script 2026-12-24 (`CX-1` đến `CX-3`); chờ người bấm |
| TC-RS-11 | 10 | Shop, Admin | Shop gửi lệnh rút tiền. Admin mở Nhật ký hệ thống | Có dòng gửi yêu cầu rút tiền, đúng số tiền, không lộ số tài khoản đầy đủ | Đạt khi chạy script 2026-12-24 (`AD-12`); chờ người bấm |
| TC-RS-12 | 11 | Shop | Gõ vào ô tìm trên đầu trang Seller Center: mã đơn, tên khách không dấu, tên sản phẩm, SKU, ký tự `%` | Tối đa 5 đơn và 5 sản phẩm, chỉ của shop mình; `%` không ra cả danh sách; bấm vào mở đúng đơn / sản phẩm | Đạt khi chạy script 2026-12-24 (`AD-9`); chờ người bấm |
| TC-RS-13 | 11 | Khách | Mở `/c/dien-tu`, xem bộ lọc Thương hiệu | Thương hiệu đã xác minh có dấu tích, thương hiệu shop tự thêm thì không | Đạt khi xem bằng trình duyệt tự động 2026-12-24; chờ người bấm |
| TC-RS-14 | 11 | Khách, Admin | Mở `/campaign/sieu-sale-12-12`. Admin tạo voucher sàn mã `SALE1212`, tải lại; tắt mã, đợi 1 phút, tải lại | Lúc đầu không có vé; tạo mã thì vé hiện đúng mức giảm; tắt mã thì vé mất. Slug lạ trả trang "không tồn tại", mã 404. Dữ liệu mẫu không có hàng giảm từ 45% nên lưới ghi "0 sản phẩm" cho đến khi có | Đạt khi chạy script 2026-12-24 (`AD-10`, `AD-13`); chờ người bấm |
| TC-RS-15 | | Shop | Có đơn mới chưa xác nhận, nhìn menu Đơn hàng; xác nhận đơn, đợi 1 phút | Số trên menu bằng ô "chờ xác nhận" ở Tổng quan, giảm sau khi xác nhận | Số trên menu bằng ô ở Tổng quan 2026-12-24 (9 = 9); chưa thử phần giảm sau khi xác nhận |
| TC-RS-16 | | Mọi vai | Dùng phím Tab trong cây ngành dài của form voucher, khổ 360 px | Danh sách tự cuộn theo ô đang chọn, form không tràn ngang | Có test Playwright trên dữ liệu mẫu; chờ người bấm |

## 3. Phần đã có code từ trước, cũng chưa ai bấm tay

| Phần | Kịch bản |
|---|---|
| Trả hàng, hoàn tiền (UC-SUP-01 đến 04) | [kich-ban-2026-12-04-c8.md](kich-ban-2026-12-04-c8.md) |
| Rút tiền (UC-ADM-04, 05) | [kich-ban-2026-11-28-c9.md](kich-ban-2026-11-28-c9.md) |
| Sổ cái, 14 ca | [kich-ban-so-cai.md](kich-ban-so-cai.md) |

## 4. Còn nợ

| Việc | Ghi chú |
|---|---|
| Đổi email đăng nhập (UC-AUTH-08) | Đã làm 2026-12-24 (N02): API thật theo cờ `profile`; kịch bản ở `kich-ban-quet-toan-dien.md` |
| Voucher cũ có ngành áp dụng bị loại trừ hết | Liệt kê bằng `scripts/sql/voucher-dead-categories.sql`, sửa tay từng mã |
| Shop đang có hoa hồng riêng trên 8% | Giữ nguyên theo Q4; lần sửa sau phải nằm trong 0–8% |
| Tìm ở hàng chờ kiểm duyệt sản phẩm (Admin) | Đã sửa 2026-12-24 (N07): `%`, `_` là ký tự thường |
