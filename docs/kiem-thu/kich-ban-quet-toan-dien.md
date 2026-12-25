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

## 4. Backend: ca thử tay

Mỗi nhóm ghi sẵn test tự động đã phủ; ca tay dưới đây tập trung vào chỗ test tự động không thấy (trình duyệt thật, hai người cùng lúc, dữ liệu cũ).
Gọi API bằng file mẫu ở [docs/api-tests](../api-tests/README.md). Thư đọc ở Mailpit `http://localhost:8025`.

### 4.1 Tìm kiếm, tên thuộc tính, ngày banner

Test tự động: `ProductScreeningIT`, `ProductDetailIT`, `BannerAdminIT`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-01 | Admin | Kiểm duyệt sản phẩm: tìm lần lượt `%`, `_`, `\`, `'` | Chỉ ra sản phẩm có đúng ký tự đó, không ra cả danh sách, không lỗi 500 | `%` và `_` là ký tự đại diện của SQL | |
| TC-BE-02 | Admin | Tìm bằng một số, ví dụ mã sản phẩm `12` | Chỉ ra sản phẩm mã 12, không ra 112 hay 120 | Số ngắn khớp nhiều mã | |
| TC-BE-03 | Khách | Mở sản phẩm ở ngành cấp 3 mà thuộc tính khai ở ngành cấp 1 | Bảng thông số hiện tên thuộc tính ("Chất liệu"), không hiện mã | Chỉ tra ở ngành của sản phẩm | |
| TC-BE-04 | Admin, Khách | Đổi tên một thuộc tính ở ngành cha, tải lại trang sản phẩm ở TC-BE-03 | Thấy tên mới ngay | Trang sản phẩm lưu tạm 5 phút | |
| TC-BE-05 | Admin | Đặt máy lúc 00:30 giờ Việt Nam, tạo banner bắt đầu "hôm nay" | Tạo được | 00:30 Việt Nam còn là hôm qua theo giờ UTC | |

### 4.2 Giới hạn lượt gọi và trang báo lỗi

Test tự động: `SearchRateLimitIT`, `ClientInfoResolverTest`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-10 | Hai khách, hai mạng khác nhau (một máy dùng 4G) | Người A tải lại trang danh mục liên tục tới khi bị chặn; người B mở cùng trang | A thấy trang báo bận; B vào bình thường | Trước đây mọi khách chung một địa chỉ là máy chủ web | |
| TC-BE-11 | Khách | Gọi thẳng API 61 lần trong một phút, mỗi lần tự ghi `X-Forwarded-For` khác nhau, từ máy ngoài mạng nội bộ | Vẫn bị chặn `429` | Tin địa chỉ do khách tự khai thì giới hạn vô nghĩa | |
| TC-BE-12 | Khách | Khi đang bị chặn, xem mã trả về của trang trong DevTools | `503` kèm `Retry-After`, không phải `404` | Google thấy `404` thì gỡ trang khỏi kết quả tìm kiếm | |
| TC-BE-13 | Khách | Tắt backend, mở trang chủ, danh mục, sản phẩm, shop, chính sách, đăng nhập | Trang cần dữ liệu báo bận; chính sách và đăng nhập vẫn mở được | Một trang hỏng kéo cả site | |
| TC-BE-14 | Khách | Mở sản phẩm không tồn tại `/p/abc-999999` | `404` thật | Gộp mọi lỗi thành một loại | |

### 4.3 Đổi email đăng nhập

Test tự động: `EmailChangeIT` (10 ca). File mẫu: `auth-email-change.http`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-20 | Khách, đăng nhập sẵn trên hai trình duyệt | Đổi email ở trình duyệt 1, nhập đúng mã | Trình duyệt 1 vẫn đăng nhập; trình duyệt 2 bị đăng xuất ở thao tác kế tiếp; email cũ nhận thư báo có hướng dẫn khi không phải mình đổi | | |
| TC-BE-21 | Khách | Sau TC-BE-20: đăng nhập bằng email cũ, rồi Quên mật khẩu bằng email cũ | Đều không vào được tài khoản | Người giữ hộp thư cũ lấy lại tài khoản | |
| TC-BE-22 | Khách | Nhập sai mã 5 lần, lần 6 nhập đúng mã | Mã đã hủy, phải xin mã mới | | |
| TC-BE-23 | Hai khách | Cùng xin đổi sang một email, cùng nhập đúng mã | Một người được, người kia nhận báo email đã có người dùng | Hai yêu cầu đều hợp lệ lúc xin | |
| TC-BE-24 | Khách kiêm shop | Đổi email rồi bán được một đơn | Thư đơn mới tới email mới | Địa chỉ cũ nằm trong thư chờ gửi | |
| TC-BE-25 | Khách chỉ có Google | Mở mục đổi email | Được hướng dẫn đặt mật khẩu trước; sau khi đổi email, nút Đăng nhập Google vẫn vào đúng tài khoản | | |

### 4.4 Tên biến thể trên đơn

Test tự động: `OrderVariantNameIT`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-30 | Khách, Shop | Đặt "Đen / 42"; shop mở đơn, in phiếu gửi hàng | Cả hai nơi ghi "Đen / 42", SKU ở dòng phụ | Người đóng gói chỉ thấy SKU nên dễ lấy nhầm | |
| TC-BE-31 | Shop, Khách | Đổi tên biến thể thành "Đen tuyền / 42", mở lại đơn cũ | Đơn cũ, email, yêu cầu trả hàng, đánh giá vẫn ghi "Đen / 42" | Đơn đọc tên hiện tại của sản phẩm | |
| TC-BE-32 | Shop | Xóa biến thể đó, mở lại đơn cũ | Đơn vẫn mở được, đủ tên và giá | | |
| TC-BE-33 | Admin | Mở một đơn có từ trước khi nâng cấp | Có tên biến thể | Đơn cũ chưa có cột này | |

### 4.5 Số liệu người dùng và bộ đếm

Test tự động: `UserCountersIT`, `UserAdminServiceTest`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-40 | Admin | Mở một khách ở trang Người dùng, so số đơn với trang Đơn hàng của khách đó | Bằng nhau | Trước đây luôn là 0 | |
| TC-BE-41 | Admin | Ẩn một đánh giá của khách; xử khách thắng một khiếu nại với shop | Cảnh báo của khách tăng 1, của chủ shop tăng 1 | Cộng hai nguồn khác nhau | |
| TC-BE-42 | Khách kiêm shop | So từng số trên thanh đầu trang với màn tương ứng: giỏ, thông báo, tin nhắn, việc của shop | Khớp; đọc hết thì về 0 | | |

### 4.6 Đơn COD: đã nhận, đánh giá, đối soát

Test tự động: `CodReviewAfterReceiptIT`, `CodRemittanceDuringReturnIT`, `OrderActionsTest`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-50 | Khách | Đơn COD đã giao: trước và sau khi bấm Đã nhận hàng, xem nút Đánh giá | Chỉ có nút sau khi bấm; bấm là gửi được ngay | Nút hiện ra nhưng API từ chối | |
| TC-BE-51 | Khách, Tài chính | Đánh giá 5 sao, sau đó tài chính xác nhận tiền hãng nộp | Ví shop tăng đúng số ròng, Điểm thưởng cộng một lần | Đánh giá kích hoạt trả tiền sớm | |
| TC-BE-52 | Khách | Đánh giá xong rồi yêu cầu trả hàng trong 7 ngày | Vẫn trả được; đánh giá còn nguyên | | |
| TC-BE-53 | Tài chính | Tiền hãng chuyển về, nội dung có ghi mã đơn: `GHN COD TR-20261224-000001` | Mở phiên đối soát của GHN | Mã đơn bị đọc thành mã thanh toán | |
| TC-BE-54 | Khách | Đơn VNPay đã giao, chưa bấm Đã nhận hàng | Theo đúng luật cũ, không đổi | | |

### 4.7 Đơn của shop theo ngày, thư kiện thất lạc

Test tự động: `SellerOrderFlowIT`, `LostParcelIT`, `LostReturnIT`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-60 | Shop | Có đơn lúc 23:59 và 00:00 giờ Việt Nam; lọc đúng một ngày | Mỗi đơn nằm ở đúng ngày của nó | Lọc theo giờ UTC lệch 7 tiếng | |
| TC-BE-61 | Shop | Gọi API với `to` trước `from` | `422`, có lý do ở trường ngày | Trả về danh sách rỗng khiến người dùng tưởng mất đơn | |
| TC-BE-62 | Admin, Shop | Xác nhận kiện thất lạc, bấm hai lần liên tiếp | Shop nhận một thư, nêu mã đơn và số tiền shop vẫn nhận | | |
| TC-BE-63 | Admin, Shop | Kiện trả hàng (chiều về) bị thất lạc | Cũng có thư, câu chữ nói đúng chiều về | | |

### 4.8 Xóa tài khoản khi còn tiền

Test tự động: `WalletAccountDeletionIT`, `AccountDeletionIT`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-70 | Chủ shop | Ví còn tiền, bấm Xóa tài khoản | Bị từ chối, nói rõ phải rút tiền trước | Xóa xong tiền không ai nhận | |
| TC-BE-71 | Chủ shop | Ví 0đ nhưng còn đơn đang giữ tiền (chưa hết 7 ngày) | Bị từ chối, nói rõ còn tiền đang giữ | | |
| TC-BE-72 | Chủ shop | Xin xóa lúc không còn tiền; trong 30 ngày chờ có tiền về ví (hãng đền, gỡ phong tỏa) | Tới ngày 30 không xóa, đợi tới khi hết tiền | Chỉ kiểm lúc bấm nút | |
| TC-BE-73 | Khách | Xin xóa, đăng nhập lại trong 30 ngày | Tài khoản mở lại, dữ liệu còn đủ | | |

### 4.9 Trả tiền nhầm mã

Test tự động: `SepayWebhookIT`, `CheckoutRetryPaymentIT`, `ContentCodeParserTest`. Ca tay: `TC-LED-07`, `08`, `15`, `16`, `17` ở [kich-ban-so-cai.md](kich-ban-so-cai.md).

### 4.10 Vận hành

Test tự động: `ForeignKeyIndexIT`, `DotEnvEnvironmentPostProcessorTest`, `OpenApiDocsIT`.

| Mã | Vai | Thao tác | Kết quả mong đợi | Vì sao dễ sai | Kết quả |
|---|---|---|---|---|---|
| TC-BE-80 | Vận hành | Nâng cấp V46–V48 trên bản sao CSDL thật | Lược đồ giống CSDL mới tạo, không đơn nào trống tên biến thể | Đã thử với 200.000 dòng hàng, 300.000 dòng nhật ký: 0,3 s + 0,6 s + 3,1 s | |
| TC-BE-81 | Vận hành | Trên bản sao, thêm một dòng nhật ký có mã lạ rồi nâng cấp | V46 dừng, CSDL giữ nguyên như trước | Đã thử: dừng, không đổi gì. Vì vậy phải chạy `SELECT DISTINCT action_type FROM system_logs` trước | |
| TC-BE-82 | Lập trình | `.env` có `GHN_MODE=stub   # đổi sang http khi có khóa` | Backend nhận đúng `stub` | Ghi chú dính vào giá trị | |
| TC-BE-83 | Lập trình | Swagger: mở một API Admin và một API Seller cùng loại, bấm Try it out | Thân mẫu đúng trường của từng API, tên kiểu `snake_case` | Hai lớp trùng tên bị gộp làm một | |

## 5. Chạy trọn luồng bằng script

Dựng môi trường riêng theo [scripts/dev/e2e-stack.md](../../scripts/dev/e2e-stack.md), rồi:

```bash
BASE=http://localhost:18080 MAILPIT=http://localhost:58025 PG=genie-e2e-postgres-1 node scripts/dev/real-run.mjs
```

Script gọi API như người dùng thật (đăng ký, mã xác minh qua thư, tải ảnh lên kho), mất vài phút. **Chỉ chạy với CSDL thử** vì nó tạo đơn và giao dịch.
Thêm tên luồng để chạy riêng, ví dụ `… real-run.mjs COD LEDGER`. Kết quả lần chạy gần nhất: [ket-qua-chay-that.md](ket-qua-chay-that.md).

**Chạy mặc định** (không cần dịch vụ ngoài)

| Luồng | Kiểm điều gì |
|---|---|
| `COD` | Giao, đã nhận, đánh giá, bảng kê lệch bị chặn, bảng kê khớp, ví tăng đúng số ròng |
| `VIETQR` | Bấm Đặt hàng hai lần, chuyển thiếu, chuyển đúng, chuyển trùng rồi hoàn |
| `VNPAY` | Mức tối thiểu, IPN gửi hai lần, hủy đơn hoàn đủ, tồn kho không âm |
| `RETURN` | Tệp sai loại, trả một phần, xin thêm bằng chứng, khiếu nại, phong tỏa, phân xử |
| `LOST` | Hãng làm mất kiện: khách được hoàn, shop vẫn nhận tiền, thư cho shop |
| `WITHDRAW` | Mã sai, bấm hai lần cùng lúc, người thiếu quyền, tiền ra sai số, trừ số dư lúc hoàn tất |
| `AUTO_COMPLETE` | Quá 7 ngày khách không bấm: đơn tự hoàn tất và trả tiền shop; thiếu một giờ, COD chưa nộp tiền, đang trả hàng thì không |
| `SWITCH` | Đổi cách thanh toán rồi vẫn trả vào lần trước, chuyển thêm vào đơn đã trả: luôn có lệnh hoàn |
| `SETTLE` | Tất toán với VNPay và hãng, hãng đền thiếu, xóa nợ, bỏ qua khoản báo mất, phong tỏa khi đang hoàn |
| `SUPPORT` | Bác yêu cầu, hoàn bằng chuyển khoản, trả hàng về shop, lỗi do hãng, shop im lặng quá 48 giờ, trả một phần đơn có voucher |
| `ACCOUNT` | Thiết bị, đổi mật khẩu, đổi email, xóa tài khoản khi còn đơn hoặc còn tiền |
| `PROMO` | Điểm danh, ba tầng voucher và Điểm trên một đơn, hủy trả lại lượt, hai người tranh một suất Flash Sale |
| `ADMIN` | Banner, danh mục, nhật ký không sửa được, voucher loại trừ ngành, hoa hồng riêng, tìm nhanh, chiến dịch, yêu thích |
| `PRODUCT` | Đăng sản phẩm, gỡ mã độc, duyệt, từ chối, gửi lại, hai người cùng duyệt, khóa, đề xuất danh mục |
| `CHAT` | Gửi trùng, ảnh, thẻ đơn, người ngoài đọc trộm, theo dõi shop, thông báo |
| `HANDOVER` | Shop trễ bàn giao: nhắc một lần, cảnh báo ngày thứ 6, tự hủy sau 7 ngày và hoàn đủ tiền, đơn còn hạn không bị đụng |
| `SUSPENDED_SHOP` | Khóa shop đang có đơn: ngừng bán ở mọi nơi, báo khách, khách hủy được, mở khóa thì bán lại |
| `LEDGER` | 8 khối của `ledger-reconciliation.sql` không có dòng lệch, tổng Nợ bằng tổng Có, phép đối soát hằng đêm sạch |

**Phải gọi đích danh** (cần dịch vụ thật hoặc chạy lâu; cách bật ở `e2e-stack.md` mục 3 và 4)

| Luồng | Cần | Kiểm điều gì |
|---|---|---|
| `AI` | Gemini | Sản phẩm sạch, hàng cấm, hàng nhái, mô tả chứa câu ra lệnh cho AI |
| `KYC` | AI Worker, `KYC_DIR` | Thẻ đọc được, hai mặt của hai người, ảnh trắng, bổ sung hồ sơ |
| `SENTIMENT` | AI Worker | 5 sao kèm lời chê, lời khen, tab Cần chú ý |
| `FEES` | GHN hoặc GHTK | Phí cùng tỉnh, khác tỉnh, nhiều shop. Không tạo vận đơn |
| `VNPAY_SANDBOX` | Khóa VNPay sandbox | Trả bằng thẻ thử, đóng trình duyệt, sửa số tiền, thẻ không đủ tiền, hủy, trả lại, hoàn |
| `SEPAY_WEBHOOK` | `PAYMENT_MODE=http`, `SEPAY_KEY` | Sai khóa, thiếu tiền, sai nội dung, gửi lặp, chuyển sau khi hủy, khớp lại |
| `WITHDRAW_LIMITS` | | Dưới mức tối thiểu, quá số dư, nhân viên từ chối. Phải đợi mã xác minh |

## 6. Mở mọi trang với backend thật

```bash
cd web
E2E_REAL_API=1 E2E_PORT=4330 E2E_API_URL=http://localhost:18080/api/v1 npx playwright test screens-real --workers=3
```

Mở mọi trang của khách, người mua, shop và Admin ở khổ 360 và 1280; báo lỗi khi trang tràn ngang, ảnh hỏng, có lỗi JavaScript, API trả lỗi hoặc bị đẩy ra màn đăng nhập.
Thêm hai ca: tải lại thật nhanh và mở nhiều tab vẫn đăng nhập; hai trình duyệt nhắn tin, một bên mất mạng rồi có lại.
