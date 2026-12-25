# Kịch bản toàn diện: Người bán và vận chuyển (VND, LOG)

Phạm vi: UC-VND-01 đến 08, 19, 20, 21; UC-LOG-01, 02, 03, 15, 16.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: một khách chưa có shop; ảnh thẻ mẫu tạo bằng `scripts/dev/kyc-cards.py` (không dùng CCCD thật); các hồ sơ `kyc.*@genie.example` trong dữ liệu mẫu; đơn ở từng bước (`scripts/dev/c5-order-states.sql`).
- Ca AI cần AI Worker thật (`AI_WORKER_MODE=http`). Ca tạo vận đơn thật chỉ dùng token **môi trường thử** của GHN: token thật sẽ gọi shipper tới lấy hàng.

## UC-VND-01 — Mở shop

Nơi thao tác: `/become-seller`. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND01-01 | Chính | Khách mở shop với tên hợp lệ, nhập mã email | Vào Kênh Người bán ngay, không phải đăng nhập lại; các mục khác khóa chờ xác minh | ☐ |
| TC-VND01-02 | Sai dữ liệu | Tên shop đã có, khác hoa thường; tên có từ cấm | `GNE-VND-4094` hoặc câu báo tương ứng, gợi ý đổi tên | ☐ |
| TC-VND01-03 | Biên | Tên 2, 3, 100, 101 ký tự; toàn khoảng trắng; có biểu tượng cảm xúc | Chỉ 3 đến 100 ký tự được nhận; không vỡ bố cục ở trang shop | ☐ |
| TC-VND01-04 | Đồng thời | Bấm Mở shop hai lần, hoặc hai tab | Một shop; lần sau `GNE-VND-4093` | ☐ |
| TC-VND01-05 | Quyền | Nhân viên, Admin mở `/become-seller` | Không mở được shop, có câu báo | ☐ |
| TC-VND01-06 | Chính | Chuyển qua lại giữa mua và bán | Không đăng xuất; giỏ, thông báo, chat đúng vai | ☐ |
| TC-VND01-07 | Sai dữ liệu | Bỏ tích điều khoản | Không gửi được, có câu báo | ☐ |

## UC-VND-02 — Nộp hồ sơ xác minh

Nơi thao tác: `/seller/kyc`. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND02-01 | Chính | Cá nhân: hai mặt CCCD, ảnh chân dung, đồng ý xử lý sinh trắc | "Đang thẩm định" | ☐ |
| TC-VND02-02 | Chính | Hộ kinh doanh, doanh nghiệp | Đòi thêm giấy phép và thông tin thuế đúng loại | ☐ |
| TC-VND02-03 | Sai dữ liệu | Thiếu một giấy tờ | `GNE-VND-4223`, chỉ ra mục thiếu | ☐ |
| TC-VND02-04 | Biên | Ảnh 10 MB, 10,1 MB, PDF, HEIC | Đúng giới hạn ghi trên màn; loại không nhận có câu báo | ☐ |
| TC-VND02-05 | Chính | Chụp bằng camera | Màn hướng dẫn chụp rõ mặt; không tuyên bố đã "kiểm tra người thật" (plan SL04) | ☐ |
| TC-VND02-06 | Biên | Từ chối quyền camera; máy không có camera | Vẫn tải ảnh lên được | ☐ |
| TC-VND02-07 | Chính | Không đồng ý xử lý sinh trắc | Nộp được, chuyển người duyệt, không chạy so khuôn mặt | ☐ |
| TC-VND02-08 | Sai dữ liệu | Nộp lại khi đang thẩm định hoặc đã duyệt | `GNE-VND-4095` | ☐ |
| TC-VND02-09 | Quyền | Mở thẳng đường dẫn tệp trong kho | Tệp mã hóa, không xem được | ☐ |
| TC-VND02-10 | Chính | Tải lại trang khi đang nhập dở | Không mất tệp đã tải, hoặc có câu hỏi rời trang | ☐ |

## UC-VND-03 — Thẩm định tự động

Nơi thao tác: AI Worker. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND03-01 | Chính | Thẻ mẫu khớp mặt, QR khớp MRZ | Rủi ro dưới 30, tự duyệt (trừ khi trúng mẫu 5%) | ☐ |
| TC-VND03-02 | Biên | Rủi ro đúng 29, 30, 69, 70 (chỉnh qua dữ liệu thử) | Tự duyệt, người duyệt, người duyệt, từ chối | ☐ |
| TC-VND03-03 | Chính | QR và mặt sau không khớp | Tín hiệu có tên tiếng Việt; không tự duyệt | ☐ |
| TC-VND03-04 | Chính | Mặt sau sai số kiểm tra | Không tự duyệt | ☐ |
| TC-VND03-05 | Chính | Ảnh mờ, lóa | Chuyển người duyệt, không coi là gian lận | ☐ |
| TC-VND03-06 | Chính | Hai khuôn mặt khác nhau; hai người trong ảnh chân dung | Tín hiệu đúng, không tự duyệt | ☐ |
| TC-VND03-07 | Sự cố | Tắt AI Worker lúc nộp; tắt backend ngay sau khi nộp rồi bật | Hồ sơ không kẹt, chuyển người duyệt | ☐ |
| TC-VND03-08 | Chính | Bị từ chối › Yêu cầu nhân viên xem xét › nộp lại | Luôn sang người duyệt; xin lần hai `GNE-VND-4096` | ☐ |
| TC-VND03-09 | Quyền | Gọi API kết quả thiếu hoặc sai mã nội bộ | 401, hồ sơ không đổi | ☐ |
| TC-VND03-10 | Đồng thời | AI trả kết quả hai lần, hoặc trả sau khi nhân viên đã duyệt | Kết quả của người không bị lật | ☐ |
| TC-VND03-11 | Chính | Bảng kiểm tra ở Admin | Không có dòng Quốc huy, Vân tay luôn trống (plan SL04) | ☐ |

## UC-VND-04 — Duyệt hồ sơ

Nơi thao tác: `/admin/kyc`. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND04-01 | Chính | Duyệt | Shop mở khóa mọi tính năng; thông báo và email | ☐ |
| TC-VND04-02 | Chính | Từ chối với từng lý do | Shop đọc được lý do, nộp lại được | ☐ |
| TC-VND04-03 | Chính | Yêu cầu bổ sung: chọn giấy tờ, ghi chú | Shop thấy đúng giấy tờ cần nộp và hạn 7 ngày | ☐ |
| TC-VND04-04 | Hết hạn | Quá 7 ngày không bổ sung (tác vụ 01:00) | Chuyển từ chối, shop được báo | ☐ |
| TC-VND04-05 | Chính | Phóng to, xoay, lật ảnh; đưa hồ sơ xử lý nhầm về hàng chờ | Hoạt động; có nhật ký mỗi lần xem ảnh giấy tờ | ☐ |
| TC-VND04-06 | Chính | Gắn nhãn Chính hãng, đặt hoa hồng riêng | Nhãn hiện trên storefront; người thiếu quyền hoa hồng không sửa được | ☐ |
| TC-VND04-07 | Đồng thời | Hai nhân viên xử lý một hồ sơ | Người sau được báo đã xử lý | ☐ |
| TC-VND04-08 | Quyền | Nhân viên không có quyền duyệt KYC | Không thấy mục, API 403, ảnh giấy tờ không mở được | ☐ |
| TC-VND04-09 | Quyền | Duyệt hồ sơ của chính mình (nếu một người có hai tài khoản) | Ghi nhận: hệ thống không phát hiện được, chỉ kiểm qua nhật ký | ☐ |

## UC-VND-05 — Địa chỉ kho

Nơi thao tác: `/seller/settings`. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND05-01 | Chính | Lưu kho đủ thông tin | Hiện mã kho của GHN; đăng sản phẩm được | ☐ |
| TC-VND05-02 | Sai dữ liệu | Phường không thuộc tỉnh (API); SĐT sai | `GNE-VAL-4220` | ☐ |
| TC-VND05-03 | Quyền | Shop chưa duyệt | `GNE-VND-4031` | ☐ |
| TC-VND05-04 | Sự cố | GHN lỗi hoặc quá 5 giây | `GNE-LOG-5022`; kho cũ còn nguyên, dữ liệu đang nhập không mất | ☐ |
| TC-VND05-05 | Chính | Đổi kho khi có đơn đang chuẩn bị | Đơn tạo vận đơn sau đó dùng kho mới; đơn đã có vận đơn không đổi | ☐ |
| TC-VND05-06 | Chính | Đổi kho sang tỉnh khác | Phí ship ở checkout và "Gửi từ" trên trang sản phẩm đổi theo | ☐ |
| TC-VND05-07 | Giao diện | Chữ trên màn | "Mã kho GHN", "Lưu địa chỉ lấy hàng"; không có "GHN Shop ID" (plan CU04) | ☐ |

## UC-VND-06 — Trả lời tự động

Nơi thao tác: `/seller/settings`, `/chat`. Kịch bản có sẵn: [2026-11-26-chat](../kich-ban-2026-11-26-chat.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND06-01 | Chính | Bật lời chào, khách mới mở chat | Nhận lời chào đúng một lần | ☐ |
| TC-VND06-02 | Biên | Khách mở lại sau 23 giờ và sau 24 giờ | Chỉ lần sau có lời chào | ☐ |
| TC-VND06-03 | Chính | Shop thoát hết, khách nhắn hai tin trong 60 phút | Một tin báo vắng mặt | ☐ |
| TC-VND06-04 | Chính | Ngoài 08:00–22:00 khi shop vẫn mở máy | Vẫn gửi tin vắng mặt | ☐ |
| TC-VND06-05 | Chính | Shop đang nghỉ | Gửi lời nhắn của chế độ nghỉ | ☐ |
| TC-VND06-06 | Sai dữ liệu | Bật mà để trống cả hai nội dung | `GNE-VND-4222` | ☐ |
| TC-VND06-07 | Chính | Xem tỷ lệ phản hồi hôm sau | Tin tự động không được tính là shop đã trả lời | ☐ |

## UC-VND-07 — Tài khoản nhận tiền

Nơi thao tác: `/seller/settings`. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND07-01 | Chính | Tên chủ tài khoản trùng tên trên CCCD | Đã xác minh, rút tiền được | ☐ |
| TC-VND07-02 | Biên | Tên không dấu, chữ hoa, thừa khoảng trắng | Vẫn khớp | ☐ |
| TC-VND07-03 | Sai dữ liệu | Tên khác | `GNE-WAL-4222` | ☐ |
| TC-VND07-04 | Sai dữ liệu | Đổi hoặc xóa khi có lệnh rút chờ | `GNE-WAL-4091` | ☐ |
| TC-VND07-05 | Chính | Đổi tài khoản, nhập mã email | Tài khoản mới phải xác minh lại; có thư báo | ☐ |
| TC-VND07-06 | Sai dữ liệu | Số tài khoản có chữ, quá ngắn; sai mã | Lỗi đúng ô | ☐ |
| TC-VND07-07 | Quyền | Xem số tài khoản trên giao diện và API | Che bớt số | ☐ |
| TC-VND07-08 | Giao diện | Chỗ tra tên chủ tài khoản | Nếu đang giả lập thì không khẳng định "đã xác minh với ngân hàng" | ☐ |

## UC-VND-08 — Báo cáo bán hàng

Nơi thao tác: `/seller/analytics`, `/seller`. Kịch bản có sẵn: [2026-11-28-c10](../kich-ban-2026-11-28-c10.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND08-01 | Chính | So số của 7 ngày với đếm tay trên danh sách đơn | Khớp | ☐ |
| TC-VND08-02 | Chính | Chọn hôm nay, 7 ngày, 30 ngày, tùy chọn, 12 tháng | Nhãn so sánh đúng khoảng; 12 tháng ghi đúng tháng hiện tại, không cố định "06/2025 đến 05/2026" (plan SL05) | ☐ |
| TC-VND08-03 | Biên | Shop mới chưa có dữ liệu; kỳ trước bằng 0 | Không hiện `NaN`, `Infinity`, tăng vô hạn phần trăm | ☐ |
| TC-VND08-04 | Biên | Đơn lúc 23:59 và 00:01 giờ Việt Nam | Rơi đúng ngày | ☐ |
| TC-VND08-05 | Sai dữ liệu | Ngày bắt đầu sau ngày kết thúc; khoảng tương lai | Không chọn được | ☐ |
| TC-VND08-06 | Chính | Tỷ lệ chuyển đổi | Không vượt 100% | ☐ |
| TC-VND08-07 | Quyền | Thử lấy số liệu shop khác qua API | Không được | ☐ |
| TC-VND08-08 | Giao diện | Bàn phím và trình đọc màn hình | Biểu đồ đọc được từng mốc hoặc xem dạng bảng | ☐ |

## UC-VND-19 — Tạm nghỉ

Nơi thao tác: `/seller/settings`. Kịch bản có sẵn: [2026-11-28-c10](../kich-ban-2026-11-28-c10.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND19-01 | Chính | Bật nghỉ 5 ngày kèm lời nhắn | Nhãn ở trang shop, sản phẩm, giỏ; voucher shop ẩn | ☐ |
| TC-VND19-02 | Sai dữ liệu | Còn đơn chưa bàn giao | `GNE-VND-4092` kèm danh sách mã bấm được | ☐ |
| TC-VND19-03 | Biên | Ngày mở lại: hôm nay, ngày mai, 30 ngày, 31 ngày | Chỉ khoảng hợp lệ được chọn; API trả `GNE-VND-4224` | ☐ |
| TC-VND19-04 | Hết hạn | Tới ngày mở lại | Tự mở trong vòng một giờ | ☐ |
| TC-VND19-05 | Chính | Mở lại sớm; đổi lời nhắn khi đang nghỉ | Có hiệu lực ngay, không phải chờ cache | ☐ |
| TC-VND19-06 | Đồng thời | Khách đặt hàng đúng lúc shop bật nghỉ | Hoặc đơn vào và shop không bật được, hoặc khách bị chặn; không có đơn mồ côi | ☐ |
| TC-VND19-07 | Chính | Flash Sale của shop đang nghỉ | Không mua được, không trừ suất | ☐ |

## UC-VND-20 — Ví của shop

Nơi thao tác: `/seller/wallet`. Kịch bản có sẵn: [2026-11-28-c9](../kich-ban-2026-11-28-c9.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND20-01 | Chính | Số dư, đang giữ, chờ đối soát, đang rút | Cộng khớp với các dòng giao dịch | ☐ |
| TC-VND20-02 | Chính | Lọc tháng, loại, mã; xuất CSV | Đúng bộ lọc, Excel đọc được tiếng Việt | ☐ |
| TC-VND20-03 | Biên | Tháng không có giao dịch | "Chưa có giao dịch nào trong tháng này" | ☐ |
| TC-VND20-04 | Biên | Giao dịch 23:59 ngày cuối tháng | Nằm đúng tháng giờ Việt Nam | ☐ |
| TC-VND20-05 | Chính | Đơn bị hoàn một phần, shop chịu ship trả hàng | Có dòng riêng, đọc hiểu được | ☐ |
| TC-VND20-06 | Chính | Shop có nợ | Hiện số nợ và cách trừ | ☐ |
| TC-VND20-07 | Quyền | Đổi id ví trong API | Không xem được ví shop khác | ☐ |
| TC-VND20-08 | Giao diện | Chữ trên màn | "Doanh thu, Phí hoa hồng, Shop thực nhận"; không có "Escrow", "Gross", "Net" (plan CU04) | ☐ |

## UC-VND-21 — Cài đặt gian hàng

Nơi thao tác: `/seller/settings`. Kịch bản có sẵn: [2026-11-16-mo-shop-kyc](../kich-ban-2026-11-16-mo-shop-kyc.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-VND21-01 | Chính | Đổi ảnh bìa, logo, mô tả | Trang shop đổi ngay | ☐ |
| TC-VND21-02 | Chính | Đổi tên shop; đổi lần hai trong 30 ngày | Lần đầu được; lần sau `GNE-VND-4091`, nêu ngày đổi được | ☐ |
| TC-VND21-03 | Sai dữ liệu | Tên trùng shop khác | `GNE-VND-4094` | ☐ |
| TC-VND21-04 | Biên | Ảnh 2 MB, lớn hơn, sai tỷ lệ | Đúng giới hạn ghi trên màn | ☐ |
| TC-VND21-05 | Sai dữ liệu | Tắt hết hãng vận chuyển | `GNE-VND-4221` | ☐ |
| TC-VND21-06 | Biên | Ngưỡng miễn ship 0, 1, để trống, số âm | Để trống là tắt; số âm bị chặn; 0 có nghĩa rõ ràng | ☐ |
| TC-VND21-07 | Chính | Tắt đặt trước khi có sản phẩm đặt trước | Có câu báo ảnh hưởng tới sản phẩm nào | ☐ |
| TC-VND21-08 | Đồng thời | Hai tab cùng lưu hai khối khác nhau | Không ghi đè khối kia | ☐ |

## UC-LOG-01 — Nhận đơn và đóng gói

Nơi thao tác: `/seller/orders`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-LOG01-01 | Chính | Đơn mới › Xác nhận › Chuẩn bị hàng › Đã đóng gói | Mỗi bước đổi tab, khách thấy theo | ☐ |
| TC-LOG01-02 | Chính | Mở chi tiết đơn | Đủ tên phân loại, số lượng, ghi chú của khách, địa chỉ | ☐ |
| TC-LOG01-03 | Chính | Đơn nhiều món, in phiếu đóng gói | Đủ món, không tràn | ☐ |
| TC-LOG01-04 | Sai dữ liệu | Bỏ qua bước (API gọi Đã đóng gói khi chưa xác nhận) | Bị từ chối, trạng thái giữ nguyên | ☐ |
| TC-LOG01-05 | Đồng thời | Hai người của shop cùng bấm | Một lần có hiệu lực | ☐ |
| TC-LOG01-06 | Quyền | Mở đơn của shop khác | 404 | ☐ |
| TC-LOG01-07 | Biên | Trang có hơn 100 đơn; chọn nhiều đơn rồi sang trang | Phân trang đúng; lựa chọn không áp nhầm | ☐ |
| TC-LOG01-08 | Hết hạn | Đơn quá hạn bàn giao; để tác vụ chạy ba lượt | Shop được nhắc, khách được báo, mỗi bên đúng một lần; đơn có nhãn "Trễ bàn giao" và lên đầu danh sách (plan SL07) | ☐ |
| TC-LOG01-09 | Hết hạn | Trễ đủ 7 ngày: một đơn VNPay, một đơn VietQR, một đơn COD | Cả ba tự hủy; đơn đã trả được hoàn 100% kể cả phí ship; tồn, voucher, Điểm về đúng; khách thấy "shop không giao hàng đúng hạn" (plan SL07) | ☐ |
| TC-LOG01-10 | Biên | Trễ 6 ngày 23 giờ; đơn đã trễ 30 ngày nhưng chưa từng được cảnh báo | Chưa hủy; đơn thứ hai nhận cảnh báo trước, ít nhất 24 giờ sau mới hủy (plan SL07) | ☐ |
| TC-LOG01-11 | Biên | Đơn có hàng đặt trước 15 ngày | Hạn bàn giao tính theo 15 ngày, không bị báo trễ sớm (plan SL07) | ☐ |
| TC-LOG01-12 | Đồng thời | Shop tạo vận đơn đúng lúc tác vụ tự hủy chạy; khách bấm hủy cùng lúc | Chỉ một việc thắng; không có đơn đã hủy mà vẫn có vận đơn, không hoàn hai lần (plan SL07) | ☐ |
| TC-LOG01-13 | Chính | Hàng hoàn về, shop bấm giao lại rồi bỏ đó đủ 7 ngày trễ | Tự hủy, khách được hoàn; phí ship đã phát sinh tính cho shop theo policy 10.5 (plan SL07) | ☐ |
| TC-LOG01-14 | Chính | Phiên hai shop, một shop trễ; xem báo cáo của shop trễ | Chỉ đơn của shop trễ bị hủy; tỷ lệ hủy của shop đó tăng, shop kia không đổi (plan SL07) | ☐ |

## UC-LOG-02 — Vận đơn và phiếu gửi hàng

Nơi thao tác: `/seller/orders`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-LOG02-01 | Chính | Tạo vận đơn | Có mã vận đơn; in phiếu đọc được mã vạch, tiền thu hộ đúng (0đ nếu đã trả trước) | ☐ |
| TC-LOG02-02 | Đồng thời | Bấm tạo hai lần; hai tab | Một vận đơn; lần sau `GNE-LOG-4091` | ☐ |
| TC-LOG02-03 | Sự cố | Hãng quá thời gian | `GNE-LOG-5021`; đơn giữ bước Chuẩn bị hàng, thử lại được | ☐ |
| TC-LOG02-04 | Sự cố | Hãng đã tạo nhưng phản hồi bị rớt, thử lại | Không có hai vận đơn cho một kiện | ☐ |
| TC-LOG02-05 | Sai dữ liệu | Shop chưa có kho; kiện quá nặng | Câu báo chỉ cách sửa | ☐ |
| TC-LOG02-06 | Quyền | In phiếu của đơn shop khác | 404 | ☐ |
| TC-LOG02-07 | Sự cố | **[khóa]** Tạo vận đơn ở môi trường thử của GHN | Mã tra được trên trang GHN thử | ☐ |

## UC-LOG-03 — Hành trình, hoàn về, thất lạc, đối soát COD

Nơi thao tác: webhook, `/admin/cod-reconciliation`, `/admin/carrier-claims`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-LOG03-01 | Chính | Webhook lấy hàng, trung chuyển, đang giao, đã giao | Khách và shop thấy đúng từng bước | ☐ |
| TC-LOG03-02 | Đồng thời | Webhook gửi lặp; gửi sai thứ tự ("đã giao" rồi mới "đang giao") | Không lùi trạng thái, không thêm dòng trùng | ☐ |
| TC-LOG03-03 | Quyền | Webhook sai khóa | 401 | ☐ |
| TC-LOG03-04 | Chính | Giao thất bại | Khách nhận nhắc giữ liên lạc; đơn chưa hủy | ☐ |
| TC-LOG03-05 | Chính | Hãng hoàn về › shop giao lại | Vận đơn mới, phí shop chịu; lịch sử cũ còn | ☐ |
| TC-LOG03-06 | Chính | Hãng hoàn về › shop kết thúc; khách nhận lại tiền | Đơn trả trước hoàn tiền; COD không phát sinh tiền; tồn cộng lại | ☐ |
| TC-LOG03-07 | Hết hạn | Hoàn về quá 48 giờ không ai xử lý | Tự kết thúc như trên | ☐ |
| TC-LOG03-08 | Đồng thời | Khách bấm nhận lại tiền cùng lúc shop bấm giao lại | Chỉ một thao tác có hiệu lực | ☐ |
| TC-LOG03-09 | Chính | Hãng báo mất: nhân viên xác nhận | Đơn hủy; khách được hoàn, câu báo ghi "đơn vị vận chuyển làm thất lạc" (plan SL02); shop vẫn nhận tiền; tồn không cộng | ☐ |
| TC-LOG03-10 | Sai dữ liệu | Xử lý lại khoản đòi hãng đã đóng | `GNE-LOG-4093` | ☐ |
| TC-LOG03-11 | Chính | Hãng báo mất: nhân viên bỏ qua | Đơn về bước trước, chạy tiếp; sự kiện cũ không tự mở lại | ☐ |
| TC-LOG03-12 | Hết hạn | Mất hàng để 24 giờ, 48 giờ | Nhân viên được nhắc | ☐ |
| TC-LOG03-13 | Chính | Tải bảng kê COD khớp | Đơn chuyển đã thu tiền, ký quỹ có tiền | ☐ |
| TC-LOG03-14 | Sai dữ liệu | Bảng kê lệch 1đ; thiếu cột; trùng dòng; mã lạ; tệp rỗng; tệp Excel | Báo rõ dòng nào sai (`GNE-LOG-4221`), không ghi dở | ☐ |
| TC-LOG03-15 | Đồng thời | Tải lại đúng bảng kê đó | Không ghi hai lần | ☐ |

## UC-LOG-15 — Chọn hãng vận chuyển

Nơi thao tác: `/seller/orders`, `/checkout`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-LOG15-01 | Chính | So phí các hãng đang bật | Có phí, thời gian dự kiến; gợi ý một hãng | ☐ |
| TC-LOG15-02 | Chính | Shop đổi hãng khác với lúc khách đặt | Khách không trả thêm; chênh lệch ghi vào sổ | ☐ |
| TC-LOG15-03 | Sự cố | Một hãng lỗi | Hãng đó bị bỏ qua, các hãng khác còn | ☐ |
| TC-LOG15-04 | Sự cố | Mọi hãng lỗi | Dùng phí lúc đặt, có câu báo thử lại | ☐ |
| TC-LOG15-05 | Sai dữ liệu | Tuyến không hãng nào phục vụ | `GNE-LOG-4092` | ☐ |
| TC-LOG15-06 | Biên | Hãng bị tắt sau khi khách đã đặt | Shop vẫn hoàn tất được đơn | ☐ |
| TC-LOG15-07 | Giao diện | Chữ mô tả từng hãng | Không có "3PL" (plan CU04); ViettelPost và J&T đang giả lập, khi báo cáo phải nói rõ | ☐ |

## UC-LOG-16 — Xác nhận hoặc từ chối đơn

Nơi thao tác: `/seller/orders`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-LOG16-01 | Chính | Từ chối đơn COD vì hết hàng | Khách thấy lý do; tồn, voucher, Điểm trả lại | ☐ |
| TC-LOG16-02 | Chính | Từ chối đơn đã trả | Tự hoàn đủ tiền; khách thấy tiến độ, lý do "Đơn đã hủy" bằng tiếng Việt (plan SL02) | ☐ |
| TC-LOG16-03 | Sai dữ liệu | Từ chối không chọn lý do | Bị chặn | ☐ |
| TC-LOG16-04 | Hết hạn | 24 giờ không xác nhận | Tự xác nhận, không hủy; chỉ số của shop ghi nhận chậm | ☐ |
| TC-LOG16-05 | Biên | Shop xác nhận ở phút 23:59 | Tính là shop tự xác nhận | ☐ |
| TC-LOG16-06 | Đồng thời | Khách hủy đúng lúc shop xác nhận | Một bên thắng, bên kia có câu báo | ☐ |
| TC-LOG16-07 | Chính | Xem tỷ lệ hủy của shop sau khi từ chối | Tăng đúng; hãng làm mất hàng thì không tính | ☐ |
