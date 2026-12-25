# Kịch bản toàn diện: Quản trị sàn (ADM)

Phạm vi: UC-ADM-01 đến 07, 12.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: bốn tài khoản nhân viên mẫu `yen.dh` (Admin), `phat.nt` (Kiểm duyệt viên), `linh.tm` (Nhân viên tài chính), `truc.ht` (Chăm sóc khách hàng), đuôi `@genie.example`; hai email mới để mời; một shop có số dư trên 300.000đ.

## UC-ADM-01 — Nhân viên và lời mời

Nơi thao tác: `/admin/staff`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM01-01 | Chính | Mời nhân viên, mở liên kết, nhập mã, đặt mật khẩu | Vào Admin với đúng quyền; trạng thái "Hoạt động" | ☐ |
| TC-ADM01-02 | Chính | Chọn từng chức danh | Bộ quyền gợi ý đổi theo; sửa trước khi gửi được | ☐ |
| TC-ADM01-03 | Sai dữ liệu | Email đã có tài khoản (khách, nhân viên) | `GNE-ADM-4091` | ☐ |
| TC-ADM01-04 | Biên | Email ngoài tên miền cho phép khi đã cấu hình | `GNE-ADM-4221` | ☐ |
| TC-ADM01-05 | Hết hạn | Mở liên kết sau 48 giờ | `GNE-AUTH-4103`; danh sách ghi "Lời mời hết hạn" | ☐ |
| TC-ADM01-06 | Chính | Gửi lại lời mời | Liên kết cũ hết dùng được, liên kết mới tính lại 48 giờ | ☐ |
| TC-ADM01-07 | Sai dữ liệu | Gửi lại cho người đã kích hoạt | `GNE-ADM-4093` | ☐ |
| TC-ADM01-08 | Đồng thời | Mở liên kết ở hai tab, kích hoạt cả hai | Chỉ lần đầu có hiệu lực | ☐ |
| TC-ADM01-09 | Sai dữ liệu | Tự xóa mình; xóa Admin cuối cùng | `GNE-ADM-4092` | ☐ |
| TC-ADM01-10 | Chính | Xóa nhân viên đang mở Admin | Bị đẩy ra ngay; nhật ký cũ của người đó còn tên | ☐ |
| TC-ADM01-11 | Quyền | Nhân viên thường mở `/admin/staff` | Màn không có quyền; API 403 | ☐ |
| TC-ADM01-12 | Chính | Nhân viên được mời thử đăng nhập trước khi kích hoạt | Không vào được, câu báo không lộ thông tin nội bộ | ☐ |

## UC-ADM-02 — Phân quyền

Nơi thao tác: `/admin/staff`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM02-01 | Chính | Bỏ quyền rút tiền của Nhân viên tài chính đang mở máy | Mục biến mất không cần đăng nhập lại; đang ở màn đó thì về trang chính kèm câu báo | ☐ |
| TC-ADM02-02 | Chính | Lần lượt từng quyền trong 13 quyền: chỉ cấp một quyền | Chỉ thấy đúng mục của quyền đó; mở các đường dẫn khác đều bị chặn | ☐ |
| TC-ADM02-03 | Quyền | Với mỗi quyền bị thiếu, gọi thẳng API của mục đó | 403, nhật ký có dòng truy cập bị chặn | ☐ |
| TC-ADM02-04 | Sai dữ liệu | Cấp quyền quản lý nhân viên cho người không phải Admin (API) | `GNE-SEC-4031` | ☐ |
| TC-ADM02-05 | Chính | Cấp cùng lúc rút tiền và hoa hồng | Có cảnh báo tách nhiệm vụ; xác nhận thì lưu và ghi nhật ký | ☐ |
| TC-ADM02-06 | Sai dữ liệu | Admin tự hạ quyền mình | `GNE-ADM-4092` | ☐ |
| TC-ADM02-07 | Đồng thời | Hai Admin cùng sửa một người | Lần lưu sau không xóa mất thay đổi trước mà không báo | ☐ |
| TC-ADM02-08 | Chính | Đổi chức danh | Hỏi xác nhận trước khi thay bộ quyền | ☐ |
| TC-ADM02-09 | Biên | Nhân viên không còn quyền nào | Đăng nhập được, thấy màn giải thích, không trắng | ☐ |
| TC-ADM02-10 | Giao diện | Tên quyền | Tiếng Việt trước, mã chỉ là chữ phụ hoặc khi rê chuột (plan CU05) | ☐ |

## UC-ADM-03 — Khóa và mở khóa tài khoản

Nơi thao tác: `/admin/users`, `/admin/staff`. Kịch bản có sẵn: [2026-11-24-b1-b2-b3](../kich-ban-2026-11-24-b1-b2-b3.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM03-01 | Chính | Khóa khách 7 ngày, có lý do | Bị đẩy ra ngay; đăng nhập thấy lý do và ngày mở | ☐ |
| TC-ADM03-02 | Chính | Khóa chủ shop | Sản phẩm, trang shop, voucher rời storefront ngay | ☐ |
| TC-ADM03-03 | Quyền | Hàng của shop vừa khóa đang nằm trong giỏ và trang yêu thích của khách | Không mua được ở mọi lối: giỏ, checkout, mua lại, Flash Sale (plan SL01) | ☐ |
| TC-ADM03-04 | Chính | Đơn đang xử lý của shop bị khóa | Khách được báo shop tạm ngừng, hủy được trước khi bàn giao và nhận lại đủ tiền (plan SL01) | ☐ |
| TC-ADM03-05 | Chính | Tiền của shop bị khóa | Số dư giữ nguyên; lệnh rút đang chờ để nhân viên quyết định | ☐ |
| TC-ADM03-06 | Hết hạn | Hết 7 ngày | Tự mở trong 5 phút, có thư; khóa vô thời hạn không tự mở | ☐ |
| TC-ADM03-07 | Chính | Mở khóa sớm | Bắt buộc lý do; sản phẩm hiện lại | ☐ |
| TC-ADM03-08 | Sai dữ liệu | Lý do "Khác" không ghi chú; ghi chú trên 450 ký tự | Báo lỗi ở ô | ☐ |
| TC-ADM03-09 | Sai dữ liệu | Khóa chính mình, khóa Admin cuối cùng | `GNE-ADM-4092` | ☐ |
| TC-ADM03-10 | Quyền | Mục Người dùng có hiện nhân viên không | Không; nhân viên chỉ quản lý ở mục Nhân viên | ☐ |
| TC-ADM03-11 | Biên | Tìm bằng `%`, email một phần, SĐT, tên shop không dấu | Đúng kết quả, `%` không ra cả danh sách | ☐ |
| TC-ADM03-12 | Đồng thời | Hai nhân viên cùng khóa | Không lỗi, một dòng trạng thái đúng | ☐ |

## UC-ADM-04 — Shop rút tiền

Nơi thao tác: `/seller/wallet`. Kịch bản có sẵn: [2026-11-28-c9](../kich-ban-2026-11-28-c9.md), [ra-soat](../kich-ban-ra-soat.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM04-01 | Chính | Rút 200.000đ, nhập mã email | Lệnh chờ duyệt; số dư khả dụng giảm, số dư gốc chưa đổi | ☐ |
| TC-ADM04-02 | Biên | 99.999đ; 100.000đ; đúng bằng số khả dụng; hơn 1đ | Trường hợp đầu `GNE-WAL-4221`; hai giữa được; cuối `GNE-WAL-4001` | ☐ |
| TC-ADM04-03 | Sai dữ liệu | Đang có lệnh mở | `GNE-WAL-4093` | ☐ |
| TC-ADM04-04 | Sai dữ liệu | Chưa xác minh tài khoản nhận tiền | `GNE-WAL-4032`, có đường tới Cài đặt | ☐ |
| TC-ADM04-05 | Đồng thời | Hai tab cùng gửi | Một lệnh | ☐ |
| TC-ADM04-06 | Sai dữ liệu | Sai mã; mã hết hạn; mã của mục đích khác | Không tạo lệnh, không giữ tiền | ☐ |
| TC-ADM04-07 | Biên | Có tiền đang giữ và đang chờ đối soát | Không được tính vào số rút được | ☐ |
| TC-ADM04-08 | Chính | Shop đang nợ sàn | Số rút được đã trừ nợ theo policy, có giải thích | ☐ |
| TC-ADM04-09 | Sai dữ liệu | Ví bị khóa vì lệch | `GNE-WAL-4095`, câu báo dễ hiểu | ☐ |
| TC-ADM04-10 | Quyền | Rút từ ví shop khác qua API | Không được | ☐ |

## UC-ADM-05 — Duyệt chi

Nơi thao tác: `/admin/withdrawals`. Kịch bản có sẵn: [2026-11-28-c9](../kich-ban-2026-11-28-c9.md), [ra-soat](../kich-ban-ra-soat.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM05-01 | Chính | Duyệt, chuyển khoản đúng nội dung `TRWD`, SePay báo tiền ra | Tự hoàn tất; ví trừ; shop nhận thư có mã giao dịch | ☐ |
| TC-ADM05-02 | Chính | Từ chối có lý do | Tiền về lại khả dụng; shop thấy lý do | ☐ |
| TC-ADM05-03 | Sai dữ liệu | Từ chối không lý do | Bị chặn | ☐ |
| TC-ADM05-04 | Biên | Tiền ra khác số lệnh 1đ; sai nội dung | Không tự hoàn tất, có cảnh báo | ☐ |
| TC-ADM05-05 | Hết hạn | Duyệt quá 24 giờ chưa có tiền ra | Vào nhóm chưa xác nhận, có nhắc 09:00 | ☐ |
| TC-ADM05-06 | Chính | Xác nhận tay, nhập mã giao dịch | Hoàn tất; dùng lại mã đó cho lệnh khác bị chặn | ☐ |
| TC-ADM05-07 | Sai dữ liệu | Shop mất trạng thái đã xác minh sau khi gửi lệnh | `GNE-WAL-4092` | ☐ |
| TC-ADM05-08 | Đồng thời | Hai nhân viên cùng duyệt; duyệt cùng lúc từ chối | Một thao tác có hiệu lực; `GNE-WAL-4094` | ☐ |
| TC-ADM05-09 | Đồng thời | Webhook gửi hai lần | Ví trừ một lần | ☐ |
| TC-ADM05-10 | Quyền | Nhân viên không có quyền rút tiền | Bị chặn | ☐ |
| TC-ADM05-11 | Giao diện | Mã QR và nội dung chuyển khoản | Chép được; số tài khoản hiện đủ cho người chuyển, có ghi nhật ký nếu luật yêu cầu | ☐ |

## UC-ADM-06 — Tổng quan sàn

Nơi thao tác: `/admin`. Kịch bản có sẵn: [2026-11-28-c10](../kich-ban-2026-11-28-c10.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM06-01 | Chính | So tổng giá trị đơn, hoa hồng, ký quỹ với truy vấn CSDL | Khớp, chênh tối đa do cache 5 phút | ☐ |
| TC-ADM06-02 | Chính | Đổi tuần, tháng, năm, tùy chọn | Biểu đồ và nhãn đúng khoảng | ☐ |
| TC-ADM06-03 | Chính | Bấm từng ô việc tồn | Mở đúng màn với bộ lọc tương ứng | ☐ |
| TC-ADM06-04 | Biên | Hệ thống chưa có đơn; kỳ trước bằng 0 | Không `NaN`, không chia cho 0 | ☐ |
| TC-ADM06-05 | Chính | Bảng shop tăng trưởng: lọc ngành, tìm, sang trang | Đúng; tìm không ra có câu báo | ☐ |
| TC-ADM06-06 | Chính | Xuất CSV | Tiếng Việt đọc được; ô bắt đầu bằng `=` không chạy công thức trong Excel | ☐ |
| TC-ADM06-07 | Quyền | Có quyền tổng quan nhưng không có quyền tài chính | Không thấy khối tiền, API không trả số tiền | ☐ |
| TC-ADM06-08 | Giao diện | Chữ | "Tổng giá trị đơn", không có "GMV", "Escrow", "vendor" trần (plan CU05) | ☐ |

## UC-ADM-07 — Nhật ký hệ thống

Nơi thao tác: `/admin/audit-logs`. Kịch bản có sẵn: [2026-11-16-chuc-nang-chung](../kich-ban-2026-11-16-chuc-nang-chung.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM07-01 | Chính | Làm một loạt thao tác nhạy cảm rồi xem nhật ký | Đủ dòng, đúng người, giờ, IP, giá trị cũ và mới | ☐ |
| TC-ADM07-02 | Chính | Lọc ngày, loại, từ khóa; sang trang | Không trùng, không sót | ☐ |
| TC-ADM07-03 | Biên | Khoảng 90 ngày; 91 ngày | 91 ngày bị chặn, có câu báo | ☐ |
| TC-ADM07-04 | Biên | Xuất hơn 50.000 dòng | Tệp dừng ở giới hạn, có câu báo cho người dùng | ☐ |
| TC-ADM07-05 | Quyền | Thử sửa, xóa dòng nhật ký ở CSDL | Bị từ chối | ☐ |
| TC-ADM07-06 | Quyền | Nội dung nhật ký | Không có mật khẩu, mã OTP, token, số CCCD đầy đủ | ☐ |
| TC-ADM07-07 | Quyền | Người không có quyền | Bị chặn, và chính lần bị chặn cũng được ghi | ☐ |
| TC-ADM07-08 | Giao diện | Hành động và kết quả | "Thành công", "Thất bại", "Bị chặn"; mã gốc chỉ ở phần chi tiết (plan CU05) | ☐ |

## UC-ADM-12 — Banner và trang chiến dịch

Nơi thao tác: `/admin/banners`, `/campaign/[slug]`. Kịch bản có sẵn: [2026-11-16-chuc-nang-chung](../kich-ban-2026-11-16-chuc-nang-chung.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ADM12-01 | Chính | Tạo banner từng vị trí, bấm Xem | Mở đúng chỗ banner hiển thị | ☐ |
| TC-ADM12-02 | Chính | Liên kết tới danh mục, sản phẩm, shop, Flash Sale, chiến dịch | Đều mở đúng | ☐ |
| TC-ADM12-03 | Sai dữ liệu | Thiếu ảnh; kết thúc trước bắt đầu; ngày quá khứ | Báo lỗi ở ô | ☐ |
| TC-ADM12-04 | Sai dữ liệu | Liên kết `//other.com`, `/\other.com`, `javascript:` | `GNE-BNR-4222` | ☐ |
| TC-ADM12-05 | Biên | Banner thứ 8 và thứ 9 đang hiển thị cùng vị trí | Thứ 9 `GNE-BNR-4221` | ☐ |
| TC-ADM12-06 | Sai dữ liệu | Xóa banner đang hiển thị | `GNE-BNR-4091` | ☐ |
| TC-ADM12-07 | Chính | Tắt ngay | Rời trang chủ trong tối đa một phút | ☐ |
| TC-ADM12-08 | Hết hạn | Tới giờ bắt đầu, kết thúc | Tự hiện, tự ẩn | ☐ |
| TC-ADM12-09 | Chính | Banner trỏ tới shop hoặc sản phẩm vừa bị khóa | Không dẫn khách tới trang lỗi mà Admin không biết; ghi lại kết quả thấy được | ☐ |
| TC-ADM12-10 | Chính | Hộp nổi trang chủ | Mỗi phiên một lần; đóng bằng Esc và nút đóng | ☐ |
| TC-ADM12-11 | Chính | Trang chiến dịch đang chạy; đã hết hạn; đường dẫn sai | Nội dung đúng; `GNE-CMP-4041` có lối về trang chủ | ☐ |
| TC-ADM12-12 | Giao diện | Chỉ có ảnh máy tính, xem ở điện thoại | Không méo, không mất chữ quan trọng | ☐ |
