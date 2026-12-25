# Kịch bản toàn diện: Chat, đánh giá, trả hàng và thông báo (SOC, AI, SUP, NOT)

Phạm vi: UC-SOC-01 đến 06; UC-AI-07; UC-SUP-01 đến 04; UC-NOT-01, 03, 05.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: hai trình duyệt (khách và shop) mở cạnh nhau; ảnh 5 MB, ảnh lớn hơn, video MP4 ngắn; đơn đã giao trong 7 ngày của từng cách trả tiền (VNPay, VietQR, COD đã đối soát, COD chưa đối soát).
- Các mốc 48 giờ và 7 ngày: tua bằng SQL ở [README](README.md) mục 4, đừng ngồi chờ.

## UC-SOC-01 — Chat khách và shop

Nơi thao tác: `/chat`, `/seller/chat`. Kịch bản có sẵn: [2026-11-26-chat](../kich-ban-2026-11-26-chat.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SOC01-01 | Chính | Nhắn qua lại | Hiện ngay hai bên, đúng thứ tự, có trạng thái đã xem | ☐ |
| TC-SOC01-02 | Đồng thời | Mất mạng, gửi 3 tin, có mạng lại | Đủ 3 tin, không trùng | ☐ |
| TC-SOC01-03 | Biên | 2.000 và 2.001 ký tự; toàn khoảng trắng; toàn biểu tượng cảm xúc | Vượt mức bị chặn có bộ đếm; tin rỗng không gửi | ☐ |
| TC-SOC01-04 | Biên | Hơn 20 tin trong 10 giây | Bị giới hạn, tin chưa gửi còn trong ô | ☐ |
| TC-SOC01-05 | Sai dữ liệu | Chat với shop của mình | `GNE-SOC-4096` | ☐ |
| TC-SOC01-06 | Quyền | Nhân viên chat với shop; đọc hội thoại của người khác qua API | Bị chặn; 404 | ☐ |
| TC-SOC01-07 | Chính | Người nhận không mở máy | Có thông báo; email nhắc chỉ một lần trong ngày | ☐ |
| TC-SOC01-08 | Chính | Shop bị đình chỉ | Khách vẫn đọc tin cũ; có câu báo shop không hoạt động | ☐ |
| TC-SOC01-09 | Giao diện | Tin có `<b>`, liên kết `javascript:`; 360 px mở bàn phím | Hiện như chữ thường; ô nhập không bị che | ☐ |
| TC-SOC01-10 | Biên | Hội thoại hàng trăm tin | Cuộn lên tải thêm, không nhảy vị trí | ☐ |

## UC-SOC-02 — Gửi ảnh, thẻ sản phẩm, thẻ đơn

Nơi thao tác: khung chat. Kịch bản có sẵn: [2026-11-26-chat](../kich-ban-2026-11-26-chat.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SOC02-01 | Chính | Gửi thẻ sản phẩm từ trang sản phẩm; gửi thẻ đơn | Bấm mở đúng trang; trạng thái đơn đúng | ☐ |
| TC-SOC02-02 | Biên | Ảnh 5 MB, lớn hơn, PDF | Theo giới hạn, có câu báo | ☐ |
| TC-SOC02-03 | Quyền | Gửi thẻ đơn của người khác, sản phẩm shop khác qua API | `GNE-SOC-4031` | ☐ |
| TC-SOC02-04 | Chính | Bấm câu hỏi gợi ý | Gửi ngay | ☐ |
| TC-SOC02-05 | Quyền | Chưa đăng nhập bấm Chat | Mời đăng nhập, quay lại đúng shop | ☐ |
| TC-SOC02-06 | Biên | Thẻ sản phẩm sau khi sản phẩm bị ẩn | Thẻ không vỡ, ghi không còn bán | ☐ |

## UC-SOC-03 — Đánh giá sản phẩm

Nơi thao tác: `/orders/[id]`. Kịch bản có sẵn: [2026-11-28-c7](../kich-ban-2026-11-28-c7.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SOC03-01 | Chính | Đánh giá 5 sao có chữ và ảnh | Hiện ở trang sản phẩm; được 50 Điểm | ☐ |
| TC-SOC03-02 | Chính | Chỉ chấm sao | Gửi được, không có Điểm thưởng | ☐ |
| TC-SOC03-03 | Sai dữ liệu | Chưa bấm Đã nhận hàng; đơn đang trả hàng, đã hủy | `GNE-SOC-4092` | ☐ |
| TC-SOC03-04 | Đồng thời | Gửi hai lần; hai tab | Một đánh giá, 50 Điểm một lần; `GNE-SOC-4091` | ☐ |
| TC-SOC03-05 | Biên | 0 sao; 5 ảnh; ảnh thứ 6; chữ quá dài | Đúng giới hạn trên màn | ☐ |
| TC-SOC03-06 | Chính | Đơn COD đã nhận, chưa đối soát | Đánh giá được | ☐ |
| TC-SOC03-07 | Chính | Đơn nhiều món | Đánh giá từng món; xong hết thì đơn hết nút Đánh giá | ☐ |
| TC-SOC03-08 | Chính | Điểm trung bình và số lượng của sản phẩm, shop | Tính tay khớp | ☐ |
| TC-SOC03-09 | Giao diện | Tên người đánh giá | Che bớt theo quy định; không lộ SĐT, email | ☐ |

## UC-SOC-04 — Shop phản hồi

Nơi thao tác: `/seller/reviews`. Kịch bản có sẵn: [2026-11-28-c7](../kich-ban-2026-11-28-c7.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SOC04-01 | Chính | Phản hồi một đánh giá | Khách thấy dưới đánh giá, nhận thông báo | ☐ |
| TC-SOC04-02 | Sai dữ liệu | Phản hồi lần hai | `GNE-SOC-4094` | ☐ |
| TC-SOC04-03 | Biên | 500 và 501 ký tự; chỉ khoảng trắng | Bộ đếm đúng, vượt mức bị chặn | ☐ |
| TC-SOC04-04 | Sai dữ liệu | Nội dung có số điện thoại, viết cách quãng `0 9 1 2...` | `GNE-SOC-4221`; ghi lại cách viết nào lọt | ☐ |
| TC-SOC04-05 | Quyền | Phản hồi đánh giá của shop khác | 404 | ☐ |
| TC-SOC04-06 | Chính | Lọc theo sao, chưa phản hồi | Đúng số lượng | ☐ |

## UC-SOC-05 — Báo cáo và kiểm duyệt đánh giá

Nơi thao tác: `/admin/reviews`. Kịch bản có sẵn: [2026-11-28-c7](../kich-ban-2026-11-28-c7.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SOC05-01 | Chính | Khách báo cáo, nhân viên ẩn | Biến mất; điểm trung bình tính lại; người báo cáo không bị lộ | ☐ |
| TC-SOC05-02 | Chính | Nhân viên giữ lại; sau đó đổi ý hiện lại đánh giá đã ẩn | Đúng tab, có nhật ký | ☐ |
| TC-SOC05-03 | Sai dữ liệu | Báo cáo hai lần; báo cáo đánh giá của mình | `GNE-SOC-4093`; không có nút | ☐ |
| TC-SOC05-04 | Chính | Shop báo cáo 10 đánh giá 1 sao hợp lệ | Không cái nào tự ẩn | ☐ |
| TC-SOC05-05 | Đồng thời | Hai nhân viên cùng xử lý | Người sau được báo | ☐ |
| TC-SOC05-06 | Quyền | Nhân viên không có quyền | Bị chặn | ☐ |
| TC-SOC05-07 | Giao diện | Chữ gợi ý của AI | Nói rõ chỉ để tham khảo, không ghi tên mô hình | ☐ |

## UC-SOC-06 — Theo dõi shop

Nơi thao tác: trang shop, `/account/following`. Kịch bản có sẵn: [2026-11-16-chuc-nang-chung](../kich-ban-2026-11-16-chuc-nang-chung.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SOC06-01 | Chính | Theo dõi, bỏ theo dõi | Số người theo dõi tăng giảm đúng 1 | ☐ |
| TC-SOC06-02 | Đồng thời | Bấm liên tục 10 lần | Số cuối đúng | ☐ |
| TC-SOC06-03 | Sai dữ liệu | Theo dõi shop của mình | `GNE-SOC-4095` | ☐ |
| TC-SOC06-04 | Quyền | Chưa đăng nhập | Mời đăng nhập | ☐ |
| TC-SOC06-05 | Chính | Shop mở Flash Sale | Người theo dõi nhận thông báo | ☐ |
| TC-SOC06-06 | Quyền | Shop bị đình chỉ trong danh sách theo dõi | Không vỡ danh sách, không dẫn tới trang lỗi | ☐ |

## UC-AI-07 — Phân tích cảm xúc đánh giá

Nơi thao tác: `/seller/analytics`. Kịch bản có sẵn: [2026-11-28-c7](../kich-ban-2026-11-28-c7.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-AI07-01 | Chính | Đánh giá khen rõ, chê rõ | Phân loại hợp lý; thống kê của shop thay đổi | ☐ |
| TC-AI07-02 | Biên | Chỉ có sao; chữ tiếng Anh; rất ngắn ("ok") | Không gọi mô hình khi không có chữ; độ tin dưới 0,6 không vào thống kê | ☐ |
| TC-AI07-03 | Chính | Chê mạnh, độ tin từ 0,85 | Được đẩy lên đầu hàng chờ kiểm duyệt, không tự ẩn | ☐ |
| TC-AI07-04 | Sự cố | Tắt AI Worker, gửi đánh giá, bật lại | Đánh giá hiện ngay; kết quả bù sau trong 24 giờ | ☐ |
| TC-AI07-05 | Quyền | Gọi API kết quả sai mã nội bộ | 401 | ☐ |
| TC-AI07-06 | Quyền | Dữ liệu gửi sang AI Worker | Không có tên, email, SĐT | ☐ |
| TC-AI07-07 | Giao diện | Chữ trên biểu đồ | Dùng một từ thống nhất "Trung lập"; có mô tả ngoài màu sắc | ☐ |

## UC-SUP-01 — Tạo yêu cầu trả hàng

Nơi thao tác: `/orders/[id]`. Kịch bản có sẵn: [2026-12-04-c8](../kich-ban-2026-12-04-c8.md), [ra-soat](../kich-ban-ra-soat.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SUP01-01 | Chính | Hàng lỗi, có ảnh và video, chọn trả hàng và hoàn tiền | Yêu cầu có mã `RFN-`; shop có 48 giờ; hiện số tiền dự kiến | ☐ |
| TC-SUP01-02 | Chính | Chỉ trả 1 trong 3 cái; trả một món trong đơn nhiều món | Số tiền đúng công thức policy mục 11 | ☐ |
| TC-SUP01-03 | Biên | Giao cách đây 6 ngày 23 giờ; 7 ngày 1 phút | Trường hợp sau nút ẩn, API `GNE-SUP-4092` | ☐ |
| TC-SUP01-04 | Sai dữ liệu | Thiếu ảnh hoặc thiếu video | `GNE-SUP-4221`; riêng "Không nhận được hàng" không đòi | ☐ |
| TC-SUP01-05 | Sai dữ liệu | Số lượng vượt đã mua; cộng dồn hai lần trả vượt | `GNE-SUP-4222` | ☐ |
| TC-SUP01-06 | Sai dữ liệu | Đã có yêu cầu mở | Không tạo thêm | ☐ |
| TC-SUP01-07 | Chính | Đơn COD, VietQR | Đòi tài khoản nhận tiền; VNPay không đòi | ☐ |
| TC-SUP01-08 | Sai dữ liệu | Đơn đã giải ngân cho shop | Không nhận yêu cầu | ☐ |
| TC-SUP01-09 | Quyền | Gửi yêu cầu cho đơn người khác | 404 | ☐ |
| TC-SUP01-10 | Chính | Danh sách lý do | Không có "đổi ý"; trang chính sách cũng không hứa đổi ý (plan CS02) | ☐ |
| TC-SUP01-11 | Đồng thời | Gửi hai lần | Một yêu cầu | ☐ |

## UC-SUP-02 — Shop xử lý yêu cầu

Nơi thao tác: `/seller/returns`. Kịch bản có sẵn: [2026-12-04-c8](../kich-ban-2026-12-04-c8.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SUP02-01 | Chính | Đồng ý hoàn tiền không cần trả hàng | Chuyển hoàn tiền ngay | ☐ |
| TC-SUP02-02 | Chính | Đồng ý nhận lại hàng › khách gửi › shop nhận | Tạo vận đơn chiều về; nhận xong mới hoàn | ☐ |
| TC-SUP02-03 | Chính | Yêu cầu bổ sung bằng chứng | Khách có 48 giờ; nộp xong shop có lại 48 giờ | ☐ |
| TC-SUP02-04 | Sai dữ liệu | Yêu cầu bổ sung lần hai | `GNE-SUP-4091` | ☐ |
| TC-SUP02-05 | Hết hạn | Shop im lặng 48 giờ | Tự đồng ý theo phương án khách chọn | ☐ |
| TC-SUP02-06 | Hết hạn | Shop im lặng, lý do do hãng | Chuyển sàn xử lý, không tự hoàn | ☐ |
| TC-SUP02-07 | Chính | Shop từ chối › khách chấp nhận | Đóng; khách thấy "Bạn đã chấp nhận", kèm lý do của shop | ☐ |
| TC-SUP02-08 | Hết hạn | Shop từ chối › khách im lặng 48 giờ | Đóng; câu báo nói **quá hạn khiếu nại**, không nói khách đã chấp nhận (plan SL02) | ☐ |
| TC-SUP02-09 | Hết hạn | Khách không bổ sung bằng chứng trong 48 giờ | Đóng; câu báo nói đúng lý do đó, không đổ cho shop từ chối (plan SL02) | ☐ |
| TC-SUP02-10 | Hết hạn | Khách không gửi hàng trong 7 ngày | "Trả hàng không thành", có nhãn và giải thích ở trang của khách, không hiện khóa dịch thô (plan SL02) | ☐ |
| TC-SUP02-11 | Sai dữ liệu | Shop thao tác khi yêu cầu đã sang bước khác | `GNE-SUP-4093` | ☐ |
| TC-SUP02-12 | Quyền | Shop khác mở yêu cầu | `GNE-SUP-4041` | ☐ |

## UC-SUP-03 — Sàn phân xử

Nơi thao tác: `/admin/refunds`. Kịch bản có sẵn: [2026-12-04-c8](../kich-ban-2026-12-04-c8.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SUP03-01 | Chính | Hoàn tiền ngay; trả hàng rồi hoàn; bác; lỗi hãng | Mỗi phán quyết ra đúng kết quả cho khách, shop, sàn | ☐ |
| TC-SUP03-02 | Chính | Hàng giả được xác minh | Hoàn 100% phần khiếu nại, không hơn; khóa sản phẩm, cảnh báo shop | ☐ |
| TC-SUP03-03 | Chính | Lỗi hãng | Khách được hoàn, shop vẫn nhận tiền, có khoản đòi hãng | ☐ |
| TC-SUP03-04 | Chính | Sàn bác yêu cầu | Khách thấy "Genie đã xem xét", kèm ghi chú của sàn; không ghi "Shop nhắn" (plan SL02) | ☐ |
| TC-SUP03-05 | Sai dữ liệu | Không nhập kết luận | Không thực thi được | ☐ |
| TC-SUP03-06 | Đồng thời | Hai nhân viên cùng phán quyết | Một phán quyết có hiệu lực; `GNE-SUP-4093` | ☐ |
| TC-SUP03-07 | Chính | Yêu cầu của đơn mất hàng trong danh sách | Lý do hiện "Hàng thất lạc", không hiện khóa thô (plan SL02) | ☐ |
| TC-SUP03-08 | Chính | Xem bằng chứng ảnh, video | Phóng to, phát được; lỗi tải có câu báo | ☐ |
| TC-SUP03-09 | Quyền | Nhân viên không có quyền tranh chấp | Bị chặn | ☐ |

## UC-SUP-04 — Hoàn tiền

Nơi thao tác: `/admin/refunds`. Kịch bản có sẵn: [2026-12-04-c8](../kich-ban-2026-12-04-c8.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-SUP04-01 | Chính | VNPay toàn phần, một phần | Đúng số tiền; đơn "Đã hoàn tiền" hoặc "một phần" | ☐ |
| TC-SUP04-02 | Chính | VietQR: nhân viên chuyển, SePay báo tiền ra `TRRF` | Tự hoàn tất, khách có thư | ☐ |
| TC-SUP04-03 | Chính | COD đã đối soát; COD chưa đối soát | Chuyển khoản như trên; trường hợp sau chờ đối soát xong | ☐ |
| TC-SUP04-04 | Biên | Trả hết; trả từng phần tới hết trong hai lần | Ship hoàn ở lần cuối; tổng hai lần bằng đúng một lần trả hết | ☐ |
| TC-SUP04-05 | Chính | Shop có lỗi, ký quỹ không đủ trả ship | Trừ ký quỹ, rồi ví, rồi ghi nợ | ☐ |
| TC-SUP04-06 | Chính | Đơn dùng Điểm, phần trả chỉ gồm Điểm | Trả Điểm, đóng yêu cầu, không có lệnh tiền | ☐ |
| TC-SUP04-07 | Sự cố | VNPay từ chối hoàn; VNPay không trả lời truy vấn | Nhân viên thử lại; `GNE-SUP-4094`, phải tự kiểm và ghi kết quả mới đổi sang chuyển tay | ☐ |
| TC-SUP04-08 | Biên | Chuyển nhầm số tiền; nhầm nội dung | Không tự hoàn tất; vào giao dịch chưa khớp | ☐ |
| TC-SUP04-09 | Đồng thời | Bấm Đã chuyển khoản cùng lúc webhook về | Ghi một lần | ☐ |
| TC-SUP04-10 | Đồng thời | Bấm Hoàn tiền hai lần | Một lệnh | ☐ |
| TC-SUP04-11 | Chính | Chạy đối soát sau từng ca | Mọi khối 0 dòng | ☐ |
| TC-SUP04-12 | Sự cố | **[khóa]** Hoàn thật ở VNPay sandbox | Ghi mã trả về; mã 99 của sandbox không phải lỗi của Genie | ☐ |

## UC-NOT-01 — Thông báo trong ứng dụng

Nơi thao tác: chuông thông báo. Kịch bản có sẵn: [2026-11-26-thong-bao](../kich-ban-2026-11-26-thong-bao.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-NOT01-01 | Chính | Đơn đổi trạng thái khi đang mở trang | Chuông tăng ngay, bấm mở đúng đơn | ☐ |
| TC-NOT01-02 | Chính | Đọc một, đọc hết, xóa | Số chưa đọc đúng ở mọi tab | ☐ |
| TC-NOT01-03 | Chính | Lọc theo nhóm | Đúng nhóm; nhóm trống có câu báo | ☐ |
| TC-NOT01-04 | Đồng thời | Hai tab cùng mở | Đọc ở tab này thì tab kia giảm theo | ☐ |
| TC-NOT01-05 | Sự cố | Rớt mạng lúc có thông báo | Có mạng lại vẫn thấy trong danh sách | ☐ |
| TC-NOT01-06 | Quyền | Đăng xuất, đăng nhập người khác cùng máy | Không còn thông báo người cũ | ☐ |
| TC-NOT01-07 | Chính | Chủ shop vừa mua vừa bán | Thông báo tách theo vai | ☐ |
| TC-NOT01-08 | Biên | Bấm thông báo của đơn, sản phẩm đã xóa | Trang báo không còn, không trắng | ☐ |
| TC-NOT01-09 | Giao diện | Nội dung thông báo | Không có mã trạng thái tiếng Anh | ☐ |

## UC-NOT-03 — Email giao dịch

Nơi thao tác: Mailpit. Kịch bản có sẵn: [2026-12-06-c11](../kich-ban-2026-12-06-c11.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-NOT03-01 | Chính | Đi một vòng: đặt, giao, hoàn, rút tiền, KYC | Mỗi việc một thư, đúng người, đúng số tiền | ☐ |
| TC-NOT03-02 | Giao diện | Mở từng mẫu thư ở 360 px và máy tính | Đọc được, nút đúng tên miền, có bản chữ thường | ☐ |
| TC-NOT03-03 | Sự cố | Tắt máy chủ thư rồi bật | Thử lại sau 1, 5, 25 phút; việc chính không bị ảnh hưởng | ☐ |
| TC-NOT03-04 | Sự cố | Tắt quá 3 lần thử | Đánh dấu lỗi, không gửi mãi | ☐ |
| TC-NOT03-05 | Đồng thời | Việc bị hủy giữa chừng (giao dịch CSDL lỗi) | Không có thư báo sai | ☐ |
| TC-NOT03-06 | Biên | Tên sản phẩm có ký tự đặc biệt, tên rất dài | Không vỡ thư, không chạy mã | ☐ |
| TC-NOT03-07 | Chính | Khách đổi email khi còn thư chờ | Thư gửi tới email mới theo đặc tả | ☐ |
| TC-NOT03-08 | Quyền | Nội dung thư | Không có mật khẩu, số tài khoản đầy đủ, CCCD | ☐ |

## UC-NOT-05 — Thông báo toàn sàn

Nơi thao tác: `/admin/notifications`. Kịch bản có sẵn: [2026-11-26-thong-bao](../kich-ban-2026-11-26-thong-bao.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-NOT05-01 | Chính | Gửi tất cả, chỉ khách, chỉ người bán, danh sách email | Đúng người nhận; người khác không thấy | ☐ |
| TC-NOT05-02 | Chính | Hẹn giờ | Phát đúng giờ, lệch không quá 30 giây | ☐ |
| TC-NOT05-03 | Sai dữ liệu | Danh sách rỗng, email không tồn tại | `GNE-NOT-4221`, chỉ ra email sai | ☐ |
| TC-NOT05-04 | Sai dữ liệu | Sửa sau khi phát | `GNE-NOT-4091` | ☐ |
| TC-NOT05-05 | Chính | Xóa thông báo đã phát | Biến khỏi hộp thư mọi người | ☐ |
| TC-NOT05-06 | Chính | Người đăng ký sau khi phát | Theo đúng đặc tả, ghi lại kết quả thấy được | ☐ |
| TC-NOT05-07 | Biên | Hẹn giờ ở quá khứ; tiêu đề quá dài | Báo lỗi ở ô | ☐ |
| TC-NOT05-08 | Quyền | Nhân viên không có quyền | Bị chặn | ☐ |
| TC-NOT05-09 | Đồng thời | Bấm Phát hai lần | Mỗi người một thông báo | ☐ |
