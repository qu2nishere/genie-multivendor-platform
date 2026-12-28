# Nhật ký thay đổi

Mỗi phiên bản ghi những gì người dùng hoặc người vận hành thấy khác đi. Danh sách từng commit: `npm run changelog`.
Chi tiết và lý do của mỗi mục nằm trong thư mục `plan/` cùng ngày. Đánh số theo SemVer.

## [Unreleased]

- Nút Zalo ở trang đăng nhập và đăng ký tạm khóa, rê chuột vào hiện "Tính năng đang được phát triển".
- Trang Liên kết đăng nhập ẩn dòng Zalo; tài khoản đã liên kết Zalo từ trước vẫn thấy để gỡ.
- Bấm Đăng ký khi chưa đồng ý với điều khoản và chính sách thì hiện dòng nhắc màu đỏ trên nút, tích vào thì ẩn.

## [0.2.3] - 2026-12-25

- Nút đăng nhập và liên kết Zalo dùng đúng logo Zalo.

## [0.2.2] - 2026-12-25

- Trang giỏ hàng nói rõ món nào khách đã thêm trước khi đăng nhập, dòng này ở đó tới khi bấm "Đã hiểu".

## [0.2.1] - 2026-12-25

- Công tắc riêng cho từng cổng thanh toán: `VNPAY_MODE`, `SEPAY_MODE`; không khai thì theo `PAYMENT_MODE`.
- SePay giả lập: màn chuyển khoản không còn hiện mã ngân hàng quét được, thay bằng thông báo và nút giả lập.

## [0.2.0] - 2026-12-25

### Cần làm khi nâng cấp

- Chạy migration `V36` đến `V49` (tự động khi khởi động). `V46` thêm danh sách mã nhật ký hợp lệ: chạy
  `SELECT DISTINCT action_type FROM system_logs` trên CSDL thật trước, có mã lạ thì xử lý xong mới nâng cấp.
- `deploy/.env` cần đủ các nhóm trong `PUBLIC_REAL_API` như `deploy/.env.example`, và các biến mới `GHN_MODE`, `GHTK_MODE`,
  `GHN_PICKUP_MODE`, `VNPAY_MIN_AMOUNT`, `VIETQR_MIN_AMOUNT`, `CHECKOUT_MIN_NET_GOODS`.
- Lấy `deploy/scripts/deploy.sh`, `deploy/nginx/`, `deploy/backup/` bản mới trên máy chủ: `deploy.sh` nạp lại nginx sau khi thay container.
- Máy chủ đã nạp dữ liệu mẫu: giữ `GENIE_SEED_DEMO=true` và khóa bốn tài khoản nội bộ mẫu.
- Có máy đứng trước backend mà mang địa chỉ công khai (CDN, cân bằng tải) thì khai vào `genie.security.trusted-proxies` (ADR 0013).

### Thêm

- **Vận chuyển** (12-18): khách chọn hãng lúc đặt hàng; hàng bị hãng trả về thì shop chọn giao lại hoặc hoàn tiền; phí ship GHTK.
- **Tiền** (12-22): shop tự chịu phí ship; mức tối thiểu cho VNPay và VietQR; voucher freeship của sàn chọn được shop áp dụng;
  phí ship trả hàng tính cho bên có lỗi; ghi nợ shop và trừ dần vào các đơn sau.
- **Sổ cái** (12-22, 12-23): khớp lại giao dịch ngân hàng, xử lý hàng thất lạc và đòi hãng, hoàn khoản khách trả trùng, tất toán
  với cổng thanh toán và hãng vận chuyển, đối soát hằng đêm.
- **Sàn** (12-23): hoa hồng riêng cho từng shop, chọn ngành 3 cấp khi tạo voucher, nhật ký thay đổi danh mục.
- **Shop** (12-23): tìm nhanh đơn và sản phẩm, nhắc đánh giá tiêu cực.
- **Khách** (12-23, 12-24): trang chiến dịch, đổi email đăng nhập, đánh giá đơn COD ngay sau khi bấm "Đã nhận hàng".
- **Danh sách và bộ lọc** (12-24): phân trang ở các màn quản trị, trang và bộ lọc nằm trên đường dẫn; lọc đơn theo ngày và SKU;
  lọc thêm ở các màn shop, sàn; ô chọn ngày, ngày giờ và khoảng ngày riêng.
- **Quản trị người dùng** (12-24): số đơn, số cảnh báo, bộ đếm trên thanh đầu trang có số thật.
- **Email** (12-24): shop nhận thư khi kiện hàng bị thất lạc.
- **Thông báo cho shop** (12-24): sản phẩm được duyệt, bị từ chối, bị khóa, được mở khóa; đề xuất danh mục được duyệt hoặc bị từ chối.

- **Đơn trễ bàn giao** (12-25): quá hạn thì nhắc shop và báo khách, trễ 6 ngày thì cảnh báo, đủ 7 ngày thì đơn tự hủy và hoàn đủ tiền.
  Tắt bằng `ORDER_HANDOVER_ENABLED=false` khi hãng vận chuyển gặp sự cố diện rộng.
- **Trạng thái shop** (12-25): trang shop và trang sản phẩm ghi đúng shop có đang trực tuyến hay không.

### Sửa

- Một khách mở nhiều trang làm khách khác bị chặn vì quá lượt gọi (12-24).
- Backend tắt thì trang báo "không tìm thấy" hoặc trắng; nay có trang báo bận riêng (12-24).
- Danh sách chọn bị khung hộp thoại cắt mất; bấm Esc đóng danh sách làm đóng luôn hộp thoại (12-24).
- Đóng hộp thoại khi đang nhập dở mà không hỏi (12-24).
- Người đóng gói thấy mã SKU thay vì "Đen / 42" (12-24).
- Gõ `%` hoặc `_` vào ô tìm kiếm ra cả danh sách; tên thuộc tính của ngành cha không hiện (12-24).
- Xóa được tài khoản chủ shop khi ví hoặc ký quỹ còn tiền (12-24).
- Tràn ngang ở khổ điện thoại, câu báo danh sách rỗng, chữ và số trong bảng (12-24).
- `.env`: ghi chú cuối dòng bị tính vào giá trị (12-24).
- Khách chuyển khoản lại mã đã trả, hoặc trả vào mã cũ sau khi đổi cách thanh toán, không có cách nào nhận lại tiền; nay tự có lệnh
  hoàn đúng số vừa trả (12-24).
- Hồ sơ mở shop có mặt sau CCCD sai số kiểm tra vẫn có thể được duyệt tự động; nay chuyển cho người duyệt (12-24).
- Tài khoản GHN mới từ chối báo phí cho đơn trên 500.000đ; nay chỉnh được mức khai giá qua `GHN_MAX_DECLARED_VALUE` (12-24).
- Backend tắt ngay sau khi shop nộp hồ sơ mở shop thì hồ sơ nằm chờ mãi; nay sau 1 phút tự chuyển cho người duyệt (12-24).
- Hoàn tiền VNPay thất bại mà VNPay không trả lời truy vấn thì nhân viên không có cách nào chuyển khoản tay; nay tự kiểm trên cổng
  VNPay, ghi lại kết quả rồi chuyển được (12-24).
- Google gỡ model Gemini đang cấu hình thì sản phẩm không được sàng lọc; nay chuyển ngay sang model dự phòng (12-24).
- Vận đơn GHN tạo ra không khai giá trị hàng nên mất hàng chỉ được đền mức tối thiểu; nay khai đúng như lúc báo phí (12-24).
- Đóng trang VNPay rồi bấm thanh toán lại thì VNPay từ chối vì trùng mã giao dịch; nay mỗi lần trả lại có mã mới (12-24).
- Hoàn tiền VNPay lỗi thì nhân viên thấy đúng mã và câu báo của VNPay, không còn ghi nhầm là sai chữ ký (12-24).
- Ô chọn số lượng có viền khi đi bằng phím Tab; chữ mờ ở chân trang đủ tương phản trên giao diện Sleeve (12-24).
- Tải lại trang thật nhanh hoặc mở hai tab cùng lúc không còn bị đẩy ra màn đăng nhập (12-24).
- Bản production: backend không khởi động được vì không ghi được log; ảnh xem trước, nén ảnh và phiếu giao hàng bị chính sách bảo mật của nginx chặn; container web luôn bị báo hỏng; image web có thể lẫn `web/.env` và thư viện của máy dev (12-24).
- Hãng tìm lại được kiện báo mất: bấm Bỏ qua khoản đòi mà chưa có tin mới của hãng thì khoản đòi tự mở lại, đơn kẹt (12-24).
- Đối soát hằng đêm báo nhầm "ký quỹ kẹt" cho đơn đang chờ nhân viên chuyển khoản hoàn (12-24).
- Kết quả kiểm duyệt của AI đôi khi bị bỏ qua, hàng cấm nằm lại hàng chờ thay vì bị từ chối ngay (12-24).
- Mô tả API ở `/v3/api-docs` ghi sai tên trường và lẫn thân yêu cầu giữa các API (12-24).
- Sổ cái và tiền trả shop sai khi ký quỹ đang phong tỏa; khoản hoàn bị trừ hai lần khỏi doanh thu shop (12-23).

- Hàng của shop bị khóa hoặc chưa xác minh vẫn đặt mua được từ giỏ, danh sách yêu thích và Flash Sale; nay ngừng bán ở mọi nơi, khách
  đang có đơn được báo và tự hủy được (12-25).
- Yêu cầu trả hàng bị đóng mà khách không biết lý do (12-25).
- Bước quay mặt, nháy mắt giả lúc chụp ảnh mở shop; nay chỉ hướng dẫn chụp ảnh, đúng với việc hệ thống thật sự kiểm (12-25).
- Từ kỹ thuật, từ viết tắt và mã thô trên giao diện và trong tệp CSV của khách, shop và trang quản trị (12-25).
- Cảnh báo cho nhân viên về hoàn tiền, giao dịch chưa khớp dẫn tới trang không tồn tại (12-25).
- Trang chính sách ghi khác cách hệ thống chạy, có cam kết không kiểm chứng được, dẫn văn bản pháp luật đã hết hiệu lực (12-25).

### Gỡ bỏ

- Voucher freeship do shop phát hành và voucher đồng tài trợ (12-22). Dữ liệu cũ vẫn đọc được.
- Phân cụm khách hàng khỏi phạm vi (12-23).
- Các lớp và gói trống ở backend (12-24).

### Nội bộ

- Chỉ mục cho các khóa ngoại còn thiếu (`V47`).
- Phép kiểm tài liệu khớp code chạy trong CI; bộ Playwright cho lỗi giao diện đã gặp; file gọi mẫu cho mọi nhóm API.
- Đồng bộ lại toàn bộ tài liệu trong `docs/`.

## [0.1.0] - 2026-12-18

Bản gộp đầu tiên lên `main`. Đủ luồng mua, bán và vận hành trên máy dev; các dịch vụ ngoài chạy giả lập khi chưa có khóa.

- **Giao diện** (từ 11-11): Storefront, Seller Center, Admin Portal; 9 theme; tiếng Việt và tiếng Anh.
- **Tài khoản** (11-14 → 11-24): đăng ký, đăng nhập, Google, quên mật khẩu, địa chỉ, thiết bị, xóa tài khoản; nhân viên và 13 quyền; khóa có thời hạn.
- **Mở shop và KYC** (11-16 → 11-25): hồ sơ mã hóa, AI đọc QR, MRZ và so khuôn mặt, kho lấy hàng.
- **Sản phẩm** (11-17 → 11-28): tìm kiếm tiếng Việt, trang sản phẩm, danh mục và thuộc tính, đăng bán, kiểm duyệt bằng Gemini và bằng người.
- **Mua hàng** (11-25 → 12-03): giỏ, đặt hàng, giữ hàng 15 phút, voucher shop và sàn, Điểm Genie, Flash Sale.
- **Thanh toán** (11-28 → 12-06): VNPay, VietQR qua SePay, COD, ký quỹ, sổ cái, ví shop và rút tiền.
- **Vận chuyển** (11-30 → 12-04): vận đơn, theo dõi hành trình, đối soát COD.
- **Sau bán hàng** (11-30 → 12-05): nhận hàng, hủy, mua lại, đánh giá có phân tích cảm xúc, trả hàng, tranh chấp, hoàn tiền.
- **Liên lạc** (11-26 → 12-06): thông báo thời gian thực, chat với shop, email giao dịch.
- **Báo cáo** (12-05 → 12-06): doanh thu shop, tổng quan sàn, chế độ nghỉ.
- **Triển khai**: file compose production, sao lưu, workflow phát hành và triển khai (chưa chạy lần nào).

[Unreleased]: https://github.com/qu2nishere/genie-multivendor-platform/compare/v0.1.0...develop
[0.1.0]: https://github.com/qu2nishere/genie-multivendor-platform/releases/tag/v0.1.0
