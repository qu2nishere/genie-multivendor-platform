# PLAN SỬA SỔ CÁI: PHONG TỎA, HÀNG THẤT LẠC, TẤT TOÁN

| | |
|---|---|
| **Ngày lập** | 2026-12-22 |
| **Nguồn chuẩn** | [Policy_Voucher_Commission_Escrow_Refund.md](../../../docs/Document/kien-thuc/Policy_Voucher_Commission_Escrow_Refund.md) (bản 2.2, sẽ lên 2.3 ở L00) |
| **Theo dõi** | [progress_sua_so_cai.md](./progress_sua_so_cai.md) |
| **Plan trước** | [plan_sua_code_policy.md](../code/plan_sua_code_policy.md) |
| **Phạm vi** | CSDL, backend `server-spring`, giao diện `web`, tài liệu, test |
| **Tổng** | 70 task, 10 giai đoạn, 10 PR |
| **Trạng thái** | Chờ chốt mục 4, **chưa sửa code** |

Viết tắt đường dẫn: `BE/` = `server-spring/src/main/java/com/genie/` · `BT/` = `server-spring/src/test/java/com/genie/` · `DB/` = `server-spring/src/main/resources/db/` · `FE/` = `web/src/features/`.

## 1. Tóm tắt

| # | Lỗi | Hậu quả | Mức độ | Đã kiểm bằng | Giai đoạn |
|---|---|---|---|---|---|
| 1 | Phong tỏa Escrow giữa lúc hoàn tiền do **lỗi hãng** | Khách đã nhận tiền, shop **không bao giờ** nhận tiền hàng dù đã gỡ phong tỏa | Nghiêm trọng | Test tạm, tái hiện được | L01 |
| 2 | Phong tỏa Escrow giữa lúc hoàn tiền do **lỗi shop** | Tiền đã rời tài khoản sàn nhưng sổ chưa ghi; hệ thống không tự sửa và không báo ai | Nghiêm trọng | Test tạm, tái hiện được | L01, L02 |
| 3 | Hãng làm **mất hoặc vỡ hàng trước khi giao** | Đơn đứng yên mãi; khách không được hoàn, shop không được trả | Nghiêm trọng | Đọc code | L03, L04 |
| 4 | Bốn tài khoản sổ cái **chỉ tăng, không có bút toán tất toán** | Sổ không khớp ngân hàng thật; khách trả trùng không có lệnh hoàn | Cao | Đọc code | L05, L06, L07 |
| 5 | Đối soát hằng đêm không bắt được lỗi 1 đến 4, cùng vài lỗi nhỏ | Sai mà không ai biết | Trung bình | Đọc code | L08 |

**Phần đã soát và đúng, không sửa:** tiền vào online và COD, Release, hủy trước khi giao, trả hàng lỗi shop, lỗi hãng sau khi giao (không bị phong tỏa), giao thất bại, rút tiền. Mỗi nhóm bút toán luôn có tổng Debit = tổng Credit.

### Thứ tự làm

| Giai đoạn | Nội dung | Phụ thuộc | Migration |
|---|---|---|---|
| L00 | Bổ sung luật vào policy và ENTITY | Chốt mục 4 | |
| L01 | Hoàn tiền không còn hỏng khi phong tỏa | L00 | V42 |
| L02 | Tự khớp lại giao dịch ngân hàng và lệnh VNPay | L01 | |
| L03 | Thất lạc chiều đi: khoản đòi hãng, đóng đơn | L01 | V43 |
| L04 | Thất lạc chiều về và giao diện | L03 | |
| L05 | Hoàn tiền trả trùng, trả trễ | L00 | V44 |
| L06 | Tất toán: backend | L03, L05 | V45 |
| L07 | Tất toán: giao diện | L06 | |
| L08 | Đối soát hằng đêm và lỗi nhỏ | L01 đến L06 | |
| L09 | Nghiệm thu | Tất cả | |

L01, L02 làm trước vì đang làm sai tiền. L05 không phụ thuộc L03 nên hai người có thể làm song song.

## 2. Nguyên nhân trong code

### 2.1. Shop kẹt tiền (lỗi 1)

1. Yêu cầu hoàn đã `APPROVED`, lệnh hoàn đang chờ chuyển khoản, Escrow là `DISPUTED`.
2. Admin phong tỏa. `EscrowFacade.freeze` chỉ từ chối khi Escrow đã `RELEASED` hoặc `REFUNDED`, nên cho qua.
3. Tiền ra. `RefundWorkflow.finish` nhánh `CARRIER` ghi khoản đòi hãng, đơn thành `REFUNDED`, rồi gọi `releaseNow`. Hàm này trả `false` vì Escrow đang `FROZEN`, và kết quả bị bỏ qua.
4. Gỡ phong tỏa: Escrow về `HELD`. Nhưng `EscrowLedgerRepository.findReleasableIds` chỉ nhận đơn `COMPLETED`, còn đơn này là `REFUNDED`.

Kết quả: Escrow ở `HELD` vĩnh viễn, `ESCROW_LIABILITY` còn nguyên (171.000đ trong lần thử).

### 2.2. Tiền ra mà sổ chưa ghi (lỗi 2)

Cùng tình huống nhưng lỗi shop: `EscrowFacade.refund` ném `IllegalStateException` khi `FROZEN`, cả transaction bị rollback.

| Kênh | Sau lỗi | Cách sửa tay hiện tại |
|---|---|---|
| Chuyển khoản (SePay) | `bank_transactions` = `UNMATCHED`, ghi chú `ERROR: IllegalStateException`; lệnh hoàn vẫn `PENDING`; **không báo nhân viên** | Nhân viên tự phát hiện rồi bấm "Đã chuyển" |
| VNPay | VNPay đã hoàn, lệnh vẫn `PENDING` | Nhân viên tự bấm "Đồng bộ" |

Rủi ro lớn nhất: nhân viên thấy lệnh còn chờ và **chuyển tiền lần hai**.

### 2.3. Mất hoặc vỡ trước khi giao (lỗi 3)

`OrderLifecycleService.applyShipmentStatus` gặp `LOST` thì chỉ báo nhân viên rồi `return`. Từ đó không có đường đi tiếp:

- Khách không mở được yêu cầu trả hàng, vì cần `delivered_at`.
- Không có API nào cho nhân viên đóng đơn này.
- `CarrierStatusMapper` coi `LOST` là điểm cuối, nên hãng tìm lại được hàng thì webhook cũng bị bỏ qua.
- Chiều về: `ReturnShipments` chỉ xử lý `PICKED_UP`, `IN_TRANSIT`, `OUT_FOR_DELIVERY` và `DELIVERED`. Hàng trả bị mất thì yêu cầu đứng ở `AWAITING_RETURN_SHIPMENT`.

### 2.4. Bốn tài khoản không có đường tất toán (lỗi 4)

| Tài khoản | Tăng khi | Phải giảm khi | Hiện tại |
|---|---|---|---|
| `GATEWAY_CLEARING` | Khách trả qua VNPay | VNPay chuyển tiền về ngân hàng | Chỉ giảm khi hoàn qua VNPay hoặc ghi phí cổng |
| `SHIPPING_PAYABLE` | Ghi phí ship | Sàn trả tiền cho hãng | Chỉ có bút toán điều chỉnh |
| `CARRIER_CLAIM_RECEIVABLE` | Sàn ứng tiền thay hãng | Hãng đền, hoặc sàn chấp nhận mất | Không có |
| `CUSTOMER_REFUND_PAYABLE` | Khách trả trùng hoặc trả trễ | Hoàn lại cho khách | Không có, chỉ báo Admin làm tay |

`COD_RECEIVABLE` có trong enum nhưng chưa dùng. Giữ nguyên, vì tiền COD hiện chỉ ghi khi hãng đã nộp về.

## 3. Bút toán đích

Ví dụ chung (như bài D1, K5 của policy): hàng 500.000đ, ship 30.000đ, Commission 5% = 25.000đ, khách trả 530.000đ, shop nhận 475.000đ.

### 3.1. Thất lạc, đơn trả trước

| Bước | Debit | Credit |
|---|---|---|
| Tiền vào (đã có) | Bank 530.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Nhân viên xác nhận, Release cho shop | Escrow 500.000 | Commission Revenue 25.000 · Vendor Payable 475.000 |
| Hoàn cho khách | Carrier Claim 530.000 | Bank 530.000 |
| Hãng đền 500.000 | Bank 500.000 · **Carrier Loss 30.000** | Carrier Claim 530.000 |

Sàn: 25.000 − 30.000 = **lỗ 5.000**, đúng bài K5. Hãng không đền: 25.000 − 530.000 = **lỗ 505.000**, cũng đúng K5.

### 3.2. Thất lạc, đơn COD

Khách chưa trả nên không hoàn tiền mặt. Shop vẫn nhận đủ, sàn đòi hãng.

| Bước | Debit | Credit |
|---|---|---|
| Nhân viên xác nhận: nạp Escrow bằng khoản đòi hãng | Carrier Claim 530.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Release cho shop | Escrow 500.000 | Commission Revenue 25.000 · Vendor Payable 475.000 |
| Hãng đền 500.000 | Bank 500.000 · Carrier Loss 30.000 | Carrier Claim 530.000 |

Kết quả cuối giống đơn trả trước: lỗ 5.000.

### 3.3. Thất lạc, có Platform Voucher 50.000 và Điểm 20.000

Khách trả 460.000. Khách nhận lại 460.000đ và 20.000 Điểm, shop vẫn nhận 475.000.

| Bước | Debit | Credit |
|---|---|---|
| Tiền vào | Bank 460.000 · Marketing 70.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Hoàn cho khách | Carrier Claim 460.000 | Bank 460.000 |
| Hãng đền đúng giá trị 530.000 | Bank 530.000 | Carrier Claim 460.000 · Carrier Loss 70.000 |

Phần hãng đền dư 70.000 bù khoản voucher và Điểm sàn đã bỏ ra. Sàn còn đúng Commission 25.000. Đơn COD cùng số liệu ghi thêm Debit Marketing 70.000 lúc nạp Escrow.

### 3.4. Tất toán

| Việc | Debit | Credit |
|---|---|---|
| VNPay chuyển về 990.000 cho 1.000.000 đã thu | Bank 990.000 · Gateway Fee 10.000 | Gateway Clearing 1.000.000 |
| Trả hãng đúng số đã ghi | Shipping Payable | Bank |
| Hóa đơn hãng cao hơn số đã ghi | Shipping Payable · Marketing (phần chênh) | Bank |
| Hóa đơn hãng thấp hơn số đã ghi | Shipping Payable | Bank · Marketing (phần chênh) |
| Hãng không đền | Carrier Loss | Carrier Claim |
| Hoàn tiền trả trùng, trả trễ | Customer Refund Payable | Gateway Clearing (VNPay) hoặc Bank |

Tài khoản mới duy nhất: `CARRIER_LOSS_EXPENSE`, phần sàn chịu khi hãng đền thiếu. Hãng đền dư thì ghi Credit.

> **Bẫy:** `ShippingCostLedger.posted` cộng mọi dòng `SHIPPING_PAYABLE` theo `order_id` để biết đã ghi nợ hãng bao nhiêu. Bút toán **trả hãng** vì vậy phải để `order_id = NULL`; chi tiết theo đơn lưu ở bảng tất toán. Gắn `order_id` vào thì lần đóng Escrow sau sẽ ghi phí ship lần hai.

## 4. Quyết định cần chốt

| # | Câu hỏi | Lựa chọn | Đề xuất | Chặn |
|---|---|---|---|---|
| **S1** | Admin phong tỏa khi lệnh hoàn đang chạy? | A. Chặn, báo 409. B. Cho phong tỏa, vẫn ghi sổ khi tiền ra | **A, cộng B làm lưới an toàn.** Lúc này Escrow đã `DISPUTED`, shop không rút được, nên phong tỏa không bảo vệ thêm gì. Tiền đã ra thì luôn phải ghi được sổ | L01 |
| **S2** | Đơn thất lạc mang trạng thái nào? | A. `CANCELLED` với `cancel_reason = CARRIER_LOST`. B. Thêm trạng thái mới | **A:** dùng lại luồng hoàn Điểm, voucher và màn hình đơn hủy; không thêm enum. Bên hủy là hệ thống, không tính vào tỷ lệ hủy của shop | L03 |
| **S3** | Hãng báo mất thì tự hoàn hay chờ người? | A. Tự động. B. Nhân viên xác nhận | **B:** hãng có thể báo nhầm hoặc tìm lại được hàng, mà tiền ra rồi khó đòi. Nhắc nhân viên sau 24 và 48 giờ | L03 |
| **S4** | Shop nhận tiền lúc nào? | A. Ngay khi nhân viên xác nhận. B. Chờ hãng đền. C. Chờ 7 ngày | **A:** shop không có lỗi, khách không thể trả hàng nữa nên không cần chờ | L03 |
| **S5** | Khách trả hàng, hãng làm mất trên đường về shop? | A. Coi là lỗi hãng: khách nhận đủ, shop giữ tiền hàng, sàn đòi hãng. B. Theo lỗi ban đầu, shop mất cả hàng lẫn tiền | **A:** đáng lẽ shop nhận lại hàng, hãng làm mất thì hãng đền. Không thu phí ship của shop | L04 |
| **S6** | Khoản đòi hãng ghi bao nhiêu? | A. Đúng số sàn ứng, chênh lệch xử lý khi hãng đền. B. Toàn bộ giá trị hàng | **A:** không ghi nhận khoản thu chưa chắc có. Màn hình vẫn gợi ý mức nên đòi = tiền hàng + ship | L03, L06 |
| **S7** | Hoàn khoản trả trùng, trả trễ thế nào? | A. VNPay tự gọi API hoàn; VietQR chờ khách cho số tài khoản rồi nhân viên chuyển. B. Làm tay hết | **A.** Lệnh cũ từ trước khi nâng cấp thì để nhân viên bấm, không tự chạy, vì có thể đã hoàn tay ngoài hệ thống | L05 |
| **S8** | Phí trong bảng kê COD là gì? | A. Chỉ là phí thu hộ. B. Gồm cả cước ship hãng khấu trừ | **A, giữ code hiện tại** (ghi `GATEWAY_FEE_EXPENSE`). Nếu hợp đồng thật khấu trừ cước thì phải tách cột, không thì cước bị ghi hai lần | L06 |
| **S9** | Ai được tất toán? | A. Quyền `PROCESS_PAYOUT` có sẵn. B. Thêm quyền mới | **A:** giữ 13 quyền. Xác nhận thất lạc dùng `HANDLE_DISPUTE` | L03, L06 |

## 5. Nguyên tắc

1. **Tiền đã ra thì sổ phải ghi được.** Không trạng thái nghiệp vụ nào được phép làm mất bút toán của khoản tiền đã chuyển.
2. Sửa policy và `ENTITY.md` trước, rồi migration, code và `PolicyScenariosIT` trong cùng PR.
3. Chỉ thêm, không đổi tên bảng, cột, enum (NFR-12). Migration từ `V42`, mỗi PR một file, không sửa file đã merge; lấy số trống kế tiếp lúc làm.
4. Sổ cái chỉ ghi thêm. Sai thì ghi bút toán đảo, không `UPDATE`. Mọi bút toán qua `LedgerPoster`, mọi thay đổi ví qua `WalletPoster`.
5. Khóa theo thứ tự **đơn → Escrow → lệnh hoàn → ví** để tránh khóa chéo.
6. Mọi thao tác tiền chạy lại được mà không ghi hai lần; API tiền có `Idempotency-Key`.
7. Không gọi cổng hoặc hãng thật trong test. `CARRIER_MODE=stub` giữ nguyên.
8. Mã lỗi mới thêm ở cả `ErrorCode.java`, `web/src/shared/api/error-codes.ts`, `vi.json`, `en.json`. Hành động nhật ký mới phải sửa `ck_system_logs_action_type`.
9. Module `support` điều phối; `payment` giữ sổ; `order` giữ trạng thái đơn. Gọi nhau qua Facade và sự kiện.

## 6. Công việc

### L00. Bổ sung luật

Nhánh `docs/ledger-policy-additions` · PR `docs(payment): add lost parcel and settlement rules`

- **L00.01 Chốt S1 đến S9**, ghi kết quả vào progress.
- **L00.02 Policy lên bản 2.3:** mục 9 thêm tất toán (3.4) và tài khoản Carrier Loss; mục 10.3 tách "mất trước khi giao", "vỡ khi khách nhận", "mất trên đường trả về"; thêm luật phong tỏa khi đang hoàn. Thêm vào mục 13, 16 các bài: K9 thất lạc COD, K10 thất lạc có voucher và Điểm, K11 mất chiều về.
- **L00.03 Sửa câu nói quá:** đầu policy ghi "Mọi luật ở đây hệ thống đã làm". Đánh dấu **[Chưa làm]** cho dòng "Hãng làm mất hoặc vỡ" và phần tất toán; bỏ dấu khi từng giai đoạn xong.
- **L00.04 `ENTITY.md`, `GIAI_NGHIA_ENTITY.md`:** các bảng và cột ở V42 đến V45, tài khoản mới, máy trạng thái đơn.
- **L00.05 `API_SPEC.md`, `Usecase.md`:** API ở L03, L05, L06; luồng phụ của UC-LOG-03, UC-SUP-04, UC-PAY-06, UC-PAY-07, UC-ADM-06.

**Xong khi:** ba bài mới có lời giải và bút toán cân; link nội bộ không hỏng.

### L01. Hoàn tiền không hỏng khi phong tỏa

Nhánh `bugfix/refund-while-frozen` · PR `fix(payment): keep ledger and shop payout correct when escrow is frozen`

- **L01.01 Migration `V42__escrow_vendor_entitled.sql`:** thêm `escrow_ledgers.vendor_entitled_at TIMESTAMPTZ NULL` = thời điểm shop được quyền nhận phần còn lại dù đơn không `COMPLETED`. Điền cho dữ liệu đã kẹt: Escrow còn mở, đơn `REFUNDED`, có yêu cầu lỗi hãng đã `REFUNDED`. Job tự Release sau đó, không cần `UPDATE` ví bằng tay.
- **L01.02 Tìm Escrow được Release:** `EscrowLedgerRepository.findReleasableIds` và chỗ kiểm lại trước khi Release nhận thêm điều kiện `vendor_entitled_at IS NOT NULL`. Vẫn bắt buộc `HELD`, nên Escrow đang phong tỏa không bị trả.
- **L01.03 Ghi quyền nhận tiền:** `EscrowFacade.releaseNow` với lý do `CARRIER_FAULT`, `RETURN_CLOSED` đặt `vendor_entitled_at` trước khi thử Release. Không Release được vì `FROZEN` thì để job làm sau khi gỡ.
- **L01.04 Chặn phong tỏa (S1):** `EscrowFacade.freeze` khóa Escrow rồi kiểm lệnh hoàn của đơn. Có lệnh `PENDING`, hoặc lệnh VNPay `FAILED` chưa chắc tiền đã ra hay chưa → `409` mã mới `GNE-PAY-4095`. `RefundPaymentFacade.open` chạy sau khi khóa cùng dòng Escrow, để hai thao tác không lọt qua nhau.
- **L01.05 Lưới an toàn:** `EscrowFacade.refund` khi `FROZEN` vẫn ghi sổ. Hoàn hết thì Escrow đóng `REFUNDED`; hoàn một phần thì giảm số tiền, giữ `FROZEN`, trạng thái nhớ trước phong tỏa thành `HELD`. Ghi nhật ký và báo nhân viên. `startRefund` vẫn không mở lệnh **mới** khi đang phong tỏa.
- **L01.06 Phí giao lại bị bỏ qua:** `EscrowFacade.chargeShopShipping` hiện lặng lẽ không làm gì khi `FROZEN` hoặc `DISPUTED`. Cho ghi ở mọi trạng thái còn mở; đã đóng thì báo nhân viên.
- **L01.07 Giao diện:** `FE/admin-disputes` khóa nút phong tỏa khi đang hoàn, hiện lý do; thêm mã lỗi ở vi, en; mock cùng luật.
- **L01.08 Test** ở `EscrowFreezeIT`, `ManualRefundTransferIT`, `VnpayRefundIT`: phong tỏa khi lệnh đang chạy → 409; ép `FROZEN` bằng SQL rồi cho tiền ra, đủ 4 tổ hợp lỗi shop / lỗi hãng × toàn phần / một phần; gỡ phong tỏa rồi chạy job → shop nhận đúng một lần; dữ liệu kẹt cũ được V42 cứu; phong tỏa và mở lệnh hoàn chạy cùng lúc.

**Xong khi:** hai kịch bản mục 2.1 và 2.2 chạy lại cho Escrow về 0, sổ khớp số tiền đã ra.

### L02. Tự khớp lại

Nhánh `feature/bank-transaction-rematch` · PR `feat(payment): retry failed bank matches and sync pending refunds`

- **L02.01 Báo động:** nhánh lỗi trong `SepayWebhookService.receive` gọi cảnh báo nhân viên như nhánh không khớp. Nêu mã giao dịch, số tiền và dặn **không chuyển lại**.
- **L02.02 `BankRematchService`:** chạy lại `route` cho một giao dịch `UNMATCHED`, có khóa dòng; đã `MATCHED` thì trả nguyên trạng.
- **L02.03 `BankRematchJob` mỗi 5 phút:** chỉ thử giao dịch có ghi chú `ERROR:`, tối đa 5 lần trong 24 giờ. Lưu số lần trong ghi chú để không cần thêm cột. Lệch số tiền hoặc sai mã thì không tự thử, chờ người.
- **L02.04 Gỡ phong tỏa thì thử lại ngay:** `EscrowFreezeService.unfreeze` phát sự kiện, sau commit khớp lại giao dịch mang mã `TRRF` của đơn.
- **L02.05 `VnpayRefundSyncJob` mỗi 15 phút:** lệnh VNPay `PENDING` đã gọi cổng quá 10 phút → hỏi `querydr` rồi ghi nhận qua `sync` có sẵn. Hiện không có job nào làm việc này.
- **L02.06 API và giao diện:** `GET /admin/bank-transactions?status=UNMATCHED`, `POST /admin/bank-transactions/{id}/rematch` 🔁 (quyền `PROCESS_PAYOUT`). Trang mới trong nhóm Tài chính: danh sách chưa khớp, lý do bằng tiếng Việt, nút "Khớp lại".
- **L02.07 Test:** lỗi tạm rồi khớp lại; hai luồng cùng khớp chỉ ghi một lần; lệch tiền không bị tự khớp; VNPay đã hoàn mà lần ghi đầu lỗi → job ghi đúng một lần.

**Xong khi:** không còn khoản tiền ra nào nằm yên mà không có cảnh báo.

### L03. Thất lạc chiều đi

Nhánh `feature/lost-parcel-claims` · PR `feat(support): refund buyers and pay shops for lost parcels`

- **L03.01 Migration `V43__carrier_claims.sql`:** bảng `carrier_claims`:

  | Cột | Ý nghĩa |
  |---|---|
  | `order_id`, `shipment_id`, `refund_request_id` | Nguồn; `shipment_id` duy nhất khi loại là thất lạc |
  | `carrier_type` | Đòi hãng nào |
  | `kind` | `LOST_OUTBOUND`, `LOST_RETURN`, `DELIVERED_DAMAGED` (lỗi hãng sau khi giao, luồng đã có) |
  | `status` | `PENDING_REVIEW` → `OPEN` → `SETTLED` hoặc `WRITTEN_OFF`; hoặc `DISMISSED` |
  | `advanced_amount`, `suggested_amount`, `compensated_amount` | Sàn đã ứng, mức nên đòi, hãng đã đền |
  | `reviewed_by`, `reviewed_at`, `note`, `version` | Ai xác nhận, khi nào |

  Điền khoản `OPEN` cho các bút toán `CARRIER_CLAIM_RECEIVABLE` cũ. Thêm hành động nhật ký `PARCEL_LOST_CONFIRMED`, `PARCEL_LOST_DISMISSED`.
- **L03.02 `BE/payment/claim`:** entity, repository, `CarrierClaimFacade` (mở, xác nhận, bỏ qua, cộng số đã ứng). `EscrowFacade.advanceCarrierClaim` ghi kèm khoản đòi, để mỗi đồng `CARRIER_CLAIM_RECEIVABLE` đều có chứng từ.
- **L03.03 Nhận tin thất lạc:** listener trong `support` nghe `ShipmentStatusChangedEvent` trạng thái `LOST` chiều đi, mở khoản `PENDING_REVIEW` (webhook gửi lại không tạo hai), báo khách và shop "đang xác minh". Thay chỗ `return` trống ở `OrderLifecycleService`.
- **L03.04 Máy trạng thái (S2):** `Order.ALLOWED` cho `READY_FOR_PICKUP`, `DELIVERING`, `DELIVERY_FAILED`, `RETURNING` → `CANCELLED`. Chỉ hàm mới `cancelLost()` dùng đường này; khách và shop vẫn không hủy được đơn đang giao.
- **L03.05 Đóng đơn:** `OrderLifecycleService.closeLost`: `cancelled_by = SYSTEM`, lý do `CARRIER_LOST`. Trả Điểm và lượt voucher theo policy 10.4. **Không** trả tồn kho. Không để listener hủy đơn coi đây là đơn COD chưa thu và đóng Escrow.
- **L03.06 Tiền, đơn trả trước:** thêm `CancellationRefunds.Cause.CARRIER_LOST`. `RefundWorkflow.finish` xét nguyên nhân này **trước** `isSystemGenerated`, đi nhánh đòi hãng, không gọi `escrow.refund`. Điểm chỉ được trả ở một nơi (L03.05).
- **L03.07 Tiền, đơn COD:** `EscrowFacade.fundByCarrierClaim` ghi nhóm bút toán ở 3.2, Escrow `PENDING_FUNDING` → `HELD`. Đối soát COD về sau gặp đơn này thì từ chối dòng đó và báo, không nạp hai lần.
- **L03.08 Trả shop (S4):** đặt `vendor_entitled_at` và Release ngay khi xác nhận. Đang phong tỏa thì chờ gỡ, nhờ L01. Phí ship của vận đơn mất vẫn tính một lượt, vì đã nằm trong tiền đòi hãng.
- **L03.09 API Admin** (quyền `HANDLE_DISPUTE`): `GET /admin/carrier-claims`, `POST /admin/carrier-claims/{id}/confirm` 🔁, `POST /admin/carrier-claims/{id}/dismiss` 🔁. `LostParcelService` trong `support` điều phối, một transaction, khóa theo mục 5.
- **L03.10 Tìm lại được hàng:** bỏ qua khoản đòi → vận đơn về trạng thái trước khi `LOST`, webhook sau chạy tiếp. Hãng báo `delivered` trong lúc chờ xác minh thì báo nhân viên, không tự đóng.
- **L03.11 Test:** ba ví dụ mục 3 trong `PolicyScenariosIT`; mất khi đang giao, giao lại, đang hoàn về; xác nhận hai lần; webhook lặp; Escrow phong tỏa; bỏ qua rồi giao thành công; khách hủy đúng lúc nhân viên xác nhận.

**Xong khi:** đơn mất trả trước và COD đều kết thúc: khách đủ tiền, shop 475.000đ, Escrow về 0, khoản đòi hãng 530.000đ.

### L04. Thất lạc chiều về và giao diện

Nhánh `feature/lost-parcel-screens` · PR `feat(admin-ui): review lost parcels and show them to buyers and shops`

- **L04.01 Mất trên đường trả về (S5):** `ReturnShipments.onShipmentStatusChanged` nhận `LOST` → khoản `LOST_RETURN` chờ xác nhận. Xác nhận thì bên chịu lỗi thành `CARRIER`, hoàn khách phần món trả, shop giữ tiền hàng và không trả phí ship, không nhập kho.
- **L04.02 Hạn chót:** kiểm `RefundDeadlineJob` không đóng yêu cầu vì "khách không gửi hàng" khi vận đơn về đang `LOST`, kể cả khi lỡ webhook lấy hàng.
- **L04.03 Nhắc việc:** khoản `PENDING_REVIEW` quá 24 và 48 giờ thì nhắc nhân viên; mỗi mốc một lần.
- **L04.04 Trang Admin "Hàng thất lạc và đòi hãng"** trong nhóm Tranh chấp: lọc, chi tiết hành trình, xem trước số tiền khách, shop và sàn, nút xác nhận hoặc bỏ qua có hộp hỏi lại. Badge số việc chờ.
- **L04.05 Khách:** `FE/orders` hiện "Đơn vị vận chuyển báo thất lạc, đang xác minh", sau đó "Đã hủy do thất lạc" kèm số tiền và Điểm được hoàn. Đơn COD ghi "Bạn không bị thu tiền".
- **L04.06 Shop:** `FE/seller-orders`, `FE/seller-wallet` hiện lý do và số tiền vẫn được nhận.
- **L04.07 Thông báo và email** cho khách, shop khi có kết quả, qua `TransactionalMailer`; đủ vi, en.
- **L04.08 Giả lập và test:** repo chưa có công cụ giả lập hành trình, thêm script gọi webhook hãng bằng secret máy dev; IT cho `LOST_RETURN`; mock và test web; Playwright một luồng.

**Xong khi:** thao tác được trọn luồng trên trình duyệt mà không cần chạy SQL.

### L05. Hoàn tiền trả trùng và trả trễ

Nhánh `feature/duplicate-payment-refunds` · PR `feat(payment): open refund orders for duplicate and late payments`

- **L05.01 Migration `V44__payment_refund_purpose.sql`:** `payment_refunds.refund_request_id` cho phép `NULL`; thêm `purpose` (`REFUND_REQUEST`, `DUPLICATE_PAYMENT`, `LATE_PAYMENT`), cột tài khoản nhận tiền mã hóa và bản che số. CHECK: chỉ `REFUND_REQUEST` có `refund_request_id`. Mỗi giao dịch trùng có tối đa một lệnh. Tạo lệnh chờ xử lý tay cho các khoản `CUSTOMER_REFUND_PAYABLE` cũ (S7).
- **L05.02 Tạo lệnh:** `PaymentSuccessHandler.owe` mở lệnh hoàn trong cùng transaction. VNPay thì gọi cổng sau commit; VietQR thì chờ số tài khoản.
- **L05.03 Mã chuyển khoản `TRDP{id}`:** thêm vào `ContentCodeParser`, xét trước `TR`. Matcher riêng, vì `TRRF{id}` đang là mã của yêu cầu hoàn.
- **L05.04 Ghi sổ khi xong:** Debit Customer Refund Payable, Credit theo kênh tiền ra thật. Không phát `PaymentRefundSucceededEvent`, vì sự kiện đó đòi có yêu cầu hoàn.
- **L05.05 Chọn đúng giao dịch gốc:** `RefundPaymentFacade.paidTransaction` lấy giao dịch đã trả **đầu tiên** của phiên. Phiên có trả trùng thì phải lấy giao dịch đã nạp Escrow, không lấy giao dịch trùng. Viết test chứng minh trước khi sửa.
- **L05.06 Giao diện:** khách nhập tài khoản nhận tiền từ thông báo (chỉ chủ giao dịch, số được mã hóa và che); Admin thấy lệnh này ở trang Hoàn tiền với nhãn "Trả trùng" hoặc "Trả trễ".
- **L05.07 Test:** VNPay và VietQR trả trùng, trả trễ; webhook lặp; chuyển sai số tiền; hoàn đơn thật trong phiên có trả trùng; người khác nhập tài khoản → 404.

**Xong khi:** `CUSTOMER_REFUND_PAYABLE` về 0 sau khi hoàn.

### L06. Tất toán, backend

Nhánh `feature/ledger-settlements` · PR `feat(payment): settle gateway, carrier and claim balances`

- **L06.01 Migration `V45__ledger_settlements.sql`:** bảng `ledger_settlements` (mã, loại `GATEWAY_PAYOUT` / `CARRIER_PAYMENT` / `CARRIER_COMPENSATION`, đối tác, số tất toán, số tiền ngân hàng, chênh lệch, lý do, mã giao dịch ngân hàng duy nhất, trạng thái, người lập) và `ledger_settlement_items` (đơn hoặc khoản đòi, số tiền). Thêm `event_type` `SETTLEMENT`; `matched_type` `SETTLEMENT`, `CUSTOMER_REFUND`; hành động nhật ký.
- **L06.02 `SettlementPoster`:** ghi bút toán mục 3.4 qua `LedgerPoster`, `order_id = NULL`. Chặn tất toán nhiều hơn số dư đang có.
- **L06.03 VNPay chuyển tiền về:** nhân viên chọn giao dịch `IN` chưa khớp, nhập số gộp; phần chênh là phí. Nếu phí cổng đã ghi lúc thanh toán thì số gộp phải là số sau phí đó, để không tính phí hai lần.
- **L06.04 Trả hãng:** liệt kê đơn theo hãng (`orders.shipping_carrier`) với số còn nợ = tổng `SHIPPING_PAYABLE` của đơn trừ phần đã tất toán. Chỉ đơn đã đóng Escrow, vì phí khi đó mới chốt. Lập phiếu `PENDING`, chuyển khoản nội dung `TRST{id}`, SePay báo tiền ra thì ghi sổ; phiếu chưa chuyển thì hủy được.
- **L06.05 Hãng đền:** gắn giao dịch `IN` với một hoặc nhiều khoản `OPEN`, chia số tiền từng khoản. Đền thiếu bắt buộc chọn "chờ thêm" hoặc "chấp nhận", chọn chấp nhận mới ghi Carrier Loss. Không đền: `POST /admin/carrier-claims/{id}/write-off` 🔁, bắt buộc lý do.
- **L06.06 API** (`PROCESS_PAYOUT`): `GET /admin/settlements/balances`, danh sách, tạo 🔁, hủy, chi tiết. Xem dùng `VIEW_FINANCE`.
- **L06.07 Sổ cái:** bộ lọc và xuất CSV nhận loại sự kiện và tài khoản mới.
- **L06.08 Test:** từng bút toán mục 3.4; hai người cùng tất toán một giao dịch; tất toán quá số dư; SePay lặp; **trả hãng xong đơn có thêm phí thì chỉ nợ phần thêm**; đền thiếu, đủ, dư.

**Xong khi:** làm đủ một vòng cho mỗi loại thì tài khoản tương ứng về 0.

### L07. Tất toán, giao diện

Nhánh `feature/settlement-screens` · PR `feat(admin-ui): add settlement screens`

- **L07.01 Trang "Tất toán"** trong nhóm Tài chính (`web/src/app/admin/nav.ts`, `routes.tsx`): bốn ô số dư cần xử lý và lịch sử phiếu.
- **L07.02 Hộp tạo phiếu** cho ba loại: chọn giao dịch ngân hàng, xem trước bút toán, cảnh báo chênh lệch.
- **L07.03 Chi tiết khoản đòi hãng** (trang L04.04): ghi nhận đền, chấp nhận mất.
- **L07.04 `LedgerPage`:** nhãn tiếng Việt cho tài khoản và sự kiện mới; bấm mã tham chiếu mở chứng từ.
- **L07.05 Mock, i18n, kiểm thử:** vi và en; đủ trạng thái tải, rỗng, lỗi; 9 theme; khổ 360 px; test web.

**Xong khi:** nhân viên tài chính tất toán được cả bốn khoản trên trình duyệt.

### L08. Đối soát hằng đêm và lỗi nhỏ

Nhánh `feature/ledger-reconciliation-checks` · PR `feat(payment): extend nightly ledger reconciliation`

- **L08.01 Thêm phép kiểm vào `LedgerReconciliationJob`:**

  | Phép kiểm | Bắt được |
  |---|---|
  | Tổng `VENDOR_PAYABLE` theo shop = số dư ví | Ví và sổ lệch |
  | Escrow đã đóng nhưng `ESCROW_LIABILITY` của đơn ≠ 0 | Hoàn hoặc Release thiếu bút toán |
  | Escrow `HELD`, đơn đã kết thúc quá 1 ngày sau hạn Release | Lỗi 1 |
  | Tiền ra có mã sàn mà `UNMATCHED` quá 1 giờ | Lỗi 2 |
  | Lệnh hoàn `PENDING` quá 3 ngày | Khách chờ tiền |
  | Vận đơn `LOST` không có khoản đòi hãng | Lỗi 3 |
  | Tổng khoản đòi đang mở = số dư `CARRIER_CLAIM_RECEIVABLE` | Chứng từ thiếu |
  | Tổng lệnh trả trùng, trả trễ đang chờ = số dư `CUSTOMER_REFUND_PAYABLE` | Như trên |

  Ví có `balance` lúc lập lệnh rút không đổi, chỉ trừ khi `COMPLETED`, nên so với `VENDOR_PAYABLE` được ngay.
- **L08.02 Bản tin gọn:** một cảnh báo gom theo loại, kèm số lượng và tối đa 10 mã; chạy tay được từ API Admin. Câu SQL tương ứng thêm vào `scripts/sql/`.
- **L08.03 Nhãn đơn COD hủy trước khi thu tiền:** Escrow ghi `REFUNDED` dù không hoàn gì. Giữ giá trị trong CSDL, đổi nhãn hiển thị thành "Đã đóng, chưa thu tiền".
- **L08.04 Hành trình đơn hiện "Giao hàng thành công" hai lần:** tìm nguồn trùng (sự kiện của hãng và mốc của đơn) rồi gộp khi hiển thị, không xóa lịch sử.
- **L08.05 Sơ đồ lớp:** vẽ các bảng còn thiếu trong file XMI, gồm bảng mới của plan này.
- **L08.06 Test:** mỗi phép kiểm một ca sai cố ý và một ca sạch.

**Xong khi:** gây lại lỗi 1 đến 3 bằng SQL thì đêm đó có cảnh báo đúng loại.

### L09. Nghiệm thu

Nhánh `feature/ledger-acceptance` · PR `test(payment): add ledger settlement acceptance checks`

- **L09.01 Bất biến toàn hệ thống:** `LedgerInvariantIT` chạy một chuỗi đơn trộn mọi kết cục (giao, hủy, trả, mất, trả trùng), tất toán hết, rồi kiểm mọi tài khoản trung gian về 0 và tiền ngân hàng khớp tay.
- **L09.02 Chạy đủ bộ:** backend `./mvnw clean verify`, web `npm run verify`, Playwright.
- **L09.03 Thử trên trình duyệt** với ba vai khách, shop, Admin; ghi `docs/kiem-thu/kich-ban-so-cai.md`.
- **L09.04 Việc còn nợ từ plan trước:** VNPay sandbox thật (P10.03) và chuyển khoản VietQR 1.000đ. Cần khóa sandbox và địa chỉ nhận IPN công khai; bản triển khai trên AWS có thể dùng làm địa chỉ này.
- **L09.05 Cập nhật tài liệu:** bỏ **[Chưa làm]** trong policy, `CHECKLIST_TIEN_DO_UC.md`, file Excel, `CLAUDE.md` (migration kế tiếp, bẫy `order_id = NULL`).

**Xong khi:** mọi bài K1 đến K11 đạt và job đối soát không báo lỗi trên dữ liệu thử.

## 7. Rủi ro

| Rủi ro | Cách giảm |
|---|---|
| Trả shop hoặc hoàn khách hai lần khi cứu dữ liệu cũ | V42 chỉ đánh dấu, job Release có khóa và chỉ nhận `HELD`; đếm số dòng trước khi chạy trên AWS |
| Lệnh trả trùng cũ đã được hoàn tay ngoài hệ thống | Migration chỉ tạo lệnh chờ người xử lý, không tự gọi cổng |
| Đường `CANCELLED` mới bị dùng để hủy đơn đang giao | Chỉ `cancelLost()` đi được; test khách và shop vẫn bị từ chối |
| Listener hủy đơn đóng nhầm Escrow hoặc trả kho đơn thất lạc | L03.05 xét lý do `CARRIER_LOST`; test số tồn không đổi |
| Tất toán làm hỏng phép tính phí ship | `order_id = NULL` và test ở L06.08 |
| Thông đồng báo mất hàng để rút tiền sàn | Người xác nhận, nhật ký đầy đủ, tách quyền xác nhận và quyền tất toán |
| Plan nối tiếp 11 nhánh policy chưa vào `develop` | Merge chuỗi đó trước; nếu chưa, tách nhánh từ `docs/policy-spec-alignment` |

## 8. Ngoài phạm vi

- Hoàn tiền sau khi đã Release, ví âm: vẫn là phần mở rộng.
- Tự lấy bảng kê từ VNPay hoặc hãng qua API: nhân viên nhập tay.
- Khấu trừ tiền đền vào cước nợ hãng: bản này tất toán hai khoản riêng.
- Báo cáo thuế, xuất hóa đơn.
