# Kịch bản toàn diện: Giỏ hàng, đặt hàng và thanh toán (ORD, PAY)

Phạm vi: UC-ORD-01, 04, 06 đến 12; UC-PAY-01, 03, 05, 06, 07.

## Trước khi chạy

Chuẩn bị chung, ký hiệu và cách tua thời gian: [README.md](README.md).

- **Chuẩn bị thêm**: hai shop khác tỉnh, mỗi shop ít nhất ba sản phẩm, trong đó một SKU còn đúng 1; khách có hai địa chỉ; một khách thứ hai.
- Bài toán tiền có lời giải sẵn ở [policy tiền](../../Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) mục 13 và 16. Sau mỗi ca đụng tiền, chạy `scripts/sql/ledger-reconciliation.sql`: mọi khối phải 0 dòng.
- Chế độ giả lập (`PAYMENT_MODE=stub`) đi đúng đường xử lý của IPN và webhook. Ca ghi **[khóa]** cần cổng thật.

## UC-ORD-01 — Giỏ hàng

Nơi thao tác: `/cart`. Kịch bản có sẵn: [2026-11-26-c2](../kich-ban-2026-11-26-c2.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD01-01 | Chính | Thêm sản phẩm của hai shop | Nhóm theo shop, tổng tiền đúng, số trên biểu tượng giỏ đúng | ☐ |
| TC-ORD01-02 | Chính | Đổi số lượng, đổi phân loại, xóa một dòng, xóa hết | Tổng cập nhật ngay, tải lại vẫn đúng | ☐ |
| TC-ORD01-03 | Biên | Đổi phân loại sang SKU đã có sẵn trong giỏ | Gộp thành một dòng, cộng số lượng | ☐ |
| TC-ORD01-04 | Biên | Số lượng bằng tồn, hơn tồn 1, 999, 1000 | Vượt tồn báo `GNE-INV-4094`, về số tối đa | ☐ |
| TC-ORD01-05 | Biên | 100 dòng khác nhau; dòng thứ 101 | Dòng 101 bị từ chối, có câu báo giỏ đầy | ☐ |
| TC-ORD01-06 | Chính | Khách chưa đăng nhập thêm 3 món rồi đăng nhập | Giỏ gộp; món trùng cộng dồn, không quá tồn; có câu báo món bị bỏ hoặc giảm; trang giỏ có dòng "… sản phẩm bạn đã thêm trước khi đăng nhập" tới khi bấm **Đã hiểu** | ☐ |
| TC-ORD01-07 | Đồng thời | Gộp giỏ khi mạng chậm, tải lại trang giữa chừng | Không cộng hai lần | ☐ |
| TC-ORD01-08 | Sai dữ liệu | Thêm sản phẩm của chính shop mình | `GNE-ORD-4094` | ☐ |
| TC-ORD01-09 | Quyền | Nhân viên, Admin bấm Thêm vào giỏ | `GNE-ORD-4031` | ☐ |
| TC-ORD01-10 | Chính | Shop đổi giá khi món đang trong giỏ | Có dòng báo giá cũ và giá mới | ☐ |
| TC-ORD01-11 | Biên | Món hết hàng, bị ẩn, shop nghỉ | Dòng bị khóa, ghi đúng lý do; không tính vào tổng; các món khác vẫn đặt được | ☐ |
| TC-ORD01-12 | Quyền | Admin đình chỉ chủ shop khi hàng của shop đang trong giỏ khách | Dòng chuyển "Không còn bán", không đặt được (plan SL01) | ☐ |
| TC-ORD01-13 | Đồng thời | Mở giỏ ở hai thiết bị, xóa ở máy này | Máy kia tải lại thấy đúng | ☐ |
| TC-ORD01-14 | Hết hạn | Giỏ khách vãng lai để quá 30 ngày | Trống, không lỗi | ☐ |

## UC-ORD-04 — Xem trước và tách đơn theo shop

Nơi thao tác: `/checkout`. Kịch bản có sẵn: [2026-11-26-c2](../kich-ban-2026-11-26-c2.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD04-01 | Chính | Chọn món của hai shop | Hai kiện, mỗi kiện có phí ship riêng, tổng bằng cộng từng dòng | ☐ |
| TC-ORD04-02 | Chính | Bỏ chọn một món ở giỏ | Món đó không sang checkout và vẫn ở lại giỏ sau khi đặt | ☐ |
| TC-ORD04-03 | Chính | Đổi địa chỉ giao | Phí ship tính lại từng kiện | ☐ |
| TC-ORD04-04 | Biên | Shop có ngưỡng miễn ship: tiền hàng dưới 1đ, đúng bằng, trên ngưỡng | Miễn từ đúng ngưỡng; xét tiền trước voucher | ☐ |
| TC-ORD04-05 | Sai dữ liệu | Chưa có địa chỉ | Mở form thêm địa chỉ tại chỗ, lưu xong chọn sẵn | ☐ |
| TC-ORD04-06 | Biên | Vào thẳng `/checkout` khi giỏ trống | Quay về giỏ hoặc có câu báo, không trang trắng | ☐ |
| TC-ORD04-07 | Đồng thời | Giá đổi giữa lúc xem trước và bấm Đặt hàng | Có câu báo giá mới, không âm thầm tính giá khác | ☐ |
| TC-ORD04-08 | Giao diện | Khổ 360 px | Tổng tiền và nút Đặt hàng luôn thấy | ☐ |

## UC-ORD-06 — Phí vận chuyển

Nơi thao tác: `/checkout`. Kịch bản có sẵn: [2026-11-26-c2](../kich-ban-2026-11-26-c2.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD06-01 | Chính | Nội tỉnh và liên tỉnh | Phí khác nhau, có tên hãng | ☐ |
| TC-ORD06-02 | Chính | Kiện nặng 500 g và 20 kg | Phí tăng theo cân nặng; nhiều món cùng shop chỉ tính một lần ship | ☐ |
| TC-ORD06-03 | Chính | Mọi món của kiện do shop trả ship | Phí hiện 0đ; phần này trừ vào tiền shop | ☐ |
| TC-ORD06-04 | Biên | Một món shop trả ship, một món không, cùng kiện | Khách chỉ trả phần ship của món không miễn; phần còn lại shop chịu | ☐ |
| TC-ORD06-05 | Sự cố | Hãng quá 3 giây hoặc lỗi | Dùng 15.000đ nội tỉnh, 30.000đ liên tỉnh, có nhãn "phí tạm tính" | ☐ |
| TC-ORD06-06 | Sự cố | Hãng không phục vụ tuyến | Kiện đó không đặt được, gợi ý đổi địa chỉ; kiện khác không bị ảnh hưởng | ☐ |
| TC-ORD06-07 | Chính | Khách chọn hãng khác trong danh sách | Tổng đổi theo; phiếu của shop đúng hãng | ☐ |
| TC-ORD06-08 | Sai dữ liệu | Shop tắt hết hãng trừ một | Chỉ còn hãng đó | ☐ |

## UC-ORD-07 — Đặt hàng

Nơi thao tác: `/checkout`. Kịch bản có sẵn: [2026-11-26-c2](../kich-ban-2026-11-26-c2.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD07-01 | Chính | Đặt COD một shop | Trang thành công, có mã `TR-yyyyMMdd-NNNNNN`; món rời giỏ; shop nhận thông báo | ☐ |
| TC-ORD07-02 | Chính | Đặt VNPay hai shop | Một lần thanh toán, hai đơn; ghi chú cho từng shop đúng chỗ | ☐ |
| TC-ORD07-03 | Chính | Shop đổi tên, giá, ảnh sau khi đặt | Đơn giữ thông tin lúc đặt, kể cả tên phân loại | ☐ |
| TC-ORD07-04 | Đồng thời | SKU còn 1, hai khách cùng bấm Đặt hàng | Một người được, người kia `GNE-INV-4090`; tồn là 0, không âm | ☐ |
| TC-ORD07-05 | Đồng thời | Bấm Đặt hàng hai lần, hoặc mạng rớt rồi bấm lại | Chỉ một phiên, một bộ đơn | ☐ |
| TC-ORD07-06 | Sai dữ liệu | Tổng khách trả 4.999đ chọn VNPay; 999đ chọn VietQR | Bị khóa ở giao diện, API `GNE-PAY-4221`; chưa giữ hàng | ☐ |
| TC-ORD07-07 | Biên | Tổng đúng 5.000đ với VNPay, đúng 1.000đ với VietQR | Đặt được | ☐ |
| TC-ORD07-08 | Sai dữ liệu | Một shop chuyển sang nghỉ ngay trước khi đặt | `GNE-ORD-4093`, chỉ rõ shop nào; giỏ còn nguyên | ☐ |
| TC-ORD07-09 | Quyền | Chủ shop bị đình chỉ sau khi khách đã mở checkout | Bị từ chối với `GNE-CAT-4042`, nêu món không còn bán; không giữ hàng, không trừ voucher (plan SL01) | ☐ |
| TC-ORD07-10 | Sai dữ liệu | Trong giỏ có hàng của chính mình (có trước khi mở shop) | `GNE-ORD-4094` | ☐ |
| TC-ORD07-11 | Quyền | Gửi thẳng API với giá, phí ship tự sửa | Hệ thống tính lại, không dùng số gửi lên | ☐ |
| TC-ORD07-12 | Quyền | Dùng `address_id` của người khác | `404` | ☐ |
| TC-ORD07-13 | Sự cố | Redis tắt lúc đặt hàng | `GNE-SYS-5030`, không có đơn nào được tạo; bật lại thì đặt được | ☐ |

## UC-ORD-08 — Tự hủy đơn quá hạn thanh toán

Nơi thao tác: tác vụ mỗi 60 giây. Kịch bản có sẵn: [2026-11-26-c2](../kich-ban-2026-11-26-c2.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD08-01 | Hết hạn | Đặt VNPay rồi bỏ đó quá 15 phút | Đơn "Tự hủy do quá hạn"; tồn, voucher, Điểm, suất Flash Sale trả lại đủ | ☐ |
| TC-ORD08-02 | Biên | Thanh toán ở giây cuối, IPN về sau khi phiên hết hạn nhưng tác vụ chưa quét | Đơn được ghi nhận đã trả, không bị hủy | ☐ |
| TC-ORD08-03 | Hết hạn | IPN về sau khi đơn đã hủy | Đơn không sống lại; tự mở lệnh hoàn `TRDP` đúng số tiền | ☐ |
| TC-ORD08-04 | Đồng thời | Tác vụ chạy trùng lúc khách bấm hủy | Tồn chỉ trả một lần | ☐ |
| TC-ORD08-05 | Chính | Khách mở trang đơn vừa hết hạn | Câu báo hết hạn, có nút Mua lại; không còn nút thanh toán | ☐ |
| TC-ORD08-06 | Chính | Đơn COD để quá 15 phút | Không bị hủy | ☐ |
| TC-ORD08-07 | Sự cố | Tắt backend 30 phút rồi bật | Các phiên quá hạn được dọn ở lượt đầu tiên | ☐ |

## UC-ORD-09 — Theo dõi đơn

Nơi thao tác: `/orders`, `/orders/[id]`. Kịch bản có sẵn: [2026-11-30-c5](../kich-ban-2026-11-30-c5.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD09-01 | Chính | Đi hết một đơn từ đặt tới giao | Mỗi bước đổi nhãn và thêm dòng hành trình có giờ | ☐ |
| TC-ORD09-02 | Chính | Lọc theo từng tab, tìm theo mã đơn, tên sản phẩm | Đúng số đơn; bộ lọc còn khi quay lại | ☐ |
| TC-ORD09-03 | Biên | Khách chưa có đơn; lọc không ra | Hai câu báo khác nhau | ☐ |
| TC-ORD09-04 | Chính | Đơn giao thất bại 1 lần rồi giao lại thành công | Hành trình thể hiện đủ, không mất dòng cũ | ☐ |
| TC-ORD09-05 | Chính | Hãng báo mất kiện | "Đang xác minh"; không ghi đã hoàn tiền khi nhân viên chưa xác nhận | ☐ |
| TC-ORD09-06 | Quyền | Mở đơn của người khác bằng id | `GNE-ORD-4041`, HTTP 404 | ☐ |
| TC-ORD09-07 | Sự cố | Mất mạng WebSocket | Tải lại vẫn thấy trạng thái mới | ☐ |
| TC-ORD09-08 | Biên | Hơn 50 đơn | Tải thêm được, không trùng, không sót | ☐ |

## UC-ORD-10 — Khách hủy đơn

Nơi thao tác: `/orders/[id]`. Kịch bản có sẵn: [2026-11-30-c5](../kich-ban-2026-11-30-c5.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD10-01 | Chính | Hủy đơn COD khi shop chưa xác nhận, chọn lý do | Hủy ngay; tồn trả lại; shop được báo | ☐ |
| TC-ORD10-02 | Chính | Hủy đơn VNPay đã trả, trước khi bàn giao | Hủy và tự hoàn đủ 100% gồm cả ship; khách thấy tiến độ hoàn | ☐ |
| TC-ORD10-03 | Sai dữ liệu | Hủy khi đơn đã "Chờ lấy hàng" hoặc đang giao | Nút ẩn, API `GNE-ORD-4092` | ☐ |
| TC-ORD10-04 | Chính | Phiên hai shop chưa trả, hủy | Hủy cả nhóm; giao diện nói rõ trước khi xác nhận | ☐ |
| TC-ORD10-05 | Chính | Phiên hai shop đã trả, hủy một đơn | Đơn kia chạy tiếp; tiền hoàn đúng phần của đơn hủy | ☐ |
| TC-ORD10-06 | Chính | Có voucher sàn ở phiên hai shop: hủy một, rồi hủy nốt | Lần đầu chưa trả lượt voucher sàn, lần hai mới trả; voucher shop trả ngay | ☐ |
| TC-ORD10-07 | Chính | Đơn có dùng Điểm | Điểm về đủ, giữ hạn dùng của lô cũ | ☐ |
| TC-ORD10-08 | Đồng thời | Khách bấm Hủy cùng lúc shop bấm Đã đóng gói | Chỉ một thao tác thắng; người kia thấy câu báo rõ | ☐ |
| TC-ORD10-09 | Sai dữ liệu | Lý do "Khác" không ghi chú; ghi chú trên 500 ký tự | Báo lỗi ở ô | ☐ |
| TC-ORD10-10 | Quyền | Hủy đơn của người khác qua API | 404 | ☐ |
| TC-ORD10-11 | Hết hạn | Shop xác nhận đơn đã trả tiền rồi bỏ đó quá hạn bàn giao; khách bấm hủy | Khách đã được báo shop trễ và ngày đơn sẽ tự hủy; hủy được ngay, nhận lại đủ tiền (plan SL07) | ☐ |

## UC-ORD-11 — Xác nhận đã nhận hàng

Nơi thao tác: `/orders/[id]`. Kịch bản có sẵn: [2026-11-30-c5](../kich-ban-2026-11-30-c5.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD11-01 | Chính | Đơn VNPay đã giao, bấm Đã nhận hàng | Hoàn thành; ví shop tăng đúng số thực nhận; mở nút Đánh giá | ☐ |
| TC-ORD11-02 | Chính | Đơn COD đã giao, chưa đối soát | Ghi nhận xác nhận; shop chưa có tiền; câu báo dễ hiểu, không có "PENDING_FUNDING" | ☐ |
| TC-ORD11-03 | Chính | Sau ca trên, nhân viên đối soát COD | Đơn tự hoàn thành và shop nhận tiền | ☐ |
| TC-ORD11-04 | Đồng thời | Bấm hai lần, hoặc bấm ở hai tab | Ví chỉ cộng một lần | ☐ |
| TC-ORD11-05 | Sai dữ liệu | Bấm khi đơn chưa giao (API) | `GNE-ORD-4095` | ☐ |
| TC-ORD11-06 | Sai dữ liệu | Đang có yêu cầu trả hàng mở | Nút ẩn hoặc bị chặn, nêu lý do | ☐ |
| TC-ORD11-07 | Biên | Đơn đã đủ 7 ngày, bấm đúng lúc tác vụ tự hoàn tất chạy | Chỉ một lần giải ngân | ☐ |

## UC-ORD-12 — Tự hoàn tất sau 7 ngày

Nơi thao tác: tác vụ mỗi giờ. Kịch bản có sẵn: [2026-11-30-c5](../kich-ban-2026-11-30-c5.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-ORD12-01 | Hết hạn | Đơn đã giao 7 ngày trước, đã có tiền, không khiếu nại | Tự hoàn thành và giải ngân | ☐ |
| TC-ORD12-02 | Biên | Đã giao 6 ngày 23 giờ | Chưa hoàn thành | ☐ |
| TC-ORD12-03 | Hết hạn | Đủ 7 ngày nhưng đang có yêu cầu trả hàng | Bỏ qua cho tới khi yêu cầu đóng | ☐ |
| TC-ORD12-04 | Hết hạn | Đủ 7 ngày, COD chưa đối soát | Không giải ngân | ☐ |
| TC-ORD12-05 | Hết hạn | Đủ 7 ngày, ký quỹ bị phong tỏa | Không giải ngân; gỡ phong tỏa thì lượt sau chạy | ☐ |
| TC-ORD12-06 | Chính | Khách xem đơn | Có ngày dự kiến tự hoàn tất | ☐ |

## UC-PAY-01 — Thanh toán VNPay và VietQR

Nơi thao tác: `/checkout`, `/checkout/result`. Kịch bản có sẵn: [2026-11-28-c3](../kich-ban-2026-11-28-c3.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PAY01-01 | Chính | VNPay thành công ở trang giả lập | Về trang kết quả; đơn "Đã thanh toán" | ☐ |
| TC-PAY01-02 | Chính | VietQR: quét, giả lập SePay báo tiền | Trang tự đổi sang thành công, không cần bấm | ☐ |
| TC-PAY01-03 | Chính | VNPay hủy ở cổng | "Thanh toán thất bại", hàng vẫn giữ, có nút thử lại và đổi cách trả | ☐ |
| TC-PAY01-04 | Chính | Đổi VNPay sang VietQR rồi sang COD trong 15 phút | Đơn cũ giữ nguyên, không tạo đơn mới | ☐ |
| TC-PAY01-05 | Quyền | Sửa tay tham số thành công trên đường dẫn kết quả | Trang không ghi nhận đã trả; chỉ IPN mới đổi trạng thái | ☐ |
| TC-PAY01-06 | Biên | Đếm ngược VietQR về 0 | Mã QR ẩn, báo hết hạn; không khuyến khích chuyển tiếp | ☐ |
| TC-PAY01-07 | Sai dữ liệu | Phiên đã trả xong hoặc đã hủy mà vẫn bấm thanh toán ở tab cũ | `GNE-PAY-4094`, dẫn về trang đơn; phiên hết 15 phút thì `GNE-INV-4093` | ☐ |
| TC-PAY01-08 | Chính | Đóng trang VietQR, mở lại từ Đơn mua | Vẫn đúng phiên, đúng số tiền, đúng thời gian còn lại | ☐ |
| TC-PAY01-09 | Đồng thời | Mở hai tab cùng thanh toán một phiên bằng hai cách, trả cả hai | Ghi nhận một, khoản kia tự mở lệnh hoàn trả trùng | ☐ |
| TC-PAY01-10 | Giao diện | Chữ trên màn VietQR | "Nội dung chuyển khoản", không có "Nội dung CK", "SePay", "webhook" (plan CU03); nút chép số tài khoản, số tiền, nội dung | ☐ |
| TC-PAY01-11 | Sự cố | **[khóa]** VNPay sandbox với thẻ NCB | Thành công; mã giao dịch thật có trong màn Admin | ☐ |

## UC-PAY-03 — IPN VNPay và webhook SePay

Nơi thao tác: API. Kịch bản có sẵn: [2026-11-28-c3](../kich-ban-2026-11-28-c3.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PAY03-01 | Chính | IPN hợp lệ | `RspCode 00`; đơn đã trả, sổ cái ghi đủ hai chiều | ☐ |
| TC-PAY03-02 | Đồng thời | Gửi lại đúng IPN đó 5 lần, có hai lần cùng lúc | Các lần sau `02`; sổ cái không thêm dòng | ☐ |
| TC-PAY03-03 | Sai dữ liệu | Chữ ký sai; mã không tồn tại; số tiền lệch | Lần lượt `97`, `01`, `04`; đơn không đổi | ☐ |
| TC-PAY03-04 | Sai dữ liệu | SePay thiếu khóa hoặc sai khóa | 401, không ghi gì | ☐ |
| TC-PAY03-05 | Biên | Tiền về thiếu 1đ, thừa 1đ, nội dung không có mã | Nằm ở "Giao dịch chưa khớp", đơn chưa trả, nhân viên được báo | ☐ |
| TC-PAY03-06 | Biên | Nội dung bị ngân hàng thêm chữ: "MBVCB.123 TR45 CHUYEN TIEN", viết thường | Vẫn tách đúng mã | ☐ |
| TC-PAY03-07 | Đồng thời | Cùng id giao dịch SePay gửi lại | Không ghi lần hai, vẫn trả 200 | ☐ |
| TC-PAY03-08 | Chính | Khách quét lại mã đã trả | Mở lệnh hoàn trả trùng, khách được mời nhập tài khoản nhận | ☐ |
| TC-PAY03-09 | Sự cố | Backend tắt lúc tiền về, bật lại, SePay gửi lại | Ghi nhận được; tác vụ khớp lại không cộng hai lần | ☐ |
| TC-PAY03-10 | Sự cố | **[khóa]** Chuyển khoản thật 1.000đ | Ghi nhận trong vài giây | ☐ |

## UC-PAY-05 — Ký quỹ và hoa hồng

Nơi thao tác: `/seller/wallet`, `/admin/ledger`. Kịch bản có sẵn: [2026-11-28-c3](../kich-ban-2026-11-28-c3.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PAY05-01 | Chính | Đơn 500.000đ, hoa hồng 5%, không voucher | Thực nhận 475.000đ ở mọi màn có hiện | ☐ |
| TC-PAY05-02 | Chính | Có voucher shop 50.000đ | Hoa hồng tính theo luật policy mục 7; số trên ví khớp tính tay | ☐ |
| TC-PAY05-03 | Chính | Có voucher sàn và Điểm | Shop nhận như không giảm; phần giảm là chi phí của sàn | ☐ |
| TC-PAY05-04 | Chính | Shop trả phí ship | Trừ thêm phí ship vào phần thực nhận | ☐ |
| TC-PAY05-05 | Biên | Số lẻ gây làm tròn (3 món 33.333đ, voucher 10.000đ) | Tổng các dòng bằng đúng tổng đơn, không lệch 1đ | ☐ |
| TC-PAY05-06 | Chính | Đơn COD vừa đặt | Ghi "chờ đối soát", không tính vào số dư | ☐ |
| TC-PAY05-07 | Chính | Admin phong tỏa rồi gỡ phong tỏa | Không giải ngân khi đang phong tỏa; có nhật ký, có lý do | ☐ |
| TC-PAY05-08 | Sai dữ liệu | Phong tỏa khi đang có lệnh hoàn chạy | `GNE-PAY-4095` | ☐ |
| TC-PAY05-09 | Sai dữ liệu | Phong tỏa ký quỹ đã giải ngân | `GNE-PAY-4093` | ☐ |

## UC-PAY-06 — Sổ cái và tất toán

Nơi thao tác: `/admin/ledger`, `/admin/settlements`, `/admin/bank-transactions`. Kịch bản có sẵn: [2026-11-28-c3](../kich-ban-2026-11-28-c3.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PAY06-01 | Chính | Xem sổ cái sau một đơn đi trọn vòng | Mỗi nhóm bút toán Nợ bằng Có; bấm mã tham chiếu mở đúng chứng từ | ☐ |
| TC-PAY06-02 | Chính | Lọc theo tài khoản, sự kiện, ngày; xuất CSV | Tệp mở bằng Excel đọc được tiếng Việt, đúng bộ lọc | ☐ |
| TC-PAY06-03 | Quyền | Thử `UPDATE`, `DELETE` trên `financial_ledger` | CSDL từ chối | ☐ |
| TC-PAY06-04 | Chính | Lập phiếu tất toán VNPay, phí ship hãng, hãng đền | Số dư từng ô giảm đúng | ☐ |
| TC-PAY06-05 | Sai dữ liệu | Tất toán vượt số dư; dùng lại giao dịch ngân hàng | `GNE-PAY-4222`; `GNE-PAY-4096` | ☐ |
| TC-PAY06-06 | Đồng thời | Hai nhân viên cùng lập phiếu cho một giao dịch | Một phiếu được, người kia nhận lỗi | ☐ |
| TC-PAY06-07 | Sai dữ liệu | Hủy hoặc xác nhận một phiếu đã hoàn tất | `GNE-PAY-4097` | ☐ |
| TC-PAY06-08 | Chính | Giao dịch chưa khớp › Khớp lại | Khớp thì rời danh sách; không khớp thì nói lý do | ☐ |
| TC-PAY06-09 | Hết hạn | Tác vụ đối soát 02:00 khi mọi thứ đúng; khi cố tình sửa lệch một dòng ở CSDL thử | Lần đầu im lặng; lần sau nhân viên nhận cảnh báo | ☐ |
| TC-PAY06-10 | Quyền | Nhân viên không có quyền tài chính | Không thấy mục, mở đường dẫn bị chặn | ☐ |
| TC-PAY06-11 | Giao diện | Đầu mỗi trang | Có một dòng giải thích trang dùng để làm gì (plan CU05) | ☐ |

## UC-PAY-07 — Giải ngân về ví shop

Nơi thao tác: tác vụ mỗi 15 phút. Kịch bản có sẵn: [2026-11-28-c3](../kich-ban-2026-11-28-c3.md).

| Mã | Loại | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-PAY07-01 | Hết hạn | Ký quỹ đủ điều kiện | Ví shop tăng, có dòng "Giải ngân", thông báo cho shop | ☐ |
| TC-PAY07-02 | Đồng thời | Tác vụ chạy trùng lúc khách bấm Đã nhận hàng | Cộng một lần | ☐ |
| TC-PAY07-03 | Chính | Đơn đã hoàn một phần | Chỉ giải ngân phần còn lại | ☐ |
| TC-PAY07-04 | Chính | Hàng thất lạc đã xác nhận, shop không có lỗi | Shop vẫn được giải ngân đúng một lần | ☐ |
| TC-PAY07-05 | Biên | Shop đang nợ sàn | Trừ nợ theo policy trước khi vào số dư; sổ có dòng riêng | ☐ |
| TC-PAY07-06 | Sai dữ liệu | Số dư ví bị sửa thẳng ở CSDL thử | Ví bị khóa (`GNE-WAL-4095`), nhân viên được báo, không cộng tiếp | ☐ |
| TC-PAY07-07 | Sự cố | Một ký quỹ lỗi trong lô | Các ký quỹ khác vẫn chạy | ☐ |
