# Kịch bản kiểm thử: sửa sổ cái (policy 2.3)

> Luật gốc: [Policy_Voucher_Commission_Escrow_Refund.md](../Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) mục 9.3, 9.4, 10.6, bài K9 đến K11
> Plan và tiến độ: [plan](../../plan/2026-12-22/so-cai/plan_sua_so_cai.md) · [progress](../../plan/2026-12-22/so-cai/progress_sua_so_cai.md)
> Chuẩn bị môi trường: [huong-dan-chay-local.md](../huong-dan-chay-local.md)

## 1. Cấu hình

| Nơi | Giá trị |
|---|---|
| `.env` | `PAYMENT_MODE=stub`, `GHN_MODE=stub`, `CARRIER_MODE=stub`, `GENIE_SEED_DEMO=true`, `SMTP_HOST=localhost`, `SMTP_PORT=1025`, `GHN_WEBHOOK_SECRET=<chuỗi tự đặt>` |
| `web/.env` | `PUBLIC_REAL_API` có thêm `refunds`, `payment-refunds`, `settlements`, `bank-transactions`, `carrier-claims`, `ledger` (đủ cờ: chép dòng này từ `web/.env.example`) |
| Mật khẩu tài khoản mẫu | `Genie@123` |

Giả lập hãng vận chuyển: `node scripts/webhooks/carrier-journey.mjs --tracking <mã vận đơn> --journey lost` (picked → storing → lost)
hoặc `--journey delivered`. Giả lập SePay: `scripts/webhooks/sepay-webhook.http` (đổi `transferType`, `transferAmount`, `content`).
Đối soát tay: `scripts/sql/ledger-reconciliation.sql`, hoặc Admin gọi `POST /api/v1/admin/ledger-reconciliation`.

## 2. Test tự động

| Bộ | Lệnh | Phủ |
|---|---|---|
| `LedgerInvariantIT` | `./mvnw verify -Dit.test=LedgerInvariantIT` | Sáu đơn đủ kết cục (giao, hủy, hoàn sau giao, mất trả trước, mất COD, trả trùng), tất toán hãng, khoản đền và VNPay. Mọi tài khoản trung gian của nhóm về 0, nhóm cân Nợ / Có, BANK khớp tiền ra vào, đối soát hằng đêm không nêu đơn nào |
| `PolicyScenariosIT` (18 ca) | `./mvnw verify -Dit.test=PolicyScenariosIT` | Bài D1 đến D4, K1 đến K10. K9, K10 chạy tới phiếu tất toán khoản đền |
| `RefundWhileFrozenIT`, `BankRematchIT`, `LostParcelIT`, `LostReturnIT`, `DuplicatePaymentRefundIT`, `SettlementIT`, `LedgerReconciliationChecksIT` | như trên | Từng giai đoạn L01 đến L08 |
| Web | `cd web && npm run verify` | Kiểu, lint, Vitest (luật tất toán, bộ lọc sổ cái), i18n |

## 3. Ca thử tay trên trình duyệt

Ba vai: khách `mai.tran@gmail.com`, chủ shop TechZone, Admin. Cột **Kết quả** do người chạy điền.

| Mã | Vai | Thao tác | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-LED-01 | Admin | Đơn đang có yêu cầu hoàn tiền chưa chi. Mở Khiếu nại, bấm Phong tỏa | Nút bị khóa, ghi "đang hoàn tiền"; gọi API nhận `409 GNE-PAY-4095` | Chưa chạy |
| TC-LED-02 | Admin | Ký quỹ đang phong tỏa, phân xử khách thắng; sau đó gỡ phong tỏa | Kết quả phân xử được ghi nhưng chưa có lệnh hoàn; gỡ phong tỏa thì khách được hoàn ngay, ký quỹ `REFUNDED` | Chưa chạy |
| TC-LED-03 | Admin | Gửi SePay tiền vào `TR<id>` khi ký quỹ đơn đang phong tỏa, mở Giao dịch ngân hàng | Dòng ghi `ERROR`, số lần thử tăng. Gỡ phong tỏa thì tự khớp; bấm Khớp lại cũng được | Chưa chạy |
| TC-LED-04 | Khách, shop | Đơn VNPay đang giao, chạy `carrier-journey --journey lost` | Khách và shop nhận thông báo "báo thất lạc"; đơn vẫn Đang giao; chi tiết đơn có ghi chú thất lạc | Chưa chạy |
| TC-LED-05 | Admin | Mở Khoản đòi hãng, xác nhận khoản ở TC-LED-04 | Đơn hủy lý do thất lạc, khách được hoàn đủ, ví shop cộng tiền hàng sau hoa hồng, kho không tăng; khoản sang `OPEN`; shop nhận một email "bị đơn vị vận chuyển làm mất — shop vẫn nhận tiền", số tiền bằng số cộng vào ví | Chưa chạy |
| TC-LED-06 | Admin | Mở một khoản báo mất rồi bấm Bỏ qua, sau đó gửi webhook `delivered` | Khoản `DISMISSED`, đơn đi tiếp theo trạng thái hãng mới nhất | Chưa chạy |
| TC-LED-07 | Khách | Hai tab VNPay cùng phiên, trả cả hai | Đơn đặt bình thường; trang Đơn hàng hiện thẻ "Khoản hoàn do trả trùng" trạng thái Thành công | Chưa chạy |
| TC-LED-08 | Khách, Admin | VietQR trả sau khi phiên hết hạn | Khách được nhắc nhập tài khoản nhận; Admin thấy lệnh `TRDP` ở mục Lệnh hoàn; chuyển khoản đúng số qua SePay → Thành công | Chưa chạy |
| TC-LED-09 | Admin | Tất toán → Trả hãng vận chuyển: chọn GHN, chọn các đơn, nhập số hóa đơn | Phiếu `PENDING` hiện nội dung `TRST<id>`; SePay tiền ra đúng số → `POSTED`, chênh lệch vào Marketing Expense | Chưa chạy |
| TC-LED-10 | Admin | Tất toán → VNPay chuyển tiền về: chọn giao dịch ngân hàng, nhập số gộp | Số gộp lớn hơn Gateway Clearing bị từ chối `GNE-PAY-4222`; đúng số → phần chênh vào phí cổng | Chưa chạy |
| TC-LED-11 | Admin | Tất toán → Hãng đền: phân bổ một giao dịch cho hai khoản, đền thiếu, tick "chấp nhận thiếu" | Hai khoản `SETTLED`, phần thiếu vào Carrier Loss; khoản còn lại có thể Xóa nợ kèm lý do | Chưa chạy |
| TC-LED-12 | Admin | Sổ cái: lọc tài khoản `CARRIER_LOSS_EXPENSE`, bấm mã `STL-…` | Chỉ hiện dòng của tài khoản đó; link mở đúng phiếu tất toán | Chưa chạy |
| TC-LED-13 | Shop | Seller Center → Đơn hàng, lọc Đã đóng | Đơn COD bị hủy trước khi thu tiền hiện nhãn "Đã đóng, chưa thu tiền" | Chưa chạy |
| TC-LED-15 | Khách, Admin | Trả xong đơn VietQR, chuyển khoản lại đúng nội dung `TR<id>` với số tiền khác | Đơn giữ nguyên; dòng ngân hàng `MATCHED`, ghi `DUPLICATE_PAYMENT_REFUND`; khách thấy lệnh hoàn đúng số vừa chuyển và nhập được tài khoản nhận | Chưa chạy |
| TC-LED-16 | Khách | Chọn VietQR, đổi sang VNPay, rồi chuyển khoản vào mã VietQR cũ | Phiên vẫn chờ trả bằng VNPay; có lệnh hoàn khoản vừa chuyển | Chưa chạy |
| TC-LED-17 | Khách | Mở trang VNPay, đổi sang COD, quay lại tab VNPay cũ và trả | Đơn COD giữ nguyên; VNPay tự hoàn, khách nhận thông báo | Chưa chạy |
| TC-LED-14 | Admin | Chạy đối soát (`POST /admin/ledger-reconciliation`) sau các ca trên | Không có phát hiện mới cho các đơn đã thử | Chưa chạy |

Mỗi màn mới (Giao dịch ngân hàng, Khoản đòi hãng, Tất toán) kiểm tương phản ở cả 9 theme (`?theme=…`).

## 4. Còn nợ

| Việc | Lý do |
|---|---|
| VNPay sandbox thật, VietQR 1.000đ thật (L09.04, P10.03) | Cần khóa sandbox và địa chỉ nhận IPN công khai — dùng bản triển khai AWS |
| Đếm dữ liệu kẹt trên AWS (`ledger-reconciliation.sql`) | Chạy trên RDS khi được cấp quyền đọc |
| Playwright cho luồng thất lạc (L04.08) | Mới có script webhook và test tích hợp |
| Kiểm tay 9 theme cho màn Tất toán (L07.05) | Cần người xem |
| Chạy Playwright (L09.02) | Xong 2026-12-23: 48 qua, 8 bỏ qua (các spec cần backend thật). `playwright.config.ts` nay luôn dùng dữ liệu mock nên không phụ thuộc `web/.env` |
