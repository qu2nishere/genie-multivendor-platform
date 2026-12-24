# POLICY THANH TOÁN TỐI THIỂU & ĐƠN GIÁ TRỊ NHỎ

**Phiên bản:** 1.2 (đã làm cả; mục 6 làm cùng phần hoàn tiền: hệ thống tự gọi `querydr`, chỉ cho chuyển khoản tay khi VNPay xác nhận chưa hoàn, hoặc VNPay không trả lời được và Staff đã tự kiểm trên cổng)
**Ngày:** 2026-12-24
**Liên quan:** UC-PAY-01, UC-ORD-04, UC-ORD-07, UC-PRO-04, UC-PRO-10, UC-SUP-04 · API_SPEC 6.8, 6.10, 6.12 · `Policy_Voucher_Commission_Escrow_Refund.md`

## 1. Vấn đề

- VNPay chỉ nhận giao dịch **từ 5.000đ** ([FAQ VNPay](https://sandbox.vnpayment.vn/apis/docs/faqs/)). Mức tối đa không cố định, tùy hạn mức tài khoản của khách tại ngân hàng.
- BRD và LLD 9.3 có luật "giá trị hàng sau giảm ≥ 1.000đ". Đây là Price Floor (sàn giá) của Genie, không phải mức tối thiểu của VNPay. Hai số phải tách riêng.
- Trước đây mã không kiểm số nào trong hai số trên: Checkout Session có tổng dưới 5.000đ vẫn được tạo URL VNPay. Khách không trả được, còn đơn giữ hàng tới khi hết 15 phút.

## 2. Thuật ngữ

| Ký hiệu | Nghĩa |
|---|---|
| **P** = Grand Total (tổng khách trả) | Số tiền khách phải trả của **cả Checkout Session (phiên đặt hàng)**, field `grand_total`, gồm tiền hàng và phí ship sau mọi khoản giảm |
| **G** = Subtotal (tiền gốc) | Tiền hàng của cả Checkout Session trước giảm giá, field `subtotal` |
| **Price Floor** (sàn giá Genie) | Tiền hàng tối thiểu còn lại sau voucher và Điểm: 1.000đ |
| **Min Amount** (ngưỡng cổng thanh toán) | Số tiền nhỏ nhất một phương thức nhận |

Min Amount xét trên **P của cả Checkout Session**, không xét từng Sub-order (đơn con), vì một Checkout Session chỉ có một giao dịch thanh toán.

## 3. Nguyên tắc

1. **Không thu quá P.** Không làm tròn 3.000đ lên 5.000đ, không cộng phụ phí để đủ ngưỡng.
2. **Không chặn mua hàng.** Đơn nhỏ vẫn đặt được bằng phương thức khác.
3. **Không tự đổi lựa chọn của khách.** Hệ thống gợi ý, khách quyết định.
4. **Server quyết định.** Web chỉ hiển thị; server kiểm lại khi đặt hàng và khi thanh toán lại.
5. **Chặn trước khi tạo đơn.** Phương thức không hợp lệ thì không tạo phiên, không giữ hàng, không trừ voucher hay Điểm.

## 4. Ngưỡng theo phương thức

| Phương thức | Tối thiểu | Căn cứ |
|---|---:|---|
| VNPay | 5.000đ | FAQ VNPay |
| VietQR (SePay) | 1.000đ | Genie tự đặt, bằng Price Floor. **Cần chuyển khoản thử** với ngân hàng nhận tiền trước khi chốt |
| COD | Không đặt ngưỡng | Theo điều kiện COD đang có |

Các mức này nằm trong cấu hình, không viết cứng trong mã:

```yaml
genie:
  payment:
    vnpay:
      min-amount: ${VNPAY_MIN_AMOUNT:5000}
    sepay:
      min-amount: ${VIETQR_MIN_AMOUNT:1000}
  checkout:
    min-net-goods: ${CHECKOUT_MIN_NET_GOODS:1000}
```

## 5. Luật khi checkout

### 5.1. Price Floor (sàn giá Genie)

Tiền hàng sau Shop Voucher, Platform Voucher và Điểm phải ≥ `min(1.000đ, G)`, tính trên cả Checkout Session.

Nếu thấp hơn, giảm bớt ưu đãi theo thứ tự sau cho tới khi vừa đủ:

1. Điểm (phần không dùng vẫn ở trong ví của khách).
2. Platform Voucher.
3. Shop Voucher, bắt đầu từ mã đang giảm nhiều nhất; hòa thì ID nhỏ hơn trước.

Cắt xong mới phân bổ xuống từng dòng. Luật này chạy sau trần Shop Voucher + Platform Voucher ≤ 85% và trần Điểm ≤ 50%, và không áp cho phí ship.

### 5.2. Phương thức dùng được

| P | VNPay | VietQR | COD |
|---|---|---|---|
| P = 0 (không xảy ra, mục 5.4) | Khóa | Khóa | Không gọi cổng |
| 0 < P < 1.000đ | Khóa | Khóa | Được |
| 1.000đ ≤ P < 5.000đ | **Khóa** | Được | Được |
| P ≥ 5.000đ | Được | Được | Được |

### 5.3. Trải nghiệm khách

- VNPay vẫn hiện nhưng bị khóa, kèm lý do: *"VNPay chỉ nhận thanh toán từ 5.000đ. Vui lòng chọn VietQR hoặc COD."*
- Khách đang chọn VNPay mà P tụt dưới 5.000đ (vừa thêm voucher, vừa bật Điểm): bỏ chọn VNPay và yêu cầu chọn lại. Không tự chuyển sang COD.
- Nếu số Điểm đang dùng ≥ `5.000 − P`, hiện nút: *"Dùng bớt {5.000 − P} Điểm để thanh toán bằng VNPay."* Khách bấm thì mới áp dụng.
- Không gợi ý bỏ voucher.

### 5.4. Đơn 0đ

Giá sản phẩm luôn lớn hơn 0 và Price Floor ở mục 5.1 giữ lại ít nhất `min(1.000đ, G)` tiền hàng, nên P luôn lớn hơn 0. Nếu cấu hình sai khiến P = 0 thì VNPay và VietQR bị khóa vì dưới mức tối thiểu, không có lời gọi cổng nào. Không làm luồng "đơn 0đ" riêng.

### 5.5. Thanh toán lại, đổi phương thức

Áp đúng bảng 5.2 trên tổng tiền đã chốt của Checkout Session. Lúc này không đổi được voucher hay Điểm, nên chỉ gợi ý phương thức khác.

## 6. Refund (hoàn tiền) số nhỏ

Ngưỡng 5.000đ là của **thanh toán**. Tài liệu VNPay đã tra không nêu mức hoàn tối thiểu, nên không được suy ra là có hoặc không có.

1. Hoàn đúng số khách được nhận, kể cả vài trăm đồng. Không giữ lại, không quy đổi thành Điểm nếu khách chưa đồng ý.
2. Giao dịch VNPay: gọi API hoàn như bình thường.
3. VNPay từ chối và Staff kiểm tra xác nhận **chưa hoàn**: chuyển lệnh sang chuyển khoản tay `TRRF{id}`, dùng tài khoản nhận hoàn do khách cung cấp. Phải truy vấn `querydr` trước khi chuyển để tránh hoàn hai lần. VNPay không trả lời được (lỗi mạng, tài khoản chưa được cấp quyền truy vấn) thì Staff tự xem giao dịch trên cổng VNPay, ghi lại kết quả (10–500 ký tự, lưu nhật ký) rồi mới được chuyển. Lời ghi này không lấn át câu trả lời của VNPay: VNPay báo đã hoàn thì đóng lệnh, báo đang xử lý thì phải chờ.
4. Khi chuyển khoản tay, Ledger ghi Credit (ghi có) `BANK`, không ghi Credit `GATEWAY_CLEARING`.
5. Tiền mặt phải hoàn bằng 0 (phần trả chỉ gồm Điểm): không tạo lệnh hoàn, chỉ hoàn Điểm và đóng yêu cầu.

## 7. Hợp đồng API

**6.8 Xem trước** nhận thêm `coin_limit` (dùng tối đa chừng đó Điểm, trống = theo mức cho phép) và trả thêm khối dưới đây. 6.10, 6.11, 6.12 trả cùng khối này để màn thanh toán lại biết phương thức nào bị khóa:

```json
"payment_methods": [
  { "method": "VNPAY", "is_available": false, "reason": "BELOW_MIN_AMOUNT", "min_amount": 5000, "coin_reduction_needed": 2000 },
  { "method": "VIETQR", "is_available": true, "reason": null, "min_amount": 1000 },
  { "method": "COD", "is_available": true, "reason": null, "min_amount": null }
]
```

`coin_reduction_needed` là `null` khi giảm Điểm không đủ để đạt ngưỡng.

**6.10 Đặt hàng** (cũng nhận `coin_limit`) và **6.12 Thanh toán lại**: phương thức dưới ngưỡng trả lỗi mới, rollback toàn bộ:

```
422 GNE-PAY-4221  details { method, amount, min_amount }
"Số tiền thanh toán thấp hơn mức tối thiểu của phương thức này."
```

## 8. Ví dụ

| # | Tình huống | Kết quả |
|---|---|---|
| 1 | Hàng 20.000đ, voucher 16.000đ, ship 0đ → P = 4.000đ | Khóa VNPay; còn VietQR, COD |
| 2 | Hàng 6.000đ, dùng 3.000 Điểm, ship 0đ → P = 3.000đ | Gợi ý dùng bớt 2.000 Điểm → P = 5.000đ, VNPay mở |
| 3 | Hai shop, mỗi Sub-order 3.000đ → P = 6.000đ | VNPay dùng được vì xét cả Checkout Session |
| 4 | Hàng 1.500đ, dùng 750 Điểm, ship 0đ | Price Floor cắt còn 500 Điểm → P = 1.000đ |
| 5 | Hàng 4.000đ, ship 15.000đ → P = 19.000đ | VNPay dùng được |

## 9. Checklist QA

- [x] P = 4.999đ khóa VNPay; P = 5.000đ mở VNPay.
- [x] Gọi thẳng API 6.10 với VNPay và P = 4.999đ → `422 GNE-PAY-4221`; không có phiên, đơn, giữ hàng; voucher và Điểm không bị trừ.
- [x] API 6.12 cũng chặn như trên; giao dịch đang chờ trước đó không bị hủy.
- [x] Checkout Session nhiều shop xét tổng, không xét từng Sub-order.
- [x] Bật / tắt Điểm hoặc đổi voucher → trạng thái phương thức cập nhật theo.
- [x] Price Floor cắt đúng thứ tự Điểm → Platform Voucher → Shop Voucher; tổng phân bổ theo dòng khớp số giảm.
- [x] Hàng có giá dưới 1.000đ không bị thu quá giá hàng.
- [ ] Hoàn VNPay dưới 5.000đ có đường xử lý tới cùng, không hoàn trùng.
- [x] Đổi ngưỡng bằng biến môi trường, không sửa mã.

## 10. Nơi cần sửa khi duyệt policy

| Nơi | Nội dung |
|---|---|
| BRD (bảng quy tắc voucher), LLD 9.3, BAO_CAO_KIEN_THUC_KINH_DOANH | Ghi rõ 1.000đ là Price Floor, khác Min Amount của cổng |
| Usecase UC-PAY-01, UC-ORD-07 | Thêm nhánh dưới ngưỡng; ghi lại đơn 0đ là nhánh phòng vệ |
| API_SPEC 6.8, 6.10, 6.12, 15 | `payment_methods`, `GNE-PAY-4221` |
| `docs/cau-hinh-moi-truong.md`, `.env.example` | Ba biến cấu hình mới |
| Backend | `StackingEngine` (Price Floor), `CheckoutService.doPlace` và `CheckoutPaymentService.switchMethod` (kiểm Min Amount), `RefundPaymentFacade` (chuyển sang chuyển khoản tay) |
| Web | Chọn phương thức ở trang Thanh toán và màn thanh toán lại; khóa `errors.GNE-PAY-4221` vi / en |
