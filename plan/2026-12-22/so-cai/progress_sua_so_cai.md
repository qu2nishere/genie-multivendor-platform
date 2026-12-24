# PROGRESS SỬA SỔ CÁI

| | |
|---|---|
| **Plan** | [plan_sua_so_cai.md](./plan_sua_so_cai.md) |
| **Cập nhật gần nhất** | 2026-12-24: email mất kiện cho shop (L04.07) |
| **Trạng thái** | 67 / 70 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua có lý do thì `[-]` và ghi vào Ghi chú. Sau mỗi buổi: cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và một dòng Nhật ký có mã commit hoặc số PR.

## Tổng quan

| Giai đoạn | Lớp | Task | Xong | Phụ trách | PR | Trạng thái |
|---|---|---:|---:|---|---|---|
| L00 Bổ sung luật | Tài liệu | 5 | 5 | Claude | `docs/ledger-policy-additions` | Xong |
| L01 Hoàn tiền không hỏng khi phong tỏa | DB, API, UI, test | 8 | 8 | Claude | `bugfix/refund-while-frozen` | Xong |
| L02 Tự khớp lại | API, UI, test | 7 | 7 | Claude | `feature/bank-transaction-rematch` | Xong |
| L03 Thất lạc chiều đi | DB, API, test | 11 | 11 | Claude | `feature/lost-parcel-claims` | Xong |
| L04 Thất lạc chiều về và giao diện | API, UI, test | 8 | 7 | Claude | `feature/lost-parcel-screens` | Xong một phần |
| L05 Hoàn tiền trả trùng và trả trễ | DB, API, UI, test | 7 | 7 | Claude | `feature/duplicate-payment-refunds` | Xong |
| L06 Tất toán, backend | DB, API, test | 8 | 8 | Claude | `feature/ledger-settlements` | Xong |
| L07 Tất toán, giao diện | UI, test | 5 | 4 | Claude | `feature/settlement-screens` | Xong một phần |
| L08 Đối soát hằng đêm và lỗi nhỏ | API, UI, tài liệu, test | 6 | 6 | Claude | `feature/ledger-reconciliation-checks` | Xong |
| L09 Nghiệm thu | Test, tài liệu | 5 | 4 | Claude | `feature/ledger-acceptance` | Xong một phần |
| **Tổng** | | **70** | **67** | | | |

## Quyết định

| # | Vấn đề | Đề xuất | Kết quả chốt / ngày |
|---|---|---|---|
| S1 | Phong tỏa khi đang hoàn | Chặn 409, vẫn ghi sổ nếu tiền đã ra | Theo đề xuất (A + B) — 2026-12-23 |
| S2 | Trạng thái đơn thất lạc | `CANCELLED`, lý do `CARRIER_LOST` | Theo đề xuất (A) — 2026-12-23 |
| S3 | Hãng báo mất | Nhân viên xác nhận rồi mới hoàn | Theo đề xuất (B) — 2026-12-23 |
| S4 | Shop nhận tiền lúc nào | Ngay khi nhân viên xác nhận | Theo đề xuất (A) — 2026-12-23 |
| S5 | Mất trên đường trả về shop | Coi là lỗi hãng | Theo đề xuất (A) — 2026-12-23 |
| S6 | Khoản đòi hãng | Đúng số sàn đã ứng | Theo đề xuất (A) — 2026-12-23 |
| S7 | Trả trùng, trả trễ | VNPay tự hoàn; VietQR chờ số tài khoản | Theo đề xuất (A) — 2026-12-23 |
| S8 | Phí trong bảng kê COD | Chỉ là phí thu hộ | Theo đề xuất (A) — 2026-12-23 |
| S9 | Quyền | `PROCESS_PAYOUT`, `HANDLE_DISPUTE` | Theo đề xuất (A) — 2026-12-23 |

## Kiểm tra ban đầu

- [x] Tái hiện lỗi 1 và 2 bằng test tạm (plan mục 2.1, 2.2). Test đã xóa, sẽ viết lại ở L01.08.
- [x] Đọc code lỗi 3 và 4 (plan mục 2.3, 2.4). Chưa chạy thử.
- [ ] Đếm dữ liệu đang kẹt trên máy chủ AWS trước khi chạy V42.

## Công việc

### L00. Bổ sung luật

- [x] L00.01 Chốt S1 đến S9
- [x] L00.02 Policy lên bản 2.3
- [x] L00.03 Sửa câu nói quá
- [x] L00.04 `ENTITY.md`, `GIAI_NGHIA_ENTITY.md`
- [x] L00.05 `API_SPEC.md`, `Usecase.md`

### L01. Hoàn tiền không hỏng khi phong tỏa

- [x] L01.01 Migration `V42__escrow_vendor_entitled.sql`
- [x] L01.02 Tìm Escrow được Release
- [x] L01.03 Ghi quyền nhận tiền
- [x] L01.04 Chặn phong tỏa (S1)
- [x] L01.05 Lưới an toàn
- [x] L01.06 Phí giao lại bị bỏ qua
- [x] L01.07 Giao diện
- [x] L01.08 Test

### L02. Tự khớp lại

- [x] L02.01 Báo động
- [x] L02.02 `BankRematchService`
- [x] L02.03 `BankRematchJob` mỗi 5 phút
- [x] L02.04 Gỡ phong tỏa thì thử lại ngay
- [x] L02.05 `VnpayRefundSyncJob` mỗi 15 phút
- [x] L02.06 API và giao diện
- [x] L02.07 Test

### L03. Thất lạc chiều đi

- [x] L03.01 Migration `V43__carrier_claims.sql`
- [x] L03.02 `BE/payment/claim`
- [x] L03.03 Nhận tin thất lạc
- [x] L03.04 Máy trạng thái (S2)
- [x] L03.05 Đóng đơn
- [x] L03.06 Tiền, đơn trả trước
- [x] L03.07 Tiền, đơn COD
- [x] L03.08 Trả shop (S4)
- [x] L03.09 API Admin
- [x] L03.10 Tìm lại được hàng
- [x] L03.11 Test

### L04. Thất lạc chiều về và giao diện

- [x] L04.01 Mất trên đường trả về (S5)
- [x] L04.02 Hạn chót
- [x] L04.03 Nhắc việc
- [x] L04.04 Trang Admin "Hàng thất lạc và đòi hãng"
- [x] L04.05 Khách
- [x] L04.06 Shop
- [x] L04.07 Thông báo và email
- [~] L04.08 Giả lập và test

### L05. Hoàn tiền trả trùng và trả trễ

- [x] L05.01 Migration `V44__payment_refund_purpose.sql`
- [x] L05.02 Tạo lệnh
- [x] L05.03 Mã chuyển khoản `TRDP{id}`
- [x] L05.04 Ghi sổ khi xong
- [x] L05.05 Chọn đúng giao dịch gốc
- [x] L05.06 Giao diện
- [x] L05.07 Test

### L06. Tất toán, backend

- [x] L06.01 Migration `V45__ledger_settlements.sql`
- [x] L06.02 `SettlementPoster`
- [x] L06.03 VNPay chuyển tiền về
- [x] L06.04 Trả hãng
- [x] L06.05 Hãng đền
- [x] L06.06 API
- [x] L06.07 Sổ cái
- [x] L06.08 Test

### L07. Tất toán, giao diện

- [x] L07.01 Trang "Tất toán"
- [x] L07.02 Hộp tạo phiếu
- [x] L07.03 Chi tiết khoản đòi hãng
- [x] L07.04 `LedgerPage`
- [~] L07.05 Mock, i18n, kiểm thử

### L08. Đối soát hằng đêm và lỗi nhỏ

- [x] L08.01 Thêm phép kiểm vào `LedgerReconciliationJob`
- [x] L08.02 Bản tin gọn
- [x] L08.03 Nhãn đơn COD hủy trước khi thu tiền
- [x] L08.04 Hành trình đơn hiện "Giao hàng thành công" hai lần
- [x] L08.05 Sơ đồ lớp
- [x] L08.06 Test

### L09. Nghiệm thu

- [x] L09.01 Bất biến toàn hệ thống
- [x] L09.02 Chạy đủ bộ
- [~] L09.03 Thử trên trình duyệt
- [-] L09.04 Việc còn nợ từ plan trước
- [x] L09.05 Cập nhật tài liệu

## Ghi chú

| Ngày | Task | Nội dung |
|---|---|---|
| 2026-12-23 | L09.05 | Excel Quản Lý UseCase chỉ ghi trạng thái, không đổi nên giữ nguyên. |
| 2026-12-23 | L09.04 | Bỏ qua: cần khóa VNPay sandbox và địa chỉ IPN công khai (bản AWS). |
| 2026-12-23 | L09.03 | Đã viết 14 ca TC-LED-01…14; cần người dùng tự thao tác trên trình duyệt và điền cột Kết quả. |
| 2026-12-23 | L09.02 | Backend và web xanh; Playwright chưa chạy được vì web/.env bật PUBLIC_REAL_API mà backend không chạy — chạy lại khi có backend local. |
| 2026-12-23 | L08.05 | Thêm BankTransaction, VendorDebt, CarrierClaim, LedgerSettlement, LedgerSettlementItem vào phần UML của XMI (chưa có hình trên sơ đồ EA, mở bằng EA rồi kéo vào sơ đồ 05). |
| 2026-12-23 | L07.05 | Mock, i18n vi / en, trạng thái tải / rỗng, test web đã có; chưa tự kiểm bằng mắt 9 theme và khổ 360 px — làm ở L09.03. |
| 2026-12-23 | L06.06 | Thêm mã GNE-PAY-4097 cho phiếu tất toán sai bước (hủy phiếu đã ghi sổ). |
| 2026-12-23 | L05.01 | Bỏ cột bank_transaction_id trong thiết kế ban đầu: giao dịch VietQR trả trùng cũng là một payment_transactions nên chỉ cần source_payment_transaction_id (ENTITY đã sửa). |
| 2026-12-23 | L04.08 | Đã có script scripts/webhooks/carrier-journey.mjs, LostReturnIT, test web; chưa viết kịch bản Playwright — làm cùng L09.03 khi thử trên trình duyệt. |
| 2026-12-23 | L04.07 | Thông báo trong ứng dụng cho khách và shop; khách nhận email hủy đơn có sẵn (lý do CARRIER_LOST). Mẫu email riêng cho shop thêm ngày 2026-12-24 (`LOST_PARCEL_SHOP`, task N08.03 của plan quét toàn diện). |
| 2026-12-23 | L03.11 | Ba ví dụ mục 3 kiểm bằng LostParcelIT (đơn trả trước, COD, mất khi đang hoàn về); bài K9 / K10 trong PolicyScenariosIT để L09. |
| 2026-12-23 | L03.04 | Không mở bảng ALLOWED cho CANCELLED từ trạng thái đang giao; Order.cancelLost() tự kiểm tập trạng thái riêng nên khách / shop vẫn không hủy được đơn đang giao. |
| 2026-12-23 | L02.05 | Lệnh VNPay PENDING chưa gọi cổng lần nào (mất lượt gọi sau commit) cũng được job gọi lại, không chỉ lệnh đã gọi. |
| 2026-12-23 | L02.06 | Web dùng cờ PUBLIC_REAL_API=…,bank-transactions để nối API thật; mặc định chạy mock. |
| 2026-12-23 | L01.08 | Ca cứu dữ liệu cũ chạy nguyên văn câu UPDATE của V42 trên dữ liệu dựng lại; đếm dữ liệu kẹt trên AWS vẫn chờ (mục Kiểm tra ban đầu). |

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-22 | Lập plan và progress | |
| 2026-12-23 | L00: chốt S1–S9 theo đề xuất; policy 2.3 (9.3, 9.4, 10.6, K9–K11); ENTITY V42–V45; API_SPEC 11.19–11.22; Usecase | nhánh `docs/ledger-policy-additions` |
| 2026-12-23 | Xong L01: V42 vendor_entitled_at, chặn phong tỏa khi đang hoàn (GNE-PAY-4095), ghi sổ hoàn khi FROZEN, phí giao lại mọi trạng thái mở, nút phong tỏa khóa trên web; RefundWhileFrozenIT 7 ca | nhánh `bugfix/refund-while-frozen` |
| 2026-12-23 | Xong L02: báo động khi ghi nhận tiền lỗi, BankRematchJob 5 phút (đếm lần trong note), khớp lại khi gỡ phong tỏa, VnpayRefundSyncJob 15 phút, API + màn Giao dịch chưa khớp; BankRematchIT 6 ca | nhánh `feature/bank-transaction-rematch` |
| 2026-12-23 | Xong L03: V43 carrier_claims, hãng báo LOST mở khoản chờ xác minh, nhân viên xác nhận → đơn CANCELLED CARRIER_LOST, hoàn khách / nạp ký quỹ COD bằng khoản đòi, giải ngân shop ngay; bỏ qua → vận đơn trở lại và áp dụng trạng thái mới nhất; LostParcelIT 6 ca | nhánh `feature/lost-parcel-claims` |
| 2026-12-23 | Xong L04 (trừ email shop, Playwright): mất chiều về tính lỗi hãng, hạn chót không đóng yêu cầu, nhắc 24/48 giờ, trang Admin Hàng thất lạc và đòi hãng + badge, thông báo cho khách / shop trên đơn, script giả lập hành trình; LostReturnIT 3 ca | nhánh `feature/lost-parcel-screens` |
| 2026-12-23 | Xong L05: V44 purpose cho payment_refunds, mở lệnh hoàn ngay khi trả trùng / trả trễ (VNPay tự hoàn, VietQR chờ tài khoản rồi khớp TRDP), lệnh dữ liệu cũ chờ nhân viên bấm, hoàn đơn thật chọn đúng giao dịch đã nạp ký quỹ; DuplicatePaymentRefundIT 3 ca | nhánh `feature/duplicate-payment-refunds` |
| 2026-12-23 | Xong L06: V45 ledger_settlements + items, CARRIER_LOSS_EXPENSE, SETTLEMENT; tất toán VNPay chuyển về, trả hãng (phiếu PENDING, SePay TRST), hãng đền thiếu / đủ / dư, chấp nhận mất; bút toán tất toán order_id NULL; bộ lọc account cho sổ cái; SettlementIT 5 ca | nhánh `feature/ledger-settlements` |
| 2026-12-23 | Xong L07 (trừ kiểm tay 9 theme / 360 px): trang Tất toán với 4 ô số dư, lịch sử, hộp lập phiếu 3 loại có xem trước bút toán; chấp nhận mất trong chi tiết khoản đòi; sổ cái lọc tài khoản, nhãn SETTLEMENT / CARRIER_LOSS_EXPENSE, mã STL bấm được | nhánh `feature/settlement-screens` |
| 2026-12-23 | Xong L08: 8 phép kiểm mới trong đối soát hằng đêm, bản tin gom theo loại (tối đa 10 mã), POST /admin/ledger-reconciliation, scripts/sql/ledger-reconciliation.sql; nhãn Đã đóng, chưa thu tiền; gộp mốc giao thành công; thêm 5 lớp vào XMI; LedgerReconciliationChecksIT 6 ca | nhánh `feature/ledger-reconciliation-checks` |
| 2026-12-23 | LedgerInvariantIT, K9/K10 trong PolicyScenariosIT; mvnw clean verify 550 unit + 802 IT xanh, web npm run verify xanh (472 test); kịch bản docs/kiem-thu/kich-ban-so-cai.md; cập nhật policy, checklist UC, CLAUDE.md | nhánh `feature/ledger-acceptance` |
| 2026-12-23 | L09.02: Playwright chạy lại trên dữ liệu mock, 48 qua, 8 bỏ qua | `bugfix/enable-ledger-api-flags` |
| 2026-12-24 | L04.07: email `LOST_PARCEL_SHOP` cho shop, cả chiều đi và chiều về, mỗi kiện một thư | nhánh `feature/seller-order-dates-and-lost-mail` |
