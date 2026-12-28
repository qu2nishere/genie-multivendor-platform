# Kịch bản toàn diện: Tài khoản (AUTH)

Phạm vi: UC-AUTH-01, 02, 03, 04, 06, 08, 09, 10, 11.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: hai email mới chưa đăng ký; hai trình duyệt (một ẩn danh). Các ca Google cần tài khoản Google cá nhân và `GOOGLE_CLIENT_ID`; ca Zalo cần tên miền thật nên ghi "Chưa kiểm được" nếu chạy ở máy dev.
- Mỗi email chỉ xin được 5 mã trong một giờ. Chạy liền nhiều ca OTP thì đổi email, đừng chờ.

## UC-AUTH-01 — Đăng ký tài khoản khách hàng

Nơi thao tác: `/auth/register`. Kịch bản có sẵn: [tai-khoan-va-dang-ban](../kich-ban-tai-khoan-va-dang-ban.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH01-01 | Chính | Nhập họ tên, email mới, SĐT `0912345678`, mật khẩu hợp lệ, đồng ý điều khoản › nhập đúng mã trong thư | Vào thẳng trang chủ ở trạng thái đã đăng nhập; tên hiện đúng ở góc phải. Tải lại trang vẫn đăng nhập | ☐ |
| TC-AUTH01-02 | Chính | Đăng ký xong, mở `/account/profile` | Họ tên, SĐT, email đúng như đã nhập; ngôn ngữ theo ngôn ngữ đang xem | ☐ |
| TC-AUTH01-03 | Biên | SĐT lần lượt: `012345678` (9 số), `0123456789`, `01234567890` (11 số), `012345678901` (12 số) | Chỉ 10 và 11 số được nhận; hai giá trị còn lại báo lỗi ngay dưới ô SĐT | ☐ |
| TC-AUTH01-04 | Biên | Mật khẩu 7, 8, 128, 129 ký tự; 8 ký tự nhưng thiếu lần lượt chữ hoa, chữ thường, số, ký tự đặc biệt | Chỉ 8 và 128 ký tự đủ bốn loại được nhận; còn lại báo lỗi dưới ô mật khẩu, nói rõ thiếu gì | ☐ |
| TC-AUTH01-05 | Biên | Email có chữ hoa và khoảng trắng hai đầu: ` Moi.Test@Gmail.com ` | Được chuẩn hóa thành chữ thường, bỏ khoảng trắng; đăng nhập bằng chữ thường được | ☐ |
| TC-AUTH01-06 | Sai dữ liệu | Bỏ trống từng ô; bỏ tích điều khoản | Mỗi ô thiếu có câu báo riêng, nút Đăng ký không gửi; dữ liệu ô khác còn nguyên. Bấm Đăng ký khi chưa tích điều khoản thì hiện dòng nhắc màu đỏ trên nút, tích vào thì dòng này ẩn; lúc mới mở trang không hiện | ☐ |
| TC-AUTH01-07 | Sai dữ liệu | Email đã có tài khoản | Hộp thoại "Email này đã được đăng ký" có nút tới Đăng nhập và gợi ý lấy lại mật khẩu (`GNE-AUTH-4091`) | ☐ |
| TC-AUTH01-08 | Sai dữ liệu | Nhập sai mã 4 lần rồi đúng ở lần 5 | Mỗi lần sai báo số lần còn lại; lần 5 đúng thì tạo tài khoản | ☐ |
| TC-AUTH01-09 | Sai dữ liệu | Nhập sai mã đủ 5 lần | Mã bị hủy (`GNE-AUTH-4221`), phải đăng ký lại từ đầu; không có tài khoản nào được tạo | ☐ |
| TC-AUTH01-10 | Hết hạn | Chờ quá 5 phút rồi nhập mã cũ | `GNE-AUTH-4101`, có nút gửi lại; mã mới dùng được | ☐ |
| TC-AUTH01-11 | Hết hạn | Bỏ dở ở bước mã quá 15 phút rồi nhập mã vừa gửi lại | Báo hết hạn, quay lại bước nhập thông tin | ☐ |
| TC-AUTH01-12 | Biên | Bấm Gửi lại mã khi chưa đủ 60 giây; gửi lại tới lần thứ 6 trong một giờ | Nút khóa kèm đếm ngược; quá 5 lần bị từ chối (`GNE-RAT-4290`), câu báo nói rõ chờ | ☐ |
| TC-AUTH01-13 | Đồng thời | Hai tab cùng nhập đúng một mã và bấm cùng lúc | Chỉ một tài khoản được tạo; tab sau nhận lỗi đọc được, không phải trang trắng | ☐ |
| TC-AUTH01-14 | Quyền | Đăng ký bằng email nhân viên vừa được mời, chưa kích hoạt | Bị chặn như email đã tồn tại; câu báo không nói đây là tài khoản nội bộ | ☐ |
| TC-AUTH01-15 | Sai dữ liệu | Họ tên có `<script>alert(1)</script>`; họ tên 256 ký tự | Không chạy mã ở bất cứ trang nào hiện tên; quá dài báo lỗi ở ô | ☐ |
| TC-AUTH01-16 | Giao diện | Khổ 360 px, bàn phím ảo mở; chỉ dùng phím Tab và Enter | Thấy nút Đăng ký, ô mã tự nhảy ô kế, dán 6 số một lần được | ☐ |

## UC-AUTH-02 — Đăng nhập

Nơi thao tác: `/auth/login`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH02-01 | Chính | Đăng nhập đúng email và mật khẩu | Về trang vừa đứng trước khi bấm Đăng nhập, không phải luôn về trang chủ | ☐ |
| TC-AUTH02-02 | Chính | Đăng nhập bằng mã gửi qua email | Vào được, không cần mật khẩu | ☐ |
| TC-AUTH02-03 | Sai dữ liệu | Email không tồn tại; email đúng nhưng sai mật khẩu | Cùng một câu báo và thời gian phản hồi gần nhau, không đoán được email nào có thật | ☐ |
| TC-AUTH02-04 | Biên | Sai mật khẩu 4 lần rồi đúng | Đăng nhập được, bộ đếm về 0 (sai tiếp 4 lần nữa vẫn chưa khóa) | ☐ |
| TC-AUTH02-05 | Biên | Sai mật khẩu 5 lần | Màn "Tài khoản tạm khóa" có đếm ngược 15 phút (`GNE-AUTH-4230`) | ☐ |
| TC-AUTH02-06 | Biên | Đang khóa mà nhập đúng mật khẩu | Vẫn bị chặn tới hết giờ | ☐ |
| TC-AUTH02-07 | Chính | Đang khóa › Mở khóa qua email › nhập đúng mã | Vào được ngay, nhật ký có dòng mở khóa | ☐ |
| TC-AUTH02-08 | Sai dữ liệu | Xin mở khóa cho tài khoản không bị khóa | `GNE-AUTH-4096` | ☐ |
| TC-AUTH02-09 | Quyền | Tài khoản bị đình chỉ có thời hạn và vô thời hạn | `GNE-AUTH-4031`, nêu lý do và ngày mở lại; vô thời hạn không hiện ngày trống | ☐ |
| TC-AUTH02-10 | Hết hạn | Đình chỉ đã hết hạn nhưng tác vụ nền chưa chạy | Đăng nhập được ngay | ☐ |
| TC-AUTH02-11 | Sai dữ liệu | Tài khoản chỉ có Google mà nhập mật khẩu | Gợi ý đăng nhập bằng Google, bằng mã email hoặc đặt mật khẩu; không tính là lần sai | ☐ |
| TC-AUTH02-12 | Biên | Hơn 10 lần đăng nhập trong một phút từ cùng máy | `GNE-RAT-4290`; phút sau dùng lại được | ☐ |
| TC-AUTH02-13 | Đồng thời | Mở 5 tab, để quá 15 phút rồi tải lại cùng lúc | Không tab nào bị đẩy ra màn đăng nhập | ☐ |
| TC-AUTH02-14 | Quyền | Dùng lại refresh token cũ sau hơn 10 giây (gọi API) | Mọi phiên của tài khoản bị đăng xuất, mọi thiết bị phải đăng nhập lại | ☐ |
| TC-AUTH02-15 | Chính | Đăng nhập từ trình duyệt lạ | Email cảnh báo thiết bị mới; lần đầu ngay sau đăng ký không gửi | ☐ |
| TC-AUTH02-16 | Quyền | Mở `/auth/login?next=https://example.com` rồi đăng nhập | Không bị chuyển sang trang ngoài | ☐ |

## UC-AUTH-03 — Đăng nhập và liên kết Google, Zalo

Nơi thao tác: `/auth/login`, `/account/logins`. Kịch bản có sẵn: [tai-khoan-va-dang-ban](../kich-ban-tai-khoan-va-dang-ban.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH03-01 | Chính | Bấm Google, chọn tài khoản chưa có ở Genie | Tạo tài khoản mới, đã đăng nhập; SĐT, ngày sinh để trống để tự điền | ☐ |
| TC-AUTH03-02 | Chính | Google có email trùng tài khoản đã có mật khẩu | Vào đúng tài khoản cũ, đơn và địa chỉ còn nguyên; đăng nhập được bằng cả hai cách | ☐ |
| TC-AUTH03-03 | Chính | Trang Liên kết đăng nhập › liên kết Google cùng email | Hiện Google đã liên kết kèm thời điểm | ☐ |
| TC-AUTH03-04 | Sai dữ liệu | Liên kết Google có email khác | `GNE-AUTH-4098`, câu báo nêu email cần chọn | ☐ |
| TC-AUTH03-05 | Sai dữ liệu | Google đã gắn với người khác | `GNE-AUTH-4092` | ☐ |
| TC-AUTH03-06 | Quyền | Google trả email chưa xác minh (giả lập ở test) | `GNE-AUTH-4032`, không tạo, không liên kết | ☐ |
| TC-AUTH03-07 | Chính | Gỡ liên kết, nhập đúng mật khẩu | Gỡ được; đăng nhập lại bằng Google vẫn vào đúng tài khoản nhờ trùng email | ☐ |
| TC-AUTH03-08 | Sai dữ liệu | Tài khoản chưa có mật khẩu bấm gỡ | `GNE-AUTH-4093`, có đường tới Thiết lập mật khẩu | ☐ |
| TC-AUTH03-09 | Sai dữ liệu | Gỡ mà nhập sai mật khẩu | `GNE-AUTH-4011`, liên kết còn nguyên | ☐ |
| TC-AUTH03-10 | Quyền | Dùng Google có email của nhân viên hoặc Admin | `GNE-AUTH-4033`, câu báo chung, không nói đây là tài khoản nội bộ | ☐ |
| TC-AUTH03-11 | Quyền | Tài khoản đang bị đình chỉ đăng nhập bằng Google | Bị chặn như đăng nhập bằng mật khẩu | ☐ |
| TC-AUTH03-12 | Sai dữ liệu | Sửa tham số `state` trên đường dẫn callback; để quá 10 phút mới quay lại | `GNE-AUTH-4001`, có nút đăng nhập lại | ☐ |
| TC-AUTH03-13 | Biên | Đóng cửa sổ chọn tài khoản hoặc bấm Hủy ở Google | Về màn đăng nhập, không có tài khoản rác | ☐ |
| TC-AUTH03-14 | Đồng thời | Tải lại trang callback sau khi đã đăng nhập | Không lỗi trắng, không tạo phiên hay tài khoản thứ hai | ☐ |
| TC-AUTH03-15 | Sự cố | Mở màn đăng nhập và đăng ký, rê chuột rồi bấm nút Zalo; mở Liên kết đăng nhập | Nút mờ, bấm không có tác dụng, hiện "Tính năng đang được phát triển"; trang Liên kết đăng nhập không có dòng Zalo (trừ tài khoản đã liên kết từ trước); không nhắc tới Apple ở bất cứ đâu (plan TL02) | ☐ |

## UC-AUTH-04 — Quên mật khẩu

Nơi thao tác: `/auth/forgot`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH04-01 | Chính | Nhập email › đúng mã › mật khẩu mới | Đăng nhập được bằng mật khẩu mới, mật khẩu cũ hết dùng được | ☐ |
| TC-AUTH04-02 | Chính | Đang đăng nhập ở máy khác khi đặt lại | Máy đó bị đăng xuất ngay ở thao tác kế tiếp, không chờ 15 phút | ☐ |
| TC-AUTH04-03 | Sai dữ liệu | Email không tồn tại | Vẫn sang bước nhập mã với cùng câu báo; Mailpit không có thư | ☐ |
| TC-AUTH04-04 | Sai dữ liệu | Sai mã 5 lần | Khóa khôi phục 30 phút, câu báo nêu giờ mở lại; đăng nhập bằng mật khẩu cũ vẫn được | ☐ |
| TC-AUTH04-05 | Biên | Đang khóa khôi phục mà xin mã tiếp | Giao diện như bình thường, không có thư mới | ☐ |
| TC-AUTH04-06 | Sai dữ liệu | Mật khẩu mới trùng mật khẩu hiện tại | `GNE-AUTH-4223` | ☐ |
| TC-AUTH04-07 | Hết hạn | Đúng mã rồi chờ quá 10 phút mới đặt mật khẩu | `GNE-AUTH-4102`, quay về bước đầu | ☐ |
| TC-AUTH04-08 | Đồng thời | Mở hai tab, cả hai đã qua bước mã, đặt mật khẩu lần lượt | Lần thứ hai bị từ chối vì phiên đặt lại chỉ dùng một lần | ☐ |
| TC-AUTH04-09 | Chính | Tài khoản chỉ có Google dùng Quên mật khẩu | Đặt được mật khẩu đầu tiên, sau đó có hai cách đăng nhập | ☐ |
| TC-AUTH04-10 | Quyền | Tài khoản bị đình chỉ dùng Quên mật khẩu | Không vì thế mà vào được; vẫn báo đình chỉ khi đăng nhập | ☐ |

## UC-AUTH-06 — Đổi hoặc thiết lập mật khẩu

Nơi thao tác: `/account/password`. Kịch bản có sẵn: [tai-khoan-va-dang-ban](../kich-ban-tai-khoan-va-dang-ban.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH06-01 | Chính | Nhập đúng mật khẩu cũ, mã email, mật khẩu mới | Báo thành công, có thư báo; phiên đang dùng còn nguyên | ☐ |
| TC-AUTH06-02 | Chính | Sau ca trên, xem trình duyệt thứ hai | Bị đăng xuất, chậm nhất 15 phút | ☐ |
| TC-AUTH06-03 | Sai dữ liệu | Sai mật khẩu hiện tại | Câu báo đặt ở đúng ô mật khẩu hiện tại | ☐ |
| TC-AUTH06-04 | Sai dữ liệu | Mã của mục đích khác (ví dụ mã xóa tài khoản) | `GNE-AUTH-4222` | ☐ |
| TC-AUTH06-05 | Sai dữ liệu | Mật khẩu mới trùng cũ; mật khẩu nhập lại không khớp | Hai câu báo khác nhau, đúng ô | ☐ |
| TC-AUTH06-06 | Chính | Tài khoản Google chưa có mật khẩu | Không hỏi mật khẩu cũ, chỉ hỏi mã; nút ghi "Thiết lập mật khẩu" | ☐ |
| TC-AUTH06-07 | Biên | Thử sai liên tục hơn 10 lần trong một phút | Bị giới hạn (`GNE-RAT-4290`) | ☐ |
| TC-AUTH06-08 | Quyền | Nhân viên và Admin đổi mật khẩu tại `/admin/account` | Cùng luật, cũng phải có mã email | ☐ |
| TC-AUTH06-09 | Giao diện | Bật tắt hiện mật khẩu; trình quản lý mật khẩu của trình duyệt | Hiện đúng từng ô; trình duyệt nhận ra ô mật khẩu mới | ☐ |

## UC-AUTH-08 — Hồ sơ cá nhân và đổi email

Nơi thao tác: `/account/profile`. Kịch bản có sẵn: [ra-soat](../kich-ban-ra-soat.md), [tai-khoan-va-dang-ban](../kich-ban-tai-khoan-va-dang-ban.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH08-01 | Chính | Sửa họ tên, giới tính, ngày sinh, SĐT rồi lưu | Tải lại vẫn đúng; tên ở góc phải đổi theo ngay | ☐ |
| TC-AUTH08-02 | Biên | Ngày sinh hôm nay, ngày mai, 01/01/1900 | Ngày tương lai không chọn được; ô ngày hiện `dd/mm/yyyy` | ☐ |
| TC-AUTH08-03 | Biên | Ảnh đại diện JPG dưới 1 MB, trên 1 MB, 10 MB | Ảnh lớn được nén rồi lưu, hoặc báo rõ giới hạn; không treo nút Lưu | ☐ |
| TC-AUTH08-04 | Sai dữ liệu | Tệp PDF; tệp `.jpg` thực chất là văn bản | Bị từ chối, câu báo nêu định dạng nhận được | ☐ |
| TC-AUTH08-05 | Hết hạn | Chọn ảnh, chờ quá 15 phút rồi lưu | `GNE-MINIO-5003` hoặc tự xin liên kết mới; các ô khác không mất | ☐ |
| TC-AUTH08-06 | Chính | Đổi email sang địa chỉ mới, nhập mã gửi tới email mới | Đăng nhập bằng email mới; email cũ nhận thư báo; phiên khác bị đăng xuất | ☐ |
| TC-AUTH08-07 | Sai dữ liệu | Đổi sang email hiện tại; email của người khác; tài khoản chưa có mật khẩu | Lần lượt `GNE-AUTH-4224`, `GNE-AUTH-4094`, `GNE-AUTH-4095` | ☐ |
| TC-AUTH08-08 | Sai dữ liệu | Xin đổi email, chưa nhập mã, đóng trang | Email cũ vẫn dùng bình thường | ☐ |
| TC-AUTH08-09 | Quyền | Gọi API lưu ảnh với khóa tệp của người khác | Bị từ chối | ☐ |
| TC-AUTH08-10 | Đồng thời | Hai người cùng xin đổi sang một email mới, cùng nhập đúng mã | Chỉ người đầu thành công, người sau nhận `GNE-AUTH-4094` | ☐ |

## UC-AUTH-09 — Sổ địa chỉ

Nơi thao tác: `/account/address`, `/checkout`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH09-01 | Chính | Thêm địa chỉ đầu tiên: tỉnh, phường, địa chỉ cụ thể, SĐT | Tự thành mặc định | ☐ |
| TC-AUTH09-02 | Chính | Thêm địa chỉ thứ hai và đặt mặc định | Chỉ một địa chỉ mang nhãn Mặc định; checkout chọn sẵn địa chỉ này | ☐ |
| TC-AUTH09-03 | Chính | Sửa địa chỉ đang dùng cho một đơn đã đặt | Đơn cũ vẫn hiện địa chỉ lúc đặt | ☐ |
| TC-AUTH09-04 | Biên | Mở danh sách tỉnh; gõ tìm "ho chi minh" không dấu | Đủ 34 tỉnh thành, chỉ hai cấp tỉnh và phường; tìm không dấu ra kết quả | ☐ |
| TC-AUTH09-05 | Biên | Chọn phường xong đổi tỉnh | Ô phường bị xóa, không gửi được phường của tỉnh cũ | ☐ |
| TC-AUTH09-06 | Sai dữ liệu | Thêm lại địa chỉ cũ, khác dấu và chữ hoa ("12 Lê Lợi" và "12 le loi") | `GNE-USR-4093`, địa chỉ cũ được làm nổi; ở checkout thì chọn sẵn địa chỉ cũ | ☐ |
| TC-AUTH09-07 | Sai dữ liệu | Xóa địa chỉ mặc định | `GNE-USR-4092`, hướng dẫn đặt địa chỉ khác làm mặc định | ☐ |
| TC-AUTH09-08 | Chính | Xóa địa chỉ thường đã dùng cho đơn cũ | Biến mất khỏi sổ, đơn cũ không đổi | ☐ |
| TC-AUTH09-09 | Quyền | Gọi API sửa, xóa địa chỉ của người khác | `404`, không phải `403` | ☐ |
| TC-AUTH09-10 | Sự cố | Cho phép vị trí; từ chối vị trí; dịch vụ bản đồ lỗi | Gợi ý tỉnh và phường để chỉnh lại; hai trường hợp sau vẫn nhập tay được, có câu báo | ☐ |
| TC-AUTH09-11 | Sai dữ liệu | Tên người nhận để trống, SĐT sai, địa chỉ cụ thể toàn khoảng trắng | Báo lỗi đúng ô | ☐ |

## UC-AUTH-10 — Xóa tài khoản và ẩn danh

Nơi thao tác: `/account/profile`. Kịch bản có sẵn: [tai-khoan-va-dang-ban](../kich-ban-tai-khoan-va-dang-ban.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH10-01 | Chính | Tài khoản không vướng gì: xin xóa, nhập mã | Hiện ngày sẽ xóa (30 ngày sau); vẫn mua hàng được trong lúc chờ | ☐ |
| TC-AUTH10-02 | Chính | Hủy yêu cầu xóa trong 30 ngày | Về trạng thái bình thường; bấm hủy lần nữa không lỗi | ☐ |
| TC-AUTH10-03 | Sai dữ liệu | Còn đơn đang giao | `GNE-USR-4091` trước khi gửi mã, liệt kê mã đơn | ☐ |
| TC-AUTH10-04 | Sai dữ liệu | Chủ shop còn số dư ví; còn tiền đang giữ; còn ký quỹ bị phong tỏa | Cả ba đều chặn, câu báo nêu số tiền | ☐ |
| TC-AUTH10-05 | Đồng thời | Xin mã xong, đặt một đơn ở tab khác, rồi nhập mã | Vẫn bị chặn | ☐ |
| TC-AUTH10-06 | Biên | Xin xóa lần hai khi đã có yêu cầu | Giữ nguyên ngày cũ, không tính lại 30 ngày | ☐ |
| TC-AUTH10-07 | Hết hạn | Lùi ngày yêu cầu 31 ngày, chờ tác vụ 02:30 | Tài khoản bị ẩn danh; đăng nhập báo sai thông tin | ☐ |
| TC-AUTH10-08 | Hết hạn | Tới hạn nhưng còn đơn đang xử lý | Bỏ qua lượt này, hôm sau kiểm lại | ☐ |
| TC-AUTH10-09 | Chính | Sau khi ẩn danh, xem đánh giá cũ và đơn cũ phía shop | Đánh giá mang tên "Người dùng đã xóa"; đơn và sổ sách còn nguyên | ☐ |
| TC-AUTH10-10 | Chính | Đăng ký lại bằng email cũ sau khi ẩn danh | Được, là tài khoản mới, không thấy dữ liệu cũ | ☐ |
| TC-AUTH10-11 | Sai dữ liệu | Sai mã 5 lần | Mã bị hủy, tài khoản giữ nguyên | ☐ |

## UC-AUTH-11 — Đăng xuất và thiết bị

Nơi thao tác: `/account/devices`. Kịch bản có sẵn: [tai-khoan-va-dang-ban](../kich-ban-tai-khoan-va-dang-ban.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AUTH11-01 | Chính | Đăng nhập ở hai trình duyệt, mở Thiết bị đăng nhập | Hai dòng, dòng hiện tại có nhãn; tên thiết bị, giờ, IP đọc được | ☐ |
| TC-AUTH11-02 | Chính | Đăng xuất thiết bị kia | Máy kia chậm nhất 15 phút bị đẩy ra; máy này còn nguyên | ☐ |
| TC-AUTH11-03 | Chính | Đăng xuất tất cả thiết bị khác | Chỉ còn một dòng | ☐ |
| TC-AUTH11-04 | Sai dữ liệu | Gọi API thu hồi chính phiên hiện tại | `GNE-AUTH-4097` | ☐ |
| TC-AUTH11-05 | Quyền | Gọi API thu hồi phiên của người khác | `404` | ☐ |
| TC-AUTH11-06 | Chính | Đăng xuất rồi bấm Quay lại của trình duyệt | Không xem được trang tài khoản, giỏ của tài khoản không hiện | ☐ |
| TC-AUTH11-07 | Đồng thời | Hai tab đang mở, đăng xuất ở một tab | Tab kia chuyển sang trạng thái chưa đăng nhập ở thao tác kế tiếp, không lỗi trắng | ☐ |
| TC-AUTH11-08 | Chính | Người A đăng xuất, người B đăng nhập cùng trình duyệt | Không thấy giỏ, thông báo, tin nhắn, địa chỉ của A | ☐ |
