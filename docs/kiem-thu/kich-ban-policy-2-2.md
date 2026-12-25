# Kịch bản kiểm thử: policy giảm giá, phí ship và hoàn tiền 2.2

> Luật gốc: [Policy_Voucher_Commission_Escrow_Refund.md](../Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) · [Policy_Thanh_Toan_Toi_Thieu.md](../Document/kien-thuc/Policy_Thanh_Toan_Toi_Thieu.md)
> Plan và tiến độ: [plan](../../plan/2026-12-22/code/plan_sua_code_policy.md) · [progress](../../plan/2026-12-22/code/progress_sua_code_policy.md)
> Chuẩn bị môi trường: [huong-dan-chay-local.md](../huong-dan-chay-local.md)

## 1. Cấu hình

| Nơi | Giá trị |
|---|---|
| `.env` | `PAYMENT_MODE=stub`, `GHN_MODE=stub`, `CARRIER_MODE=stub`, `GENIE_SEED_DEMO=true`, `SMTP_HOST=localhost`, `SMTP_PORT=1025`, `GHN_WEBHOOK_SECRET=<chuỗi tự đặt>` |
| `web/.env` | `PUBLIC_REAL_API` có các nhóm giỏ, thanh toán, đơn, trả hàng, ví, voucher, quản trị |
| Mật khẩu tài khoản mẫu | `Genie@123` |

Báo đã giao thay cho hãng: `POST /api/v1/shipping/ghn/webhook/<chuỗi tự đặt>` với `{"OrderCode": "<mã vận đơn>", "Status": "picked", "Time": "<ISO>"}`, sau đó gửi lại với `"Status": "delivered"`.

## 2. Test tự động

| Bộ | Lệnh | Phủ |
|---|---|---|
| `PolicyScenariosIT` (16 ca) | `./mvnw verify -Dit.test=PolicyScenariosIT` | Bài D1 đến D4, K1 đến K8: đặt hàng, giao, trả hàng, Release; so tiền khách, shop, sàn, hãng và Ledger với lời giải của policy |
| `ReturnShippingIT`, `ShippingLedgerIT`, `CheckoutPromotionIT` | như trên | Ship theo bên có lỗi, sổ phí ship, giới hạn giảm giá |
| `policy-real.spec.ts` (3 ca, 2 khổ màn) | `E2E_DEV=1 E2E_REAL_API=1 npx playwright test policy-real --workers=1` | Ca TC-POL-01, 02, 03 dưới đây. Chạy từng khổ màn cách nhau một phút, vì mỗi IP chỉ đăng nhập được 10 lần mỗi phút |

## 3. Ca thử tay trên trình duyệt

Kết quả ghi ngày 2026-12-22, hệ thống thật chạy cục bộ, cổng thanh toán và hãng vận chuyển ở chế độ giả lập.

| Mã | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|
| TC-POL-01 | Chủ Shoe Republic vào Cài đặt, bật Miễn phí vận chuyển từ 250.000đ, lưu, tải lại. Khách mua đôi giày 259.000đ | Mức vẫn còn sau khi tải lại. Khách thấy "Shop miễn phí vận chuyển", trả 259.000đ | Đạt |
| TC-POL-02 | Khách mua Lót ly giấy 4.000đ của Home & Living | VNPay bị khóa kèm "chỉ nhận thanh toán từ 5.000₫"; VietQR và COD chọn được; hệ thống không tự đổi sang COD | Đạt |
| TC-POL-03 | Shop mở form Tạo voucher | Không có lựa chọn Freeship, có link Mở Cài đặt. Gọi thẳng API với `FREESHIP` nhận `422`, `discount_type: NOT_ALLOWED` | Đạt |
| TC-POL-04 | `mai.tran@gmail.com` (1.250 Điểm) mua Que khuấy 6.000đ, bật Điểm, bấm "Dùng bớt 250 Điểm" | Tổng từ 4.750đ lên 5.000đ, VNPay mở lại | Đạt |
| TC-POL-05 | Admin tạo Platform Voucher loại Freeship | Bắt buộc mức giảm tối đa; chọn được Toàn sàn, Chỉ một số shop, Trừ một số shop | Đạt |
| TC-POL-06 | Khách mua Đèn ngủ 127.000đ (Home & Living), mở bảng chọn mã | `FREESHIP30K` dùng được; `GENIESHIP20K` (trừ Home & Living) và `GENIESHIPTECH` (chỉ TechZone, Shoe Republic) bị khóa kèm lý do sai shop | Đạt |
| TC-POL-07 | Khách mua giày 208.000đ và đèn 127.000đ của hai shop | Platform Voucher 50.000đ chia 31.045 và 18.955; Freeship Voucher 30.000đ chia 15.000 và 15.000; tổng 315.000đ | Đạt |
| TC-POL-08 | Shop mở chi tiết đơn giày 259.000đ ở TC-POL-01 (Commission 8%) | 259.000 − 20.720 − 30.000 ship = 208.280đ | Đạt |
| TC-POL-09 | Trả hàng do lỗi shop, đơn trả VNPay, shop tự miễn ship, ví shop 0đ | Khách nhận 259.000đ. Shop nợ 60.000đ ship hai chiều, ví không âm, thẻ nợ hiện ở Ví & Escrow | Đạt |
| TC-POL-10 | Đơn sau của shop đó Release 191.360đ | Trừ nợ 60.000đ, ví còn 131.360đ, nợ chuyển `SETTLED` | Đạt |
| TC-POL-11 | Khách báo vỡ do vận chuyển, shop đồng ý, nhân viên CSKH chọn phán quyết C | Sau khi shop đồng ý, yêu cầu chuyển sàn chứ chưa hoàn. Sau phán quyết: khách nhận 123.045đ, shop vẫn nhận đủ 119.380đ, sàn ghi khoản đòi hãng | Đạt |
| TC-POL-12 | Đơn VietQR 4.000đ hoàn tiền không cần trả hàng, nhân viên chuyển khoản tay | Trước khi chuyển hiện "Chờ hoàn tiền" và nội dung `TRRF…`; bấm Đã chuyển khoản mới thành "Đã hoàn tiền". Shop chịu 30.000đ ship | Đạt |
| TC-POL-13 | Đơn chưa trả tiền: "Đổi phương thức" ở màn VietQR và "Thanh toán ngay" ở Đơn mua | VNPay bị khóa kèm "Chỉ nhận từ 5.000₫" | Đạt |
| TC-POL-14 | Xem các trang chính sách COD, VNPay và VietQR, vận chuyển, trả hàng, mua hàng, hoa hồng | Khớp policy | Đạt |
| TC-POL-15 | Đổi lần lượt 9 theme ở trang thanh toán, ví shop, voucher sàn, trả hàng, các trang chính sách | Chữ đạt tương phản 4,5:1 (chữ lớn 3:1). Lý do khóa VNPay gắn với ô chọn qua `aria-describedby` | Đạt |
| TC-POL-16 | Trang thanh toán ở khổ 360 px | Không tràn ngang | Đạt |
| TC-POL-17 | Đặt, hủy và hoàn tiền với **VNPay sandbox thật** | Như chế độ giả lập | 2026-12-24: trả tiền, trả lại, hủy đạt trên trang VNPay sandbox. IPN do script gửi lại vì máy dev không có địa chỉ công khai. API hoàn tiền của sandbox từ chối, mã 99 |
| TC-POL-18 | Chuyển khoản VietQR thật số tiền 1.000đ | Ngân hàng nhận, SePay báo về | Chưa chạy: mức tối thiểu 1.000đ là giá trị cấu hình, chưa kiểm với ngân hàng |

## 4. Đối chiếu sổ

Chạy sau khi thử xong:

```bash
psql "$DATABASE_URL" -f scripts/sql/kiem-tra-so-phi-ship.sql   # 0 dòng = sổ phí ship khớp vận đơn
```

```sql
SELECT sum(debit) - sum(credit) FROM financial_ledger;                     -- phải bằng 0
SELECT order_id FROM financial_ledger GROUP BY 1 HAVING sum(debit) <> sum(credit);   -- không dòng nào
SELECT e.order_id FROM escrow_ledgers e JOIN financial_ledger l USING (order_id)
WHERE e.status IN ('RELEASED', 'REFUNDED') AND l.account = 'ESCROW_LIABILITY'
GROUP BY 1 HAVING sum(l.debit) <> sum(l.credit);                                     -- không dòng nào
```

Kết quả ngày 2026-12-22: tổng Debit = tổng Credit = 1.686.045đ, không đơn nào lệch, Escrow các đơn đã đóng về 0, số dư ví hai shop có giao dịch bằng đúng Vendor Payable (131.360đ và 89.380đ), script phí ship trả 0 dòng.
