# Kịch bản kiểm thử chuyên sâu: sửa lỗi sau quét toàn diện 2026-12-23

> Plan và tiến độ: [README](../../plan/2026-12-23/quet-toan-dien/README.md) · [backend](../../plan/2026-12-23/quet-toan-dien/progress_backend.md) · [giao diện](../../plan/2026-12-23/quet-toan-dien/progress_giao_dien.md) · [chạy thật](../../plan/2026-12-23/quet-toan-dien/progress_chay_that.md)
> Chuẩn bị môi trường: [huong-dan-chay-local.md](../huong-dan-chay-local.md)

Mỗi ca ghi **vì sao dễ sai** để người chạy biết phải nhìn vào đâu. Cột **Kết quả** do người chạy điền: `☑` đạt, `☒` sai kèm ghi chú.

## 1. Chuẩn bị

| Nơi | Giá trị |
|---|---|
| `.env` | `GENIE_SEED_DEMO=true`, `PAYMENT_MODE=stub`, `CARRIER_MODE=stub`, `GHN_MODE=stub` |
| `web/.env` | `PUBLIC_REAL_API` chép nguyên từ `web/.env.example`; kiểm bằng `node scripts/check-api-flags.mjs` |
| Tài khoản, mật khẩu `Genie@123` | Khách kiêm chủ shop TechZone `mai.tran@gmail.com` · Admin `yen.dh@genie.example` · Moderator `phat.nt@genie.example` · Tài chính `linh.tm@genie.example` · CSKH `truc.ht@genie.example` |
| Khổ màn | Điện thoại 360 × 780, máy tính bảng 768 × 1024, máy tính 1280 × 900 (DevTools › Toggle device toolbar) |
| Trình duyệt | Chrome là chính; các ca ghi *(đa trình duyệt)* chạy thêm Firefox và một điện thoại thật |

## 2. Test tự động phủ phần giao diện

Chạy trong `web/`: `npx playwright test <tên spec>`. Dữ liệu mẫu, không cần backend.

| Spec | Phủ | Đã thử đưa lỗi cũ vào |
|---|---|---|
| `floating.spec.ts` | Danh sách thả xuống ở 14 màn, cả trong hộp thoại: thấy và bấm được mục cuối | Có: danh sách vẽ trong khung thì 12 ca đỏ |
| `dialogs.spec.ts` | 21 hộp thoại có ô nhập: gõ dở, bấm Esc, chữ còn nguyên; hỏi lại khi bấm X, Hủy, nền | Có: bỏ câu hỏi lại thì 22 ca đỏ |
| `dates.spec.ts` | Ô ngày, ô ngày giờ: giới hạn, lỗi ngay khi chọn sai | |
| `paging.spec.ts` | 125 dòng: số trang, Xem thêm, quay lại bằng nút Back | |
| `filters.spec.ts` | Bộ lọc nằm trên URL, xóa bộ lọc, câu báo lọc không ra | |
| `layout.spec.ts` | Đầu trang một dòng, ngăn kéo menu, thẻ sản phẩm, bảng banner, nút loại voucher | |
| `pages.spec.ts` | 72 trang ở 360 và 1280 px: không tràn ngang, không lỗi JavaScript, không lộ khóa dịch, nút nào cũng có tên | Có: đầu trang rộng 1500 px thì đỏ |

Luật ESLint chặn `<select>` và ô ngày thô viết thẳng ngoài `shared/ui`.

## 3. Giao diện: ca thử tay

### 3.1 Danh sách thả xuống

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-UI-01 | Khách | Sổ địa chỉ › Thêm địa chỉ mới, mở ô Tỉnh rồi ô Phường | Danh sách đè lên hộp thoại, cuộn tới mục cuối và chọn được | Hộp thoại có vùng cuộn, trước đây cắt mất danh sách | |
| TC-UI-02 | Khách | Như trên, gõ "ho chi" không dấu, chọn bằng Enter | Lọc ra TP. Hồ Chí Minh; chọn xong con trỏ về lại ô | Tìm không dấu; mất chỗ đang đứng của bàn phím | |
| TC-UI-03 | Khách | Đang chọn dở ở TC-UI-01, đổi Tỉnh khác | Ô Phường trở về trống, danh sách phường là của tỉnh mới | Phường cũ thuộc tỉnh khác vẫn được gửi đi | |
| TC-UI-04 | Admin | Banner › Thêm banner, mở ô ở gần đáy màn hình | Danh sách mở ngược lên trên, không tràn khỏi màn | | |
| TC-UI-05 | Admin | Mở một danh sách trong hộp thoại dài, cuộn hộp thoại bằng con lăn | Danh sách đi theo ô; ô khuất khỏi vùng cuộn thì danh sách tự đóng | Danh sách đứng yên một chỗ, trỏ sai ô | |
| TC-UI-06 | Shop | Đang mở danh sách, bấm Esc | Chỉ danh sách đóng, hộp thoại còn nguyên | Một lần Esc đóng cả hai | |
| TC-UI-07 | Mọi vai *(đa trình duyệt)* | Điện thoại thật: mở danh sách khi bàn phím ảo đang hiện | Danh sách nằm trong phần màn hình còn lại | Chiều cao màn đổi khi bàn phím hiện | |

### 3.2 Hộp thoại không làm mất chữ

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-UI-10 | Admin | Tạo thông báo, gõ nửa nội dung rồi lần lượt: Esc, bấm X, bấm nền, bấm Hủy | Mỗi lần đều hỏi "Bỏ các thay đổi?"; chọn Tiếp tục sửa thì chữ, vị trí cuộn còn nguyên | Mỗi đường đóng là một đoạn code khác | |
| TC-UI-11 | Admin | Gõ một chữ rồi xóa đi như cũ, bấm Esc | Đóng luôn, không hỏi | Chỉ nhìn "đã chạm vào ô" chứ không so nội dung | |
| TC-UI-12 | Shop | Tạo voucher: chỉ đổi loại giảm (nút bấm, không gõ), bấm Esc | Có hỏi lại | Trường không phải ô chữ dễ bị bỏ sót | |
| TC-UI-13 | Khách | Yêu cầu trả hàng: chỉ chọn một ảnh, bấm nền | Có hỏi lại | Tệp chọn không nằm trong giá trị form | |
| TC-UI-14 | Shop | Rút tiền: bấm Xác nhận, trong lúc đang gửi bấm Esc và bấm X liên tục | Không đóng; chỉ có một lệnh rút được tạo | Đóng giữa chừng rồi mở lại gửi lần hai | |
| TC-UI-15 | Admin | Đang gõ dở, bấm nút Back của trình duyệt | Trình duyệt hoặc trang hỏi trước khi rời đi, hoặc ghi lại đúng hành vi hiện có | Đường thoát ngoài hộp thoại | |
| TC-UI-16 | Admin | Mở hộp thoại chồng: Danh mục › Thuộc tính › Xóa, bấm Esc hai lần | Lần đầu đóng hộp trên, lần sau đóng hộp dưới | | |

### 3.3 Ngày và giờ

Trước khi chạy: đổi múi giờ của máy sang **Los Angeles** cho TC-UI-22 đến 24.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-UI-20 | Admin | Voucher: chọn ngày kết thúc trước ngày bắt đầu | Báo lỗi ngay dưới ô, nút lưu không gửi được | | |
| TC-UI-21 | Admin | Banner: ngày bắt đầu là hôm nay, rồi hôm qua | Hôm nay lưu được; hôm qua báo lỗi. Gọi thẳng API với hôm qua nhận `422`, lý do `IN_PAST` | Chỉ chặn ở web | |
| TC-UI-22 | Admin | Máy ở giờ Los Angeles, tạo Flash Sale 20:00 hôm nay | Trang chủ và máy ở Việt Nam đều hiện 20:00 giờ Việt Nam | Ô giờ của trình duyệt dùng giờ của máy | |
| TC-UI-23 | Shop | Máy ở giờ Los Angeles, lọc Đơn hàng "Hôm nay" | Ra đơn của ngày hôm nay theo giờ Việt Nam | Lệch một ngày trong 15 tiếng mỗi ngày | |
| TC-UI-24 | Admin | Máy ở giờ Los Angeles, mở sửa một voucher rồi lưu ngay không đổi gì | Giờ bắt đầu, kết thúc không xê dịch | Đọc và ghi quy đổi hai lần | |
| TC-UI-25 | Admin | Sửa một banner đã hết hạn: chỉ đổi tiêu đề | Lưu được | Luật "không chọn ngày đã qua" chặn nhầm | |
| TC-UI-26 | Admin *(đa trình duyệt)* | Mở lịch chọn ngày trên iPhone hoặc Android | Lịch của máy hiện ra, chọn xong ô ghi `dd/mm/yyyy` | | |

### 3.4 Phân trang

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-UI-30 | Admin | Người dùng: sang trang 3, mở một dòng, bấm Back | Về đúng trang 3 | Trang nằm trong bộ nhớ, không nằm trên URL | |
| TC-UI-31 | Admin | Đang ở trang 3, đổi bộ lọc | Về trang 1; tổng số trang tính lại | Còn ở trang 3 của danh sách chỉ có 1 trang, thấy bảng trống | |
| TC-UI-32 | Admin | Sửa URL `?page=9999` và `?page=abc` | Về trang hợp lệ hoặc báo trống có nút quay lại, không lỗi trắng trang | | |
| TC-UI-33 | Admin | Đang ở trang cuối có đúng một dòng, xử lý xong dòng đó | Tự về trang trước, không đứng ở trang trống | Số trang giảm sau khi xử lý | |
| TC-UI-34 | Khách | Điểm Genie: bấm Xem thêm tới hết, trong lúc đó tab khác điểm danh | Không trùng, không thiếu dòng; hết thì nút biến mất | Dòng mới chen vào đầu làm lệch trang | |
| TC-UI-35 | Khách | Thông báo: bấm Xem thêm hai lần thật nhanh | Chỉ tải một lượt mỗi lần | | |

### 3.5 Bộ lọc

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-UI-40 | Shop | Đơn hàng: tab Chờ chuẩn bị, 7 ngày qua, gõ mã đơn; chép URL sang cửa sổ khác | Cửa sổ mới ra đúng danh sách đó | | |
| TC-UI-41 | Shop | Đổi tab khi đang lọc ngày | Bộ lọc ngày giữ nguyên, số trên từng tab theo cùng khoảng ngày | Số tab tính trên mọi ngày | |
| TC-UI-42 | Admin | Nhật ký: chọn khoảng 91 ngày; chọn Từ sau Đến | Báo lỗi ở ô, không gọi API | Mỗi lần gõ gọi API một lần và nhận 422 | |
| TC-UI-43 | Admin | Đòi hãng: lọc loại Mất và hãng GHN | Số trên các tab chỉ đếm trong bộ lọc; đổi tab không mất bộ lọc | | |
| TC-UI-44 | Admin | Lọc cho không ra dòng nào | Câu "không có kết quả với bộ lọc này" kèm nút Xóa bộ lọc; khác câu "chưa có gì" | Người dùng tưởng dữ liệu bị mất | |
| TC-UI-45 | Admin | Sổ cái: Chạy đối soát | Hiện 8 phép kiểm, phép nào lệch thì nêu mã; bấm nhiều lần không lỗi | | |

### 3.6 Bố cục

| Mã | Vai | Khổ | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-UI-50 | Shop | 360 | Mở Seller Center | Đầu trang một dòng: nút menu, tên trang, chuông, tài khoản. Nội dung bắt đầu trong 120 px đầu | |
| TC-UI-51 | Shop, Admin | 360, 768 | Bấm nút menu; Tab hết vòng; Esc; bấm nền; chọn một mục | Tab không lọt ra ngoài ngăn kéo; Esc và bấm nền đều đóng; chọn mục thì sang trang và ngăn kéo tự đóng; trang phía sau không cuộn | |
| TC-UI-52 | Shop chưa duyệt KYC | 360 | Mở ngăn kéo | Các mục bị khóa có biểu tượng ổ khóa, không bấm được | |
| TC-UI-53 | Shop | 360 → 1280 | Mở ngăn kéo rồi xoay ngang hoặc kéo rộng cửa sổ | Ngăn kéo thành thanh bên cố định, không còn lớp nền tối, trang cuộn lại được | |
| TC-UI-54 | Khách | cả 3 | Tìm "a": so các thẻ cùng hàng; bấm ảnh, bấm tên shop, bấm tim | Các thẻ cao bằng nhau; ảnh mở sản phẩm, tên shop mở shop, tim chỉ thêm yêu thích | |
| TC-UI-55 | Khách | 360 | Tên shop và tên sản phẩm rất dài (60 và 150 ký tự) | Cắt gọn bằng dấu ba chấm, không đẩy vỡ thẻ | |
| TC-UI-56 | Admin | 1280 | Banner | Thấy đủ cột Thời gian và Thao tác, không phải cuộn ngang | |
| TC-UI-57 | Admin | 360 | Banner: xem, sửa, tắt, bật lại, xóa | Mỗi banner là một thẻ, đủ mọi nút | |
| TC-UI-58 | Khách | 360 | Liên kết đăng nhập, Sổ địa chỉ | Nút không đè lên email hay địa chỉ | |
| TC-UI-59 | Khách | cả 3 | Lặp TC-UI-54 và 58 với 9 theme (`?theme=genie, hoian, dongho, dongson, polymer, buudien, saigon, sleeve, classic`) | Chữ đọc rõ, viền và bóng của thẻ đúng kiểu theme | |

### 3.7 Bảng trống, chữ và số

Cần một shop mới chưa có đơn: đăng ký tài khoản mới rồi mở shop, hoặc dùng một shop mẫu chưa có đơn.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-UI-60 | Shop mới | Mở Tổng quan, Đơn hàng, Khuyến mãi, Phân tích, Ví | Khối nào cũng có câu báo chưa có dữ liệu, không có bảng chỉ còn dòng tiêu đề | | |
| TC-UI-61 | Shop mới | Phân tích khi có 1 đơn mà lượt xem ghi 0 | Tỉ lệ chuyển đổi hiện "—" và lời giải thích; tệp CSV cũng ghi "—" | Trước đây ra 100% hoặc hơn | |
| TC-UI-62 | Admin | Tổng quan, chọn tháng chưa có đơn | Không hiện tỉ lệ hoa hồng; hai khối xếp hạng có câu báo | Chia cho 0 | |
| TC-UI-63 | Admin | Tổng quan tháng có đơn, lấy Hoa hồng chia GMV bằng máy tính | Khớp tỉ lệ trên màn hình | Trước đây ghi cứng 5% | |
| TC-UI-64 | Khách | Đặt đơn VNPay, chưa trả tiền, mở chi tiết đơn; sau đó để hết 15 phút | Lúc đầu "Chưa thanh toán"; khi đơn bị hủy thì không còn câu nào nói Genie đang giữ tiền | | |
| TC-UI-65 | Admin | Nhật ký: tìm dòng do shop, khách, hệ thống, từng chức danh nhân viên làm | Cột vai trò có nhãn tiếng Việt; đổi sang tiếng Anh cũng đủ | Vai trò shop từng hiện khóa dịch | |
| TC-UI-66 | Khách | Mở sản phẩm của shop thường và của shop chính hãng | Chỉ shop chính hãng có nhãn Chính hãng | Trước đây shop thường lại hiện "Chính hãng 100%" | |
| TC-UI-67 | Shop | Đăng ký Flash Sale với giá đúng 85% và 85% + 1đ giá bán hiện tại | Đúng 85% nhận; hơn 1đ thì từ chối, câu báo nói "giá bán hiện tại" | | |

### 3.8 Bàn phím, trình đọc màn hình, tiếng Anh

| Mã | Vai | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-UI-70 | Khách | Không dùng chuột: tìm hàng, mở sản phẩm, thêm giỏ, đặt đơn COD, bấm Đã nhận hàng, đánh giá | Đi hết được; lúc nào cũng thấy đang đứng ở đâu | |
| TC-UI-71 | Khách | NVDA hoặc VoiceOver: đọc trang Yêu thích, một thẻ sản phẩm, ngăn kéo menu | Ảnh trong Yêu thích đọc ra tên sản phẩm; thẻ không đọc tên hai lần; ngăn kéo đọc là hộp thoại | |
| TC-UI-72 | Mọi vai | Đổi sang tiếng Anh, đi qua mọi màn đã sửa | Không còn câu tiếng Việt, không lộ khóa dịch, chữ dài hơn không làm vỡ nút | |
| TC-UI-73 | Mọi vai | Phóng to trình duyệt 200% ở 1280 px | Dùng được như khổ hẹp, không mất nút | |
