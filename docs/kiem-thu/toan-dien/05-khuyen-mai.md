# Kịch bản toàn diện: Khuyến mãi và Điểm Genie (PRO)

Phạm vi: UC-PRO-01, 02, 03, 04, 05, 06, 08, 09, 10.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: hai shop, mỗi shop có hàng ở hai ngành; ba khách; một khách có khoảng 100.000 Điểm (chỉnh qua điểm danh và đánh giá, không sửa thẳng số dư vì ví Điểm sẽ bị khóa).
- Lời giải từng bước của các bài tính nằm ở [policy tiền](../../Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) mục 16. Khi số trên màn lệch lời giải, ghi cả hai số.

## UC-PRO-01 — Voucher của shop

Nơi thao tác: `/seller/promotions`. Kịch bản có sẵn: [2026-11-26-voucher](../kich-ban-2026-11-26-voucher.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO01-01 | Chính | Tạo voucher phần trăm có mức tối đa; voucher số tiền | Tiêu đề tự sinh đúng; khách thấy ở trang shop | ☐ |
| TC-PRO01-02 | Biên | Mã 5, 6, 12, 13 ký tự; mã thường; mã có dấu | Chỉ 6 đến 12 ký tự chữ và số được nhận; chữ thường tự đổi thành hoa hoặc báo lỗi rõ | ☐ |
| TC-PRO01-03 | Sai dữ liệu | Mã trùng trong hệ thống | `GNE-VCH-4092` | ☐ |
| TC-PRO01-04 | Biên | Giảm 0%, 1%, 100%, 101%; giảm tiền lớn hơn đơn tối thiểu | Giá trị vô lý bị chặn hoặc có cảnh báo | ☐ |
| TC-PRO01-05 | Sai dữ liệu | Gửi loại miễn ship qua API | `GNE-VAL-4220`, chỉ sang hai cách tự miễn ship | ☐ |
| TC-PRO01-06 | Biên | Kết thúc trước bắt đầu; bắt đầu ở quá khứ; bắt đầu ngày mai | Hai trường hợp đầu bị chặn; cuối cùng vào tab Đã lên lịch | ☐ |
| TC-PRO01-07 | Chính | Phạm vi: toàn shop, ngành cấp 1, 2, 3, từng sản phẩm; có loại trừ | Món bị loại trừ không được giảm dù ngành được áp | ☐ |
| TC-PRO01-08 | Sai dữ liệu | Sửa mức giảm khi đã có người dùng; xóa khi đã có lượt | Trường bị khóa có giải thích; `GNE-VCH-4093` | ☐ |
| TC-PRO01-09 | Chính | Dừng sớm | Khách không áp được nữa; đơn đã đặt giữ nguyên | ☐ |
| TC-PRO01-10 | Quyền | Sửa voucher của shop khác qua API | 404 | ☐ |

## UC-PRO-02 — Voucher toàn sàn

Nơi thao tác: `/admin/vouchers`. Kịch bản có sẵn: [2026-11-26-voucher](../kich-ban-2026-11-26-voucher.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO02-01 | Chính | Tạo voucher sàn, voucher miễn ship | Hiện ở trang chủ và kho voucher | ☐ |
| TC-PRO02-02 | Sai dữ liệu | Miễn ship không có mức tối đa; mức tối đa 999đ | Báo lỗi ở ô | ☐ |
| TC-PRO02-03 | Chính | Miễn ship chỉ cho một số shop; trừ một số shop | Checkout áp đúng cho từng kiện | ☐ |
| TC-PRO02-04 | Biên | Ngân sách còn 10.000đ, đơn được giảm 50.000đ | Xử lý theo luật ngân sách, tổng không vượt ngân sách | ☐ |
| TC-PRO02-05 | Đồng thời | Ngân sách đủ một đơn, hai khách đặt cùng lúc | Không vượt ngân sách | ☐ |
| TC-PRO02-06 | Chính | Hết lượt, hết ngân sách, hết hạn | Tự ngừng; danh sách ghi đúng lý do | ☐ |
| TC-PRO02-07 | Chính | Nhân bản voucher | Bản sao có mã mới, chưa chạy | ☐ |
| TC-PRO02-08 | Sai dữ liệu | Sửa hoặc xóa voucher đã kết thúc | `GNE-VCH-4094` | ☐ |
| TC-PRO02-09 | Quyền | Nhân viên không có quyền khuyến mãi | Không thấy mục, API 403 | ☐ |

## UC-PRO-03 — Kho voucher

Nơi thao tác: `/account/vouchers`. Kịch bản có sẵn: [2026-11-26-voucher](../kich-ban-2026-11-26-voucher.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO03-01 | Chính | Lưu voucher ở trang chủ, trang shop, trang sản phẩm | Nút đổi "Đã lưu"; có trong kho | ☐ |
| TC-PRO03-02 | Đồng thời | Bấm lưu hai lần | Một bản ghi, lần sau `GNE-VCH-4091` | ☐ |
| TC-PRO03-03 | Biên | Voucher sắp diễn ra; voucher vừa hết hạn; hết lượt cá nhân | Lưu trước được với nhãn "Chưa tới giờ"; hai trường hợp sau có câu báo riêng | ☐ |
| TC-PRO03-04 | Quyền | Chưa đăng nhập; nhân viên | Mời đăng nhập; `GNE-ORD-4031` | ☐ |
| TC-PRO03-05 | Quyền | Voucher của shop vừa bị đình chỉ | `GNE-VCH-4041`, không còn trên trang công khai | ☐ |
| TC-PRO03-06 | Chính | Lọc tab, xem chi tiết, xóa khỏi kho, xem lịch sử | Đúng; xóa rồi lưu lại được | ☐ |
| TC-PRO03-07 | Sai dữ liệu | Lưu voucher chỉ dành cho đổi Điểm | Bị chặn, có hướng dẫn đổi bằng Điểm | ☐ |

## UC-PRO-04 — Chồng voucher khi thanh toán

Nơi thao tác: `/checkout`. Kịch bản có sẵn: [2026-11-28-c6](../kich-ban-2026-11-28-c6.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO04-01 | Chính | Voucher shop, voucher sàn, miễn ship và Điểm cùng lúc | Thứ tự Shop, Sàn, Miễn ship, Điểm; từng dòng giảm hiện riêng | ☐ |
| TC-PRO04-02 | Chính | Tự chọn mã tốt nhất rồi đổi tay | Tổng tính lại; bấm lại thì trở về mã tốt nhất | ☐ |
| TC-PRO04-03 | Biên | Đơn tối thiểu 200.000đ: tiền hàng 199.999đ và 200.000đ | Chỉ trường hợp sau áp được; mã thiếu điều kiện nói còn thiếu bao nhiêu | ☐ |
| TC-PRO04-04 | Biên | Tổng giảm vượt 85% của một dòng | Bị cắt đúng 85% | ☐ |
| TC-PRO04-05 | Biên | Giảm sâu tới mức tiền hàng dưới 1.000đ | Giữ lại 1.000đ; cắt Điểm trước, rồi voucher sàn, rồi voucher shop | ☐ |
| TC-PRO04-06 | Chính | Hai shop, voucher sàn chia cho hai đơn | Tổng phần chia bằng đúng số giảm, không lệch 1đ | ☐ |
| TC-PRO04-07 | Biên | Mã miễn ship 30.000đ, phí ship 18.000đ | Giảm 18.000đ, không hoàn phần dư | ☐ |
| TC-PRO04-08 | Chính | Đạt ngưỡng miễn ship của shop, có thêm mã miễn ship | Không trừ hai lần; mã được giữ cho kiện khác | ☐ |
| TC-PRO04-09 | Đồng thời | Voucher còn 1 lượt, hai khách cùng đặt | Một người được; người kia được báo, đơn không bị đặt với giá khác âm thầm | ☐ |
| TC-PRO04-10 | Sai dữ liệu | Voucher hết hạn giữa lúc xem và lúc đặt | `GNE-VCH-4221`, tổng cập nhật | ☐ |
| TC-PRO04-11 | Chính | Món Flash Sale cùng voucher | Theo luật policy; hiện rõ món nào không được áp | ☐ |
| TC-PRO04-12 | Quyền | Gửi mã của người khác, mã chưa lưu qua API | Theo đúng điều kiện của mã, không vượt quyền | ☐ |

## UC-PRO-05 — Tổ chức Flash Sale

Nơi thao tác: `/admin/flash-sales`, `/seller/flash-sales`. Kịch bản có sẵn: [2026-11-28-c6](../kich-ban-2026-11-28-c6.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO05-01 | Chính | Sàn tạo chiến dịch, shop đăng ký, sàn duyệt, lên lịch | Đúng giờ mở bán, trang chủ có đếm ngược | ☐ |
| TC-PRO05-02 | Biên | Giá giảm 14%, 15%; suất 0, bằng tồn, hơn tồn 1 | Theo luật, sai thì `GNE-PRO-4221` | ☐ |
| TC-PRO05-03 | Sai dữ liệu | Quá hạn đăng ký; quá số sản phẩm tối đa | `GNE-PRO-4223` | ☐ |
| TC-PRO05-04 | Sai dữ liệu | Trùng khung giờ; lên lịch khi chưa duyệt món nào | `GNE-PRO-4094`; `GNE-PRO-4224` | ☐ |
| TC-PRO05-05 | Chính | Tồn giảm sau khi đăng ký | Lúc mở bán suất hạ về mức còn; shop được báo | ☐ |
| TC-PRO05-06 | Hết hạn | Tới giờ mở, tới giờ đóng | Chậm không quá một phút; giá trở về bình thường | ☐ |
| TC-PRO05-07 | Chính | Shop dừng sớm chiến dịch riêng | Đơn đã đặt giữ giá | ☐ |
| TC-PRO05-08 | Sai dữ liệu | Sửa chiến dịch đang chạy | `GNE-PRO-4095` | ☐ |
| TC-PRO05-09 | Biên | Shop nâng giá gốc ngay trước khi đăng ký rồi "giảm" 15% | Hiện chưa chặn được vì hệ thống so với giá đang bán, chưa lưu lịch sử giá 30 ngày; ghi nhận để bảo vệ đồ án, không tính là hỏng | ☐ |

## UC-PRO-06 — Mua Flash Sale

Nơi thao tác: trang sản phẩm, `/checkout`. Kịch bản có sẵn: [2026-11-28-c6](../kich-ban-2026-11-28-c6.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO06-01 | Chính | Mua một suất | Đúng giá sốc; suất còn giảm 1 | ☐ |
| TC-PRO06-02 | Đồng thời | Còn 1 suất, 20 lượt đặt cùng lúc (script) | Đúng 1 đơn được giá sốc; phần còn lại `GNE-INV-4091` | ☐ |
| TC-PRO06-03 | Sai dữ liệu | Mua suất thứ hai | `GNE-PRO-4093` | ☐ |
| TC-PRO06-04 | Chính | Hết suất | Vẫn mua được giá thường, có hỏi lại khách | ☐ |
| TC-PRO06-05 | Hết hạn | Bỏ thanh toán quá 15 phút; hủy đơn | Suất trả lại; khách mua lại được | ☐ |
| TC-PRO06-06 | Biên | Bỏ vào giỏ lúc còn sale, đặt lúc đã hết giờ | Báo giá đổi trước khi đặt | ☐ |
| TC-PRO06-07 | Biên | Mua 2 cái trong đó 1 suất sale | Theo đúng giới hạn; tổng hiện rõ phần nào giá nào | ☐ |
| TC-PRO06-08 | Quyền | Khóa sản phẩm, ẩn sản phẩm, rồi khóa shop đang có suất Flash Sale; mở trang chủ | Món đó biến khỏi khối Flash Sale, khối vẫn đủ số thẻ; mở khóa thì hiện lại (plan SL01) | ☐ |

## UC-PRO-08 — Điểm danh

Nơi thao tác: `/account/points`. Kịch bản có sẵn: [2026-11-16-chuc-nang-chung](../kich-ban-2026-11-16-chuc-nang-chung.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO08-01 | Chính | Điểm danh ngày 1 đến ngày 7 | 100 Điểm mỗi ngày, ngày 7 được 1.000; ngày 8 bắt đầu chuỗi mới | ☐ |
| TC-PRO08-02 | Đồng thời | Bấm hai lần; hai tab | Cộng một lần; lần sau `GNE-PRO-4091` | ☐ |
| TC-PRO08-03 | Biên | Điểm danh 23:59 rồi 00:01 giờ Việt Nam | Tính hai ngày liên tiếp | ☐ |
| TC-PRO08-04 | Hết hạn | Bỏ một ngày | Chuỗi về 1 | ☐ |
| TC-PRO08-05 | Biên | Đổi giờ hoặc múi giờ của máy | Không điểm danh thêm được | ☐ |
| TC-PRO08-06 | Quyền | Nhân viên, Admin | Không có chức năng này | ☐ |

## UC-PRO-09 — Số dư, lịch sử, đổi quà

Nơi thao tác: `/account/points`. Kịch bản có sẵn: [2026-11-16-chuc-nang-chung](../kich-ban-2026-11-16-chuc-nang-chung.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO09-01 | Chính | Cộng tay lịch sử | Bằng số dư | ☐ |
| TC-PRO09-02 | Chính | Đổi quà lấy voucher | Trừ Điểm, voucher vào kho | ☐ |
| TC-PRO09-03 | Sai dữ liệu | Thiếu 1 Điểm | Nút khóa, ghi còn thiếu; API `GNE-PRO-4222` | ☐ |
| TC-PRO09-04 | Đồng thời | Đủ Điểm cho một quà, bấm hai tab | Chỉ một quà | ☐ |
| TC-PRO09-05 | Sai dữ liệu | Đổi quà đang có sẵn trong kho hoặc đã dùng hết lượt | `GNE-PRO-4092`, không trừ Điểm | ☐ |
| TC-PRO09-06 | Hết hạn | Có lô hết hạn trong 30 ngày; lô vừa hết hạn | Báo số sắp hết hạn; sau tác vụ 00:15 có dòng trừ | ☐ |
| TC-PRO09-07 | Chính | Đổi quà khi có hai lô khác hạn | Lô sắp hết hạn dùng trước | ☐ |
| TC-PRO09-08 | Sai dữ liệu | Số dư Điểm bị sửa thẳng ở CSDL thử | Không tiêu được (`GNE-PRO-4225`), Admin được báo | ☐ |

## UC-PRO-10 — Dùng Điểm khi thanh toán

Nơi thao tác: `/checkout`. Kịch bản có sẵn: [2026-11-28-c6](../kich-ban-2026-11-28-c6.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PRO10-01 | Chính | Bật dùng Điểm | Mức dùng bằng số nhỏ hơn giữa số dư và 50% tiền hàng sau voucher | ☐ |
| TC-PRO10-02 | Biên | Số dư 0; tiền hàng lẻ (99.999đ) | Công tắc khóa; làm tròn xuống theo policy | ☐ |
| TC-PRO10-03 | Biên | Bật Điểm làm tổng dưới 5.000đ khi chọn VNPay | VNPay khóa, gợi ý dùng bớt Điểm hoặc VietQR | ☐ |
| TC-PRO10-04 | Chính | Hủy đơn; trả hàng một phần | Điểm về đúng phần, giữ hạn cũ | ☐ |
| TC-PRO10-05 | Đồng thời | Hai tab cùng đặt, mỗi đơn dùng hết số dư | Một đơn được; đơn kia được báo, số dư không âm | ☐ |
| TC-PRO10-06 | Chính | Xem tiền shop nhận | Không đổi khi khách dùng Điểm | ☐ |
| TC-PRO10-07 | Biên | Điểm hết hạn giữa lúc xem trước và đặt | Báo và tính lại | ☐ |
