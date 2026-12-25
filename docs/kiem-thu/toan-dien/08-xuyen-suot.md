# Kịch bản toàn diện: Luồng xuyên suốt nhiều phân hệ

Phạm vi: Các chuỗi đi qua nhiều use case; mã trong ngoặc là use case chạm tới.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: CSDL thử vừa nạp lại dữ liệu mẫu; ba trình duyệt cho khách, shop, nhân viên.
- Chạy sau khi các file 01 đến 07 đạt. Mỗi luồng là một lượt liền mạch; bước nào sai thì dừng và ghi lỗi tại bước đó. Kết thúc mỗi luồng chạy `scripts/sql/ledger-reconciliation.sql`.

## E2E-01 — Từ người lạ tới người bán có tiền trong tài khoản

Nơi thao tác: nhiều màn.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-01-01 | Chính | Đăng ký › mở shop › nộp hồ sơ › nhân viên duyệt › lưu kho › đăng sản phẩm › duyệt sản phẩm (AUTH-01, VND-01 đến 05, CAT-09, CAT-13) | Khách khác tìm thấy sản phẩm, không bước nào phải sửa CSDL | ☐ |
| TC-E2E-01-02 | Chính | Khách thứ hai mua bằng VNPay › shop giao › khách nhận › giải ngân › shop rút › nhân viên chi (ORD-07, PAY-01, LOG-01 đến 03, ORD-11, PAY-07, ADM-04, ADM-05) | Số thực nhận khớp tính tay ở đơn, ví, sổ cái, thư báo | ☐ |
| TC-E2E-01-03 | Chính | Xem lại từ đầu bằng Nhật ký hệ thống (ADM-07) | Đủ dấu vết các bước nhạy cảm | ☐ |

## E2E-02 — Một phiên hai shop, một đơn hủy, một đơn trả hàng

Nơi thao tác: nhiều màn.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-02-01 | Chính | Khách dùng voucher shop, voucher sàn, miễn ship, Điểm; trả VietQR (PRO-04, PRO-10, PAY-03) | Tổng khớp lời giải tính tay từng dòng | ☐ |
| TC-E2E-02-02 | Chính | Shop A từ chối; shop B giao; khách trả một phần (LOG-16, SUP-01, SUP-02, SUP-04) | Tiền hoàn hai lần cộng lại không vượt số đã trả; voucher sàn không được trả lượt vì shop B vẫn bán | ☐ |
| TC-E2E-02-03 | Chính | Shop B nhận phần còn lại | Khách + shop + sàn cộng lại bằng tiền của phiên | ☐ |

## E2E-03 — COD trọn vòng

Nơi thao tác: nhiều màn.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-03-01 | Chính | Đặt COD › giao › khách xác nhận sớm › đánh giá › đối soát COD › giải ngân (ORD-07, ORD-11, SOC-03, LOG-03, PAY-07) | Shop chỉ có tiền sau đối soát; 50 Điểm vào ngay lúc đánh giá | ☐ |
| TC-E2E-03-02 | Chính | Lặp lại nhưng khách không nhận hàng, hãng hoàn về, shop giao lại lần hai (LOG-03) | Hai vận đơn trong lịch sử; phí giao lại shop chịu | ☐ |

## E2E-04 — Khóa shop giữa lúc đang bán

Nơi thao tác: nhiều màn.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-04-01 | Chính | Shop có: đơn chờ thanh toán, đơn đã trả chưa giao, đơn đang giao, yêu cầu trả hàng, lệnh rút, Flash Sale, voucher. Admin khóa chủ shop (ADM-03) | Mọi thứ của shop rời storefront; không mua thêm được ở bất cứ lối nào | ☐ |
| TC-E2E-04-02 | Chính | Khách của từng đơn mở lại đơn | Hủy được đơn chưa giao và nhận lại tiền; đơn đang giao chạy tiếp; yêu cầu trả hàng tự xử theo hạn 48 giờ | ☐ |
| TC-E2E-04-03 | Chính | Admin mở khóa | Hàng bán lại, số dư và lệnh rút không mất | ☐ |

## E2E-05 — Flash Sale đông người

Nơi thao tác: script và giao diện.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-05-01 | Đồng thời | 20 khách tranh 1 suất, 5 người bỏ thanh toán (PRO-05, PRO-06, ORD-08) | Không bán vượt; suất bị bỏ trả lại sau 15 phút | ☐ |
| TC-E2E-05-02 | Chính | Hết giờ khi còn khách đang ở checkout | Câu báo giá đổi trước khi đặt | ☐ |

## E2E-06 — Trọn đời một tài khoản

Nơi thao tác: nhiều màn.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-06-01 | Chính | Đăng ký › đổi email › đổi mật khẩu › liên kết Google › mua › đánh giá › xóa tài khoản › tua 31 ngày (AUTH) | Dữ liệu cá nhân bị ẩn, đơn và sổ sách còn; đăng ký lại bằng email đó được | ☐ |

## E2E-07 — Hệ thống bị gián đoạn

Nơi thao tác: tắt từng dịch vụ.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-07-01 | Sự cố | Tắt Redis trong lúc đang mua | Xem hàng vẫn được; đặt hàng, rút tiền từ chối rõ ràng, không tạo đơn dở | ☐ |
| TC-E2E-07-02 | Sự cố | Tắt kho tệp | Trang vẫn mở, ảnh có khung thay thế; tải tệp báo lỗi, không mất form | ☐ |
| TC-E2E-07-03 | Sự cố | Tắt máy chủ thư, AI Worker | Đơn, KYC, đánh giá vẫn chạy; phần còn thiếu tự bù khi bật lại | ☐ |
| TC-E2E-07-04 | Sự cố | Tắt backend, mở trang chủ, danh mục, sản phẩm, Kênh Người bán, Admin | Trang báo bảo trì hoặc lỗi có nút thử lại, mã 503 với trang công khai; không báo nhầm "không tìm thấy" | ☐ |
| TC-E2E-07-05 | Sự cố | Khởi động lại backend khi đang có đơn chờ thanh toán, KYC đang chấm, thư đang chờ | Tất cả chạy tiếp, không kẹt, không lặp | ☐ |

## E2E-08 — Soát giao diện mọi màn

Nơi thao tác: ba bề mặt.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-08-01 | Giao diện | Mở từng màn trong thanh điều hướng của khách, Kênh Người bán, Admin | Mục nào cũng mở được; mục đang đứng được làm nổi; không có liên kết chết ở chân trang | ☐ |
| TC-E2E-08-02 | Giao diện | Khổ 360, 768, 1280 px | Không cuộn ngang cả trang, nút chính luôn bấm được | ☐ |
| TC-E2E-08-03 | Giao diện | Đủ 9 giao diện màu (`?theme=`) | Chữ đọc được trên mọi nền, nhất là nhãn trạng thái và nút khóa | ☐ |
| TC-E2E-08-04 | Giao diện | Chuyển tiếng Anh, đi hết một vòng mua và một vòng bán | Không lẫn tiếng Việt, không có khóa dạng `a.b.c`, tiền và ngày đúng dạng | ☐ |
| TC-E2E-08-05 | Giao diện | Đọc chữ như một người chưa từng làm phần mềm | Không gặp từ kỹ thuật trong danh sách cấm (plan CU07); mọi con số có đơn vị | ☐ |
| TC-E2E-08-06 | Giao diện | Chỉ dùng bàn phím: mua một món, duyệt một hồ sơ | Thấy rõ ô đang đứng; Esc đóng hộp thoại; không mất dữ liệu đang nhập | ☐ |
| TC-E2E-08-07 | Giao diện | Mỗi danh sách: chưa có dữ liệu, lọc không ra, đang tải, tải lỗi | Bốn trạng thái khác nhau, có việc để làm tiếp | ☐ |
| TC-E2E-08-08 | Giao diện | Bảng điều khiển trình duyệt trên mọi màn | Không lỗi đỏ, không yêu cầu 404 | ☐ |

## E2E-09 — Kiểm quyền chéo

Nơi thao tác: gọi API.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-09-01 | Quyền | Mỗi nhóm `/me`, `/seller`, `/admin`: gọi khi chưa đăng nhập, sai vai trò, đúng vai trò sai chủ | 401, 403, 404 theo thứ tự; không trường hợp nào trả dữ liệu | ☐ |
| TC-E2E-09-02 | Quyền | Đổi id trong đường dẫn: đơn, địa chỉ, hội thoại, yêu cầu trả hàng, voucher shop, sản phẩm, phiên đăng nhập | Không xem, không sửa được của người khác | ☐ |
| TC-E2E-09-03 | Quyền | Gửi thêm trường lạ (`role`, `status`, `price`, `user_id`) trong thân yêu cầu | Bị bỏ qua hoặc từ chối, không đổi dữ liệu | ☐ |
| TC-E2E-09-04 | Quyền | Trang chỉ dành cho dev: `/dev/ui`, `/api/v1/dev/...` ở bản production | Không mở được | ☐ |

## E2E-10 — Nội dung trang chính sách

Nơi thao tác: `/policies/[slug]`.

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-E2E-10-01 | Giao diện | Mở cả các trang chính sách từ chân trang | Mở được, một tiêu đề chính, không có chữ giữ chỗ "1900 xxxx" | ☐ |
| TC-E2E-10-02 | Chính | Đối chiếu từng con số (hạn trả hàng, thời gian giữ tiền, hoa hồng, mức hoàn hàng giả) với hệ thống | Khớp (plan CS01 đến CS04); trang nào hứa điều hệ thống không làm thì ghi lỗi | ☐ |
