# POLICY VOUCHER, FREESHIP, COMMISSION, ESCROW & REFUND

**Phiên bản:** 2.6 · **Ngày:** 2026-12-25 · **Thay thế:** bản 2.5 (không đổi luật tính tiền; thêm mục 10.7: shop trễ bàn giao 7 ngày thì đơn tự hủy, khách nhận lại 100%)
**Đọc kèm:** [Policy_Thanh_Toan_Toi_Thieu.md](Policy_Thanh_Toan_Toi_Thieu.md)

Tài liệu chốt cách tính tiền từ lúc khách đặt hàng tới lúc shop nhận tiền hoặc khách được hoàn. Luật hệ thống đã làm có dấu ✅ ở mục 14. Luật chưa có trong code thì đánh dấu **[Chưa làm]** ngay tại chỗ, và bỏ dấu khi làm xong. Từ 2026-12-23 ([plan sửa sổ cái](../../../plan/2026-12-22/so-cai/plan_sua_so_cai.md) xong) tài liệu không còn luật nào chưa làm.

## Mục lục

- **Phần A. Luật tính tiền:** [1. Tóm tắt](#1-tóm-tắt) · [2. Thuật ngữ](#2-thuật-ngữ) · [3. Ai chịu tiền](#3-ai-chịu-tiền) · [4. Voucher (mã giảm giá)](#4-voucher-mã-giảm-giá) · [5. Shipping Fee (phí ship) và Freeship](#5-shipping-fee-phí-ship-và-freeship) · [6. Điểm và Grand Total (tổng khách trả)](#6-điểm-và-grand-total-tổng-khách-trả) · [7. Commission (hoa hồng) và Net Amount (tiền shop nhận)](#7-commission-hoa-hồng-và-net-amount-tiền-shop-nhận) · [8. Làm tròn](#8-làm-tròn)
- **Phần B. Dòng tiền và Refund:** [9. Money Flow (dòng tiền)](#9-money-flow-dòng-tiền) · [10. Refund Flow (luồng hoàn tiền) theo ngày](#10-refund-flow-luồng-hoàn-tiền-theo-ngày) · [11. Cách tính Refund (tiền hoàn)](#11-cách-tính-refund-tiền-hoàn) · [12. Refund mẫu từng bước](#12-refund-mẫu-từng-bước)
- **Phần C. Kiểm thử:** [13. Đề bài](#13-đề-bài) · [14. Tình trạng làm vào hệ thống](#14-tình-trạng-làm-vào-hệ-thống) · [15. Checklist QA](#15-checklist-qa) · [16. Lời giải](#16-lời-giải)

---

# PHẦN A. LUẬT TÍNH TIỀN

## 1. Tóm tắt

Tính **từ trong ra ngoài: shop trước, sàn sau**.

| Bước | Việc | Tính trên số nào |
|---|---|---|
| 1 | Shop có tự miễn ship không | Subtotal của shop, **trước** mọi voucher |
| 2 | Shop Voucher | Tiền các Eligible Item của shop |
| 3 | Platform Voucher | Tiền các Eligible Item **sau bước 2** |
| 4 | Freeship Voucher | Điều kiện: tiền Eligible Item **sau bước 3**. Giảm trên phí ship còn lại |
| 5 | Điểm | Tối đa 50% tiền hàng sau bước 3 |
| 6 | Grand Total | Dưới 5.000đ thì khóa VNPay |

## 2. Thuật ngữ

Tên riêng giữ tiếng Anh, trùng với tên trong code. Tiếng Việt trong ngoặc chỉ để giải thích.

**Đơn hàng và giảm giá**

| Thuật ngữ | Nghĩa |
|---|---|
| **Checkout Session** (phiên đặt hàng) | Một lần khách bấm đặt hàng, có thể gồm nhiều shop, chỉ thanh toán một lần |
| **Sub-order** (đơn con) | Phần của một shop trong Checkout Session. Escrow, giao hàng, Refund tính theo Sub-order |
| **Subtotal** (tiền gốc) | Giá bán × số lượng, trước giảm giá |
| **Shop Voucher** (voucher của shop) | Mã giảm tiền hàng do shop tạo, shop chịu tiền |
| **Platform Voucher** (voucher của sàn) | Mã giảm tiền hàng do sàn tạo, sàn chịu tiền |
| **Freeship Voucher** (voucher freeship của sàn) | Mã giảm phí ship. Chỉ sàn được tạo |
| **Freeship Threshold** (ngưỡng miễn ship của shop) | Shop tự miễn ship khi đơn đủ tiền, không cần mã |
| **Seller-paid Shipping** (người bán trả ship) | Shop tự miễn ship cho từng sản phẩm, không cần mã |
| **Eligible Item** (món hợp lệ) | Món nằm trong phạm vi của voucher và không bị loại trừ |
| **Min Order Value** (đơn tối thiểu) | Số tiền Eligible Item phải đạt để dùng được mã |
| **Max Discount** (mức giảm tối đa) | Trần số tiền mà mã được giảm |
| **Grand Total** (tổng khách trả) | Số tiền cuối cùng khách thanh toán, gồm ship |

**Tiền của shop và sàn**

| Thuật ngữ | Nghĩa |
|---|---|
| **Gross Amount** (tiền hàng của shop) | Subtotal − Shop Voucher. Là số nằm trong Escrow |
| **Commission** (hoa hồng) | Phần sàn thu trên Gross Amount |
| **Net Amount** (tiền shop thực nhận) | Gross Amount − Commission − ship shop chịu |
| **Escrow** (ký quỹ) | Tiền sàn giữ tới khi đơn hoàn tất |
| **Release** (giải ngân) | Chuyển tiền từ Escrow vào Vendor Wallet |
| **Vendor Wallet** (ví shop) | Số dư shop được rút |
| **Payout** (rút tiền) | Chuyển tiền từ Vendor Wallet về ngân hàng của shop |
| **Reconciliation** (đối soát) | Khớp tiền hãng nộp về với các đơn COD |

**Refund và sổ sách**

| Thuật ngữ | Nghĩa |
|---|---|
| **Refund** (hoàn tiền) | Trả lại tiền và Điểm cho khách |
| **Partial Refund** (hoàn một phần) | Chỉ trả một số món hoặc một phần số lượng |
| **Outbound Fee** (ship chiều đi) | Phí hãng thu để giao hàng tới khách |
| **Return Fee** (ship chiều về) | Phí hãng thu để đưa hàng về shop |
| **Ledger** (sổ cái) | Sổ ghi mọi khoản tiền, chỉ ghi thêm, không sửa |
| **Ledger Entry** (bút toán) | Một lần ghi sổ, luôn có tổng Debit = tổng Credit |
| **Debit / Credit** (ghi nợ / ghi có) | Hai vế của một Ledger Entry |
| **Marketing Expense** (chi phí khuyến mãi) | Tiền sàn bỏ ra cho Platform Voucher, Freeship Voucher và Điểm |
| **Commission Revenue** (doanh thu hoa hồng) | Commission đã ghi nhận sau Release |
| **Shipping Payable** (phải trả hãng) | Tiền ship sàn còn nợ hãng vận chuyển |
| **Vendor Payable** (phải trả shop) | Tiền sàn còn nợ shop |
| **Vendor Receivable** (phải thu shop) | Tiền shop còn nợ sàn |
| **Gateway Clearing** (tiền ở cổng) | Tiền khách trả qua VNPay, cổng chưa chuyển về ngân hàng của sàn |
| **Carrier Claim Receivable** (khoản đòi hãng) | Tiền sàn đã ứng thay hãng vận chuyển, chờ hãng đền |
| **Carrier Loss** (lỗ do hãng) | Phần sàn chịu khi hãng đền thiếu; hãng đền dư thì ghi bên Credit |
| **Customer Refund Payable** (phải hoàn khách) | Tiền khách trả trùng, trả vào mã cũ hoặc trả sau khi phiên đã hủy, sàn phải trả lại |
| **Settlement** (tất toán) | Bút toán đưa các tài khoản trung gian ở trên về 0 khi tiền thật đã đi hoặc đến |

## 3. Ai chịu tiền

| Khoản | Ai chịu | Shop bị trừ tiền? |
|---|---|---|
| Shop Voucher | Shop | Có |
| Shop tự miễn ship | Shop | Có |
| Platform Voucher | Sàn 100% | Không |
| Freeship Voucher | Sàn 100% | Không |
| Điểm (1 Điểm = 1đ) | Sàn 100% | Không |
| Ship phát sinh khi trả hàng | Bên có lỗi (mục 11.4) | Có, nếu shop có lỗi |

Không có voucher Co-sponsor. Sàn luôn chịu trọn voucher của sàn.

## 4. Voucher (mã giảm giá)

### 4.1. Số mã được dùng trong một Checkout Session

- Mỗi shop: tối đa 1 Shop Voucher.
- Cả Checkout Session: tối đa 1 Platform Voucher và 1 Freeship Voucher.
- Điểm dùng chung được với tất cả.

### 4.2. Phạm vi

- Không chọn gì nghĩa là áp dụng tất cả.
- Chọn danh mục cha thì gồm mọi danh mục con. Chọn danh mục con thì không lan lên cha.
- Loại trừ danh mục cha thì loại luôn mọi danh mục con. Loại trừ danh mục con không ảnh hưởng cha và các nhánh khác.
- **Loại trừ luôn thắng.** Món vừa được chọn vừa bị loại thì bị loại.
- Không được loại trừ một danh mục đang được chọn, hoặc danh mục cha của nó. Phần được chọn khi đó không còn món nào. Hệ thống từ chối lúc lưu.

| Voucher | iPhone (Điện tử > Điện thoại) | Laptop (Điện tử > Vi tính) | Món nằm thẳng ở Điện tử | Áo (Thời trang) |
|---|---|---|---|---|
| Chọn Điện tử | ✅ | ✅ | ✅ | ❌ |
| Chọn Vi tính | ❌ | ✅ | ❌ | ❌ |
| Chỉ loại trừ Điện thoại | ❌ | ✅ | ✅ | ✅ |
| Chọn Điện tử, loại trừ Điện thoại | ❌ | ✅ | ✅ | ❌ |
| Chọn Điện thoại, loại trừ Điện tử | Không lưu được | | | |

### 4.3. Min Order Value (đơn tối thiểu)

Chỉ cộng tiền các **Eligible Item**, không lấy cả đơn. Shop Voucher tính trên Subtotal. Platform Voucher tính trên tiền còn lại sau Shop Voucher.

### 4.4. Số tiền giảm

- Theo %: `tiền Eligible Item × %`, không vượt Max Discount.
- Theo số tiền: đúng số tiền của mã, không vượt tiền Eligible Item.

### 4.5. Các giới hạn

| Giới hạn | Luật |
|---|---|
| Shop Voucher + Platform Voucher | Tối đa **85%** Subtotal của từng dòng. Vượt thì cắt Platform Voucher trước. Shop Voucher một mình cũng không được vượt 85% |
| Tiền hàng còn lại sau voucher và Điểm | Ít nhất 1.000đ mỗi Checkout Session, hoặc bằng tiền hàng nếu hàng rẻ hơn 1.000đ. Vượt thì cắt Điểm trước, rồi Platform Voucher, rồi Shop Voucher |

### 4.6. Tự chọn mã

Khách tự chọn thì theo lựa chọn của khách. Khách để hệ thống chọn thì lấy bộ mã có **tổng giảm lớn nhất**, tính cả ship (xem bài D3). Bằng nhau thì chọn bộ dùng ít mã hơn.

## 5. Shipping Fee (phí ship) và Freeship

### 5.1. Phí ship tính theo kiện

Mỗi shop có một kho. Trong một Checkout Session, các món cùng shop gộp thành **một kiện, tính ship một lần**, không nhân theo số món. Phí thay đổi theo cân nặng, kích thước, giá trị hàng và tuyến giao. Khi dùng phí giả lập hoặc GHN lỗi: 15.000đ cùng tỉnh, 30.000đ khác tỉnh.

### 5.2. Shop tự miễn ship (Shop-funded Freeship)

Có hai cách, không cần mã, shop chịu tiền.

1. **Freeship Threshold:** ví dụ miễn ship từ 300.000đ, tính trên Subtotal của shop, **trước voucher**.
2. **Seller-paid Shipping:** cài theo sản phẩm. Mọi món mua của shop đó đều được cài thì miễn trọn. Kiện trộn cả món thường thì khách chỉ trả phí ship tính riêng cho phần món thường, shop bù phần chênh.

Đủ cả hai điều kiện vẫn chỉ miễn một lần. Miễn ship áp dụng cho mọi hãng khách chọn; shop không muốn chịu hãng đắt thì tắt hãng đó. Shop chịu tối đa bằng số tiền còn lại sau Commission, nên Net Amount không âm. Phần ship còn thiếu do sàn chịu.

**Shop không được tạo voucher freeship.** Lý do: trùng chức năng với hai cách trên, chiếm suất voucher duy nhất của shop, và bị tính như giảm tiền hàng nên làm lệch Commission.

### 5.3. Freeship Voucher (mã freeship của sàn)

| Cấu hình | Luật |
|---|---|
| Phạm vi shop | Toàn sàn (mặc định), chỉ một số shop, hoặc trừ một số shop. |
| Phạm vi danh mục | Tùy chọn, có loại trừ danh mục và sản phẩm. Không có kiểu "chỉ một số sản phẩm" |
| Max Discount | **Bắt buộc**, từ 1.000đ |
| Min Order Value, số lượt, lượt mỗi khách, ngân sách, thời gian | Như Platform Voucher |

Thứ tự kiểm tra:

1. Mã còn hạn, còn lượt, còn ngân sách.
2. Shop nằm trong phạm vi. Shop vừa được chọn vừa bị loại thì bị loại.
3. Shop đã tự miễn ship thì bỏ qua shop đó, kể cả tiền hàng của shop đó khi xét Min Order Value.
4. Shop có ít nhất một món thuộc danh mục hợp lệ.
5. Tổng tiền Eligible Item, sau Shop Voucher và Platform Voucher, đạt Min Order Value.
6. Giảm trên phí ship **cả kiện** của các shop đạt điều kiện, chia theo phí ship từng shop.

"Cả kiện" nghĩa là chỉ cần một Eligible Item thì phí ship của kiện được giảm. Phần vượt Max Discount khách vẫn trả.

### 5.4. Freeship Threshold của shop gặp Freeship Voucher

Shop miễn ship từ 300.000đ. Freeship Voucher cho Điện tử từ 200.000đ, giảm ship tối đa 30.000đ. Ship 30.000đ.

| Giỏ hàng | Freeship Threshold | Freeship Voucher | Ai trả ship |
|---|---|---|---|
| Điện thoại 200.000 + bóp 50.000 | ❌ 250.000 | ✅ | Sàn |
| Điện thoại 200.000 + bóp 100.000 | ✅ 300.000 | Không áp, không mất lượt | Shop |
| Điện thoại 150.000 + bóp 50.000 | ❌ 200.000 | ❌ Điện tử chỉ 150.000 | Khách |

### 5.5. Khách chọn hãng vận chuyển

- Khách chọn hãng ở trang thanh toán, trong các hãng shop đang bật. Không chọn thì lấy GHN; shop không bật GHN thì lấy hãng rẻ nhất.
- Phí ship và Freeship Voucher tính theo hãng đã chọn. Đổi hãng thì tính lại Grand Total trước khi đặt.
- Shop bàn giao đúng hãng khách đã chọn.

## 6. Điểm và Grand Total (tổng khách trả)

- Số Điểm dùng = số nhỏ hơn giữa số dư và **50% tiền hàng sau voucher**.
- Điểm không trừ vào ship, không ảnh hưởng Min Order Value và Commission.

```
Grand Total = Subtotal − Shop Voucher − Platform Voucher − Điểm + phí ship − Freeship Voucher
```

Tổng cả Checkout Session dưới 5.000đ thì khóa VNPay, khách dùng VietQR hoặc COD.

## 7. Commission (hoa hồng) và Net Amount (tiền shop nhận)

```
Gross Amount = Subtotal − Shop Voucher
Commission   = Gross Amount × tỷ lệ          (tính từng dòng)
Net Amount   = Gross Amount − Commission − ship shop chịu
```

Platform Voucher, Freeship Voucher và Điểm **không** làm giảm Commission hay Net Amount.

Tỷ lệ lấy theo thứ tự: thỏa thuận riêng của shop → danh mục (không có thì lấy cha gần nhất) → mặc định 5%. Không có tỷ lệ riêng cho từng sản phẩm.

Thỏa thuận riêng của shop nằm trong khoảng **0% đến 8%**: dùng để giảm phí, không để thu cao hơn trần của danh mục (3,5% đến 8%). Người có quyền `UPDATE_COMMISSION` đặt, sửa, bỏ được bất cứ lúc nào và phải ghi lý do. Thay đổi chỉ áp dụng cho đơn đặt sau đó. Thỏa thuận cũ trên 8% giữ nguyên, lần sửa sau phải theo khoảng này.

```
Sàn lãi / lỗ trên đơn = Commission − Platform Voucher − Freeship Voucher − Điểm − phí ship sàn chịu thêm
```

Số này chưa trừ phí cổng thanh toán và chi phí vận hành. "Net Amount" cũng chưa phải lãi của shop, vì chưa trừ giá vốn.

## 8. Làm tròn

- Mọi số tiền là số nguyên đồng.
- Chia giảm giá xuống từng dòng: làm tròn xuống, phần dư cộng vào dòng có số tiền còn lại lớn nhất. Tổng sau khi chia phải bằng đúng số giảm.
- Platform Voucher và Điểm chia theo **số tiền còn lại** của dòng ở bước đó, không theo Subtotal.
- Commission: làm tròn tới đồng gần nhất, từng dòng.

---

# PHẦN B. DÒNG TIỀN VÀ REFUND (HOÀN TIỀN)

## 9. Money Flow (dòng tiền)

### 9.1. Các mốc

| Lúc | Tiền ở đâu |
|---|---|
| Khách trả online | Sàn giữ. Escrow ghi Gross Amount, phí ship ghi nợ hãng vận chuyển |
| Đặt COD | Chưa có tiền. Escrow ở trạng thái chờ |
| COD giao xong, Reconciliation với hãng | Tiền về sàn, Escrow mới có tiền |
| Đã giao, trong 7 ngày | Sàn vẫn giữ, khách được yêu cầu trả hàng |
| Khách bấm "Đã nhận hàng", hoặc hết 7 ngày không khiếu nại | Đơn hoàn tất, tiền vào **Vendor Wallet**. COD phải Reconciliation xong mới Release |
| Shop rút tiền | Từ 100.000đ, chuyển về tài khoản ngân hàng của shop |

- **Đánh giá không làm tiền chạy sớm hơn.** Khách nhận hàng COD và bấm "Đã nhận hàng" thì được đánh giá ngay, dù hãng chưa chuyển tiền thu hộ. Release cho shop vẫn phải chờ Reconciliation xong như bảng trên.
- **Shop còn tiền thì chưa xóa được tài khoản.** Còn số dư Vendor Wallet hoặc Escrow chưa Release thì yêu cầu xóa bị từ chối. Tới ngày thứ 30 hệ thống kiểm lại lần nữa, còn tiền thì hoãn.

### 9.2. Ledger Entry (bút toán)

Lúc tiền vào:

| Debit | Credit |
|---|---|
| Tiền khách trả | Escrow = Gross Amount |
| Marketing Expense = Platform Voucher + Freeship Voucher + Điểm | Shipping Payable = phí ship tính cho đơn (0 nếu shop tự miễn) |

Lúc Release:

| Debit | Credit |
|---|---|
| Escrow = Gross Amount | Commission Revenue |
| | Shipping Payable = ship shop chịu |
| | Vendor Payable = Net Amount |

Đẳng thức phải luôn đúng:

```
Grand Total + sàn tài trợ = Gross Amount + phí ship tính cho đơn
```

Commission chỉ được ghi nhận khi **Release**. Trước đó sàn chưa có doanh thu, nên hoàn tiền trước Release không có Ledger Entry "thu hồi Commission".

### 9.3. Phong tỏa Escrow khi đang hoàn tiền

Nhân viên sàn phong tỏa (Freeze) Escrow khi nghi gian lận. Escrow đang phong tỏa không Release và không mở lệnh hoàn mới.

1. **Không phong tỏa khi lệnh hoàn đang chạy:** lệnh chờ chuyển khoản, hoặc lệnh VNPay thất bại mà chưa chắc tiền đã ra hay chưa. Hệ thống báo lỗi `409 GNE-PAY-4095`. Lúc này Escrow đã khóa vì tranh chấp, shop không rút được, nên phong tỏa không bảo vệ thêm gì.
2. **Tiền đã ra thì sổ phải ghi được.** Nếu tiền hoàn vẫn ra trong lúc phong tỏa (ví dụ nhân viên chuyển khoản trước khi bấm phong tỏa), hệ thống vẫn ghi Ledger Entry hoàn, báo nhân viên và giữ phong tỏa cho phần còn lại.
3. Shop được quyền nhận phần Escrow còn lại (đơn hoàn do lỗi hãng, đơn thất lạc) thì quyền đó được ghi lại. Gỡ phong tỏa xong, lượt quét kế tiếp Release cho shop, không cần đơn ở trạng thái hoàn tất.

### 9.4. Settlement (tất toán)

Bốn tài khoản trung gian chỉ tăng khi có đơn. Chúng phải về 0 khi tiền thật đã đến hoặc đi, nếu không sổ cái sẽ lệch với sao kê ngân hàng.

| Việc | Debit | Credit |
|---|---|---|
| VNPay chuyển về 990.000 cho 1.000.000 đã thu | Bank 990.000 · Gateway Fee 10.000 | Gateway Clearing 1.000.000 |
| Trả hãng đúng số đã ghi | Shipping Payable | Bank |
| Hóa đơn hãng cao hơn số đã ghi | Shipping Payable · Marketing Expense (phần chênh) | Bank |
| Hóa đơn hãng thấp hơn số đã ghi | Shipping Payable | Bank · Marketing Expense (phần chênh) |
| Hãng đền | Bank · Carrier Loss (nếu đền thiếu) | Carrier Claim Receivable · Carrier Loss (nếu đền dư) |
| Hãng không đền, sàn chấp nhận mất | Carrier Loss | Carrier Claim Receivable |
| Hoàn khoản trả trùng, trả trễ | Customer Refund Payable | Gateway Clearing (VNPay) hoặc Bank (VietQR) |

- **Tiền vào mã không còn chờ đều được hoàn, không gán cho đơn:** khách trả lại mã đã trả, trả vào mã cũ sau khi đổi cách thanh toán, hoặc trả sau khi đơn đã hủy. Hoàn đúng số vừa nhận, kể cả khi khác tổng đơn. Khách trả VNPay thì hệ thống tự hoàn; khách chuyển khoản thì nhập tài khoản nhận để nhân viên chuyển lại.
- **Ngoại lệ, bấm trả lại bằng chính VNPay:** đơn vẫn chờ trả bằng VNPay và khách trả xong ở trang cũ thì khoản đó tính cho đơn, mã mới bị hủy. Trả cả hai trang thì khoản sau được hoàn như trả trùng.
- Nhân viên tài chính lập phiếu tất toán và gắn với giao dịch ngân hàng thật. Một giao dịch ngân hàng chỉ dùng cho một phiếu.
- Không tất toán nhiều hơn số dư đang có của tài khoản.
- Phí ship chỉ tất toán cho đơn đã đóng Escrow, vì khi đó phí mới chốt.
- Hãng đền thiếu: nhân viên chọn "chờ đền thêm" hoặc "chấp nhận". Chỉ khi chấp nhận mới ghi Carrier Loss.
- Phí trong bảng kê COD chỉ là phí thu hộ (Gateway Fee), không gồm cước ship.

## 10. Refund Flow (luồng hoàn tiền) theo ngày

### 10.1. Khách trả hàng sau khi nhận

| Bước | Ai làm | Thời hạn | Quá hạn thì sao |
|---|---|---|---|
| 1. Gửi yêu cầu | Khách | **7 ngày** từ lúc giao thành công, chưa bấm "Đã nhận hàng" | Không trả được nữa, đơn hoàn tất, shop được Release |
| 2. Phản hồi | Shop | **48 giờ** | Tự động đồng ý theo phương án khách chọn |
| 2a. Bổ sung bằng chứng (tối đa 1 lần) | Khách | 48 giờ | Đóng yêu cầu, không hoàn. Nộp đúng hạn thì shop có lại 48 giờ |
| 2b. Shop từ chối, khách khiếu nại lên sàn | Khách | 48 giờ | Đóng yêu cầu, không hoàn |
| 3. Giao hàng trả cho hãng | Khách | **7 ngày** từ lúc được đồng ý | Đóng yêu cầu, không hoàn, shop được Release |
| 4. Hàng về kho shop | Hãng | Theo hãng | Shop cũng có thể tự xác nhận đã nhận |
| 5. Hoàn tiền | Sàn | Tạo lệnh ngay sau bước 4 | Lỗi thì nhân viên sàn xử lý |

- Bằng chứng: ít nhất 1 ảnh và 1 video. Riêng "không nhận được hàng" thì không bắt buộc.
- Yêu cầu "chỉ hoàn tiền" được đồng ý thì bỏ qua bước 3 và 4.
- Từ bước 1, Escrow của **cả Sub-order** bị khóa. Sub-order của shop khác vẫn chạy bình thường.
- Các mốc quá hạn được quét 15 phút một lần, nên có thể trễ tối đa khoảng 15 phút.

### 10.2. Tiền về với khách bằng cách nào

| Khách đã trả bằng | Cách hoàn |
|---|---|
| VNPay | Gọi API hoàn, tiền về nguồn đã thanh toán. Thường 3 đến 15 ngày làm việc, tùy ngân hàng |
| VietQR | Nhân viên chuyển khoản, nội dung `TRRF{số}`; khách phải nhập số tài khoản. Trong 3 ngày làm việc |
| COD | Như VietQR, nhưng phải chờ hãng nộp tiền thu hộ về sàn |

Điểm trả về ví Điểm của khách khi lệnh hoàn thành công.

### 10.3. Các trường hợp khác

| Trường hợp | Khách | Shop | Sàn |
|---|---|---|---|
| Hủy đơn đã thanh toán, trước khi giao | Nhận lại 100% tiền và Điểm, gồm cả ship | 0đ | 0đ, vì chưa phát sinh ship |
| COD giao thất bại, hàng về shop, không giao lại | Không mất gì, vì chưa trả | 0đ, nhận lại hàng | Lỗ 2 lượt ship |
| Đơn đã thanh toán, giao thất bại, không giao lại | Nhận lại 100% tiền và Điểm, gồm cả ship | 0đ, nhận lại hàng | Lỗ 2 lượt ship |
| Hãng làm vỡ, khách đã nhận hàng (mục 11.4) | Nhận lại đủ tiền | **Vẫn nhận đủ** | Ứng tiền trước rồi đòi hãng |
| Hãng làm mất trước khi giao (mục 10.6) | Nhận lại đủ tiền và Điểm; COD thì không bị thu | **Vẫn nhận đủ**, ngay khi sàn xác nhận | Ứng tiền trước rồi đòi hãng |
| Hãng làm mất hàng khách trả trên đường về shop (mục 10.6) | Nhận lại đủ tiền như trả hàng thường | **Vẫn nhận đủ**, không chịu ship chiều về | Ứng tiền trước rồi đòi hãng |
| Shop không bàn giao hàng, đơn tự hủy (mục 10.7) | Nhận lại 100% tiền và Điểm, gồm cả ship; COD thì đơn đóng | 0đ, tính vào tỷ lệ hủy của shop | 0đ; đơn giao lại thì lỗ 2 lượt ship như dòng giao thất bại |
| Yêu cầu sau khi đã Release | Không nhận trong bản TLCN | | |

Hoàn sau Release (trừ Vendor Wallet, ví âm, trừ kỳ sau) là phần mở rộng, chưa áp dụng.

### 10.4. Lượt voucher

- Hủy một Sub-order: trả lượt Shop Voucher của đơn đó. Platform Voucher và Freeship Voucher chỉ trả lượt khi **mọi** Sub-order trong Checkout Session đều hủy.
- Trả hàng sau khi đã giao: **không** trả lại lượt voucher.
- Trả hoặc hủy một phần **không tính lại** voucher của phần còn lại, kể cả khi phần còn lại không đủ Min Order Value hoặc Freeship Threshold. Số đã chốt lúc đặt hàng được giữ nguyên.

### 10.5. Giao thất bại, hãng trả hàng về shop

Đơn chuyển sang `RETURNED_AWAITING_ACTION` (chờ xử lý hàng hoàn về). Hạn quyết định là **48 giờ**.

| Ai làm gì | Kết quả |
|---|---|
| Shop giao lại | Tạo vận đơn mới. **Shop chịu phí lượt giao lại**, trừ vào Net Amount khi Release. Tối đa bằng số tiền còn lại sau Commission, phần vượt sàn chịu |
| Shop kết thúc đơn | Đơn trả trước được Refund đủ; đơn COD đóng lại, khách không bị thu tiền |
| Khách hủy | Như trên |
| Hết 48 giờ không ai làm gì | Hệ thống tự kết thúc đơn, như trên |

Shop đã bấm giao lại nhưng **chưa tạo vận đơn mới** thì khách và shop vẫn hủy được đơn. Tiền hoàn như dòng "Shop kết thúc đơn": hai lượt ship đã đi do sàn chịu. Shop không tạo vận đơn thì áp mục 10.7.

### 10.6. Hàng thất lạc

Hãng báo mất kiện hàng (trạng thái `LOST`). Hãng có thể báo nhầm hoặc tìm lại được hàng, nên **hệ thống không tự hoàn tiền**.

| Bước | Ai làm | Kết quả |
|---|---|---|
| 1. Hãng báo mất | Hệ thống | Mở khoản đòi hãng ở trạng thái chờ xác minh; báo khách và shop "đang xác minh". Nhắc nhân viên sau 24 và 48 giờ |
| 2a. Nhân viên xác nhận mất | Nhân viên có quyền xử lý tranh chấp | Đơn chiều đi: đơn chuyển `CANCELLED`, lý do `CARRIER_LOST`, bên hủy là hệ thống (không tính vào tỷ lệ hủy của shop). Khách nhận lại tiền, Điểm và lượt voucher theo mục 10.4. Shop được Release ngay |
| 2b. Nhân viên bỏ qua (hãng tìm lại được hàng) | Như trên | Vận đơn về trạng thái trước khi báo mất, đơn chạy tiếp |
| 3. Hãng đền hoặc không đền | Nhân viên tài chính | Tất toán khoản đòi hãng (mục 9.4) |

- **Tồn kho không được trả lại**, vì hàng đã mất.
- Đơn COD: khách chưa trả nên không có tiền mặt để hoàn. Sàn nạp Escrow bằng khoản đòi hãng để shop vẫn nhận đủ.
- Khoản đòi hãng ghi **đúng số sàn đã ứng**. Màn hình gợi ý mức nên đòi bằng tiền hàng cộng phí ship; chênh lệch ghi khi hãng đền.
- Hàng khách trả bị mất trên đường về shop: coi là **lỗi hãng**. Khách được hoàn phần món trả, shop giữ tiền hàng và không chịu ship chiều về, hàng không nhập lại kho.
- Hãng báo đã giao trong lúc đang chờ xác minh: báo nhân viên, không tự đóng khoản đòi.

Ledger Entry, ví dụ D1 (hàng 500.000đ, ship 30.000đ, Commission 25.000đ):

| Bước | Debit | Credit |
|---|---|---|
| Đơn trả trước: tiền vào (như mục 9.2) | Bank 530.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Đơn COD: nhân viên xác nhận, nạp Escrow bằng khoản đòi | Carrier Claim 530.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Release cho shop | Escrow 500.000 | Commission Revenue 25.000 · Vendor Payable 475.000 |
| Đơn trả trước: hoàn cho khách | Carrier Claim 530.000 | Bank 530.000 |
| Hãng đền 500.000 | Bank 500.000 · Carrier Loss 30.000 | Carrier Claim 530.000 |

### 10.7. Shop không bàn giao hàng

**Hạn bàn giao (H)** là mốc shop phải giao kiện cho đơn vị vận chuyển, tức là tạo xong vận đơn.

| Tình huống | H |
|---|---|
| Đơn đã xác nhận (shop bấm, hoặc hệ thống tự xác nhận sau 24 giờ) | 48 giờ sau khi xác nhận |
| Đơn có hàng đặt trước | Không sớm hơn lúc xác nhận cộng số ngày chuẩn bị dài nhất trong đơn |
| Shop bấm chuẩn bị hàng | Mốc muộn hơn giữa H cũ và 24 giờ sau khi bấm |
| Shop bấm giao lại hàng hoàn về (mục 10.5) | 24 giờ sau khi bấm |

| Mốc | Hệ thống làm gì |
|---|---|
| H | Nhắc shop; báo khách shop trễ, khách chờ tiếp hoặc tự hủy |
| H + 6 ngày | Cảnh báo cả hai bên: đơn sẽ tự hủy sau 24 giờ |
| **H + 7 ngày** | Đơn tự hủy. Đơn đã trả tiền: khách nhận lại 100% tiền và Điểm, gồm cả ship. Đơn COD: đơn đóng, khách không bị thu tiền |

- Đơn chuyển `CANCELLED_BY_VENDOR`, bên hủy `SYSTEM`, lý do `HANDOVER_TIMEOUT`. Tính vào tỷ lệ hủy của shop.
- Chỉ tự hủy khi lượt cảnh báo cuối đã gửi **ít nhất 24 giờ**. Máy chủ ngừng lâu rồi chạy lại cũng không hủy đơn mà chưa báo trước.
- Không tự hủy khi đã có vận đơn đang chạy, hoặc shop đang tạo vận đơn đúng lúc đó.
- Lượt voucher trả theo mục 10.4, hàng về kho, giống shop từ chối đơn.
- Ledger Entry giống dòng "Hủy đơn đã thanh toán, trước khi giao" (mục 10.3). Đơn giao lại đã có hai lượt ship thì giống dòng "giao thất bại, không giao lại".

## 11. Cách tính Refund (tiền hoàn)

### 11.1. Tính trước lúc đặt hàng

Khi đặt hàng, mỗi dòng đã lưu sẵn: Subtotal, Shop Voucher, Platform Voucher, Điểm, Commission. Hoàn tiền chỉ **đọc lại** các số này, không tính lại voucher.

### 11.2. Công thức cho phần bị trả

```
Tiền mặt hoàn khách = Subtotal − Shop Voucher − Platform Voucher − Điểm  (của phần trả)
Điểm hoàn khách     = Điểm của phần trả
Shop mất            = Subtotal − Shop Voucher − Commission             (của phần trả)
Sàn mất             = Commission của phần trả
Sàn lấy lại         = Platform Voucher + Điểm của phần trả
```

"Sàn lấy lại" nghĩa là không còn phải tài trợ khoản đó nữa.

### 11.3. Partial Refund (trả một phần số lượng)

Dòng mua `n` cái, đã trả `c` cái, nay trả thêm `q` cái. Mỗi khoản `X` lấy:

```
⌊X × (c + q) / n⌋ − ⌊X × c / n⌋
```

Trả làm nhiều lần thì tổng vẫn đúng bằng `X`.

### 11.4. Phí ship: ai có lỗi người đó chịu

**Khách không bao giờ trả Return Fee**, vì các lý do trả hàng được nhận đều là lỗi hàng hoặc vận chuyển, không có lý do "đổi ý".

| Bên có lỗi | Lý do | Ai chịu ship |
|---|---|---|
| Shop | Sai size / màu, hàng giả, thiếu phụ kiện, không đúng mô tả, hàng lỗi | Shop |
| Hãng vận chuyển | Vỡ khi vận chuyển, không nhận được hàng | Sàn ứng trước, đòi lại hãng |

Có tranh chấp thì theo phán quyết của sàn. Shop im lặng quá 48 giờ thì xét theo lý do khách chọn.

| Tình huống | Ship khách đã trả | Outbound Fee | Return Fee |
|---|---|---|---|
| Partial Refund | Không hoàn | Giữ như lúc đặt | Bên có lỗi |
| Trả hết Sub-order (kể cả trả nhiều lần, tính ở lần cuối) | **Hoàn** | Bên có lỗi chịu **toàn bộ phí hãng thu**, gồm cả phần Freeship Voucher đã trả | Bên có lỗi |
| Hủy trước khi giao | Hoàn | Không phát sinh | Không có |

Tiền ship shop phải chịu được thu theo thứ tự:

1. Trừ vào phần Escrow còn lại của đơn đó.
2. Trừ vào số dư Vendor Wallet.
3. Còn thiếu thì ghi nợ, trừ vào các lần Release sau. Vendor Wallet không bị âm.

Phí tính theo vận đơn thật. Hệ thống cộng dồn qua các lần trả rồi thu một lần khi Escrow của đơn đóng (Release hoặc hoàn hết). Không trừ vào phần tiền shop đang chờ rút. Màn trả hàng báo trước cho shop số ship phải chịu trước khi bấm đồng ý.

Lý do lỗi hãng mà shop đồng ý, hoặc im lặng quá 48 giờ, thì chưa hoàn ngay: yêu cầu chuyển cho nhân viên sàn xác nhận, vì tiền hoàn do sàn ứng. Sàn kết luận lỗi hãng thì shop vẫn nhận đủ tiền; kết luận lỗi shop thì shop chịu ship như bảng trên.

### 11.5. Ledger Entry khi hoàn, trước Release

| Debit | Credit |
|---|---|
| Escrow = Gross Amount ở phần trả | Marketing Expense = Platform Voucher + Điểm của phần trả |
| Marketing Expense = ship khách được hoàn | Tiền ra = tiền mặt hoàn khách |

Partial Refund thì phần Escrow còn lại Release cho shop khi đơn hết 7 ngày.

Thu ship khi shop có lỗi:

| Debit | Credit |
|---|---|
| Escrow còn lại, Vendor Wallet hoặc Vendor Receivable | Shipping Payable = Return Fee |
| | Marketing Expense = Outbound Fee sàn đã chịu (chỉ khi trả hết) |

Đơn shop tự miễn ship bị trả hết thì Outbound Fee ghi Credit Shipping Payable, vì khoản này chưa được ghi lúc tiền vào.

## 12. Refund mẫu từng bước

**Đơn:** một shop, Commission 5%, ship 30.000đ, thanh toán VNPay. Áo 300.000đ và quần 200.000đ. Shop Voucher giảm 50.000đ, Platform Voucher giảm 45.000đ, dùng 40.500 Điểm.

**Bước 1. Lúc đặt hàng**

| Dòng | Subtotal | Shop Voucher | Còn | Platform Voucher | Điểm | Khách trả | Commission |
|---|---:|---:|---:|---:|---:|---:|---:|
| Áo | 300.000 | 30.000 | 270.000 | 27.000 | 24.300 | 218.700 | 13.500 |
| Quần | 200.000 | 20.000 | 180.000 | 18.000 | 16.200 | 145.800 | 9.000 |
| **Tổng** | 500.000 | 50.000 | 450.000 | 45.000 | 40.500 | 364.500 | 22.500 |

Khách trả: 364.500 + 30.000 ship = **394.500đ**.

| Nếu không trả hàng | Số tiền |
|---|---:|
| Net Amount: 450.000 − 22.500 | 427.500 |
| Hãng nhận | 30.000 |
| Sàn: 22.500 − 45.000 − 40.500 | **lỗ 63.000** |

Kiểm: khách 394.500 + sàn tài trợ 85.500 = 480.000 = tiền hàng 450.000 + ship 30.000 ✓

**Bước 2. Khách trả áo vì hàng lỗi (lỗi của shop), chiều về 30.000đ**

| Ngày | Việc | Tiền |
|---|---|---|
| 01/03 | Đặt hàng, trả VNPay | Sàn giữ 394.500 |
| 04/03 10:00 | Giao thành công | Hạn trả hàng: 11/03 10:00 |
| 06/03 09:00 | Khách yêu cầu trả áo | Khóa Escrow cả đơn |
| 07/03 15:00 | Shop đồng ý nhận lại hàng | Hạn gửi hàng: 14/03 15:00 |
| 09/03 | Khách giao áo cho hãng | |
| 12/03 | Áo về kho shop, sàn gọi VNPay hoàn | Khách nhận 218.700 và 24.300 Điểm |
| Sau đó | Đơn đã qua 7 ngày, lượt quét kế tiếp Release phần quần, trừ Return Fee | Net Amount 171.000 − 30.000 = 141.000 |

**Bước 3. Ledger Entry hoàn**

| Debit | Số tiền | Credit | Số tiền |
|---|---:|---|---:|
| Escrow | 270.000 | Marketing Expense (27.000 + 24.300) | 51.300 |
| | | Cash Out cho khách | 218.700 |
| **Tổng** | 270.000 | **Tổng** | 270.000 |

Thu Return Fee: Debit Escrow 30.000 / Credit Shipping Payable 30.000.

**Bước 4. Ai được, ai mất**

| | Trước khi trả | Sau khi trả áo | Chênh |
|---|---:|---:|---:|
| Khách đã chi (tiền mặt) | 394.500 | 175.800 | −218.700 |
| Net Amount | 427.500 | 141.000 | −286.500 |
| Commission sàn | 22.500 | 9.000 | −13.500 |
| Sàn tài trợ | 85.500 | 34.200 | −51.300 |
| **Sàn lãi / lỗ** | −63.000 | **−25.200** | +37.800 |

Ship 30.000đ khách đã trả không được hoàn, vì vẫn giữ quần. Shop mất 256.500đ tiền áo và 30.000đ Return Fee. Nếu áo hỏng do hãng thì shop vẫn nhận đủ 427.500đ, xem bài K5.

---

# PHẦN C. KIỂM THỬ

## 13. Đề bài

**Quy ước chung**, trừ khi đề ghi khác: Commission 5%, trả VNPay, không tính phí cổng, ship là phí hãng thu cho một chiều. Áp dụng **policy trong tài liệu này**.

Mỗi bài tính: **khách trả**, **Net Amount**, **sàn lãi / lỗ**. Có hoàn tiền thì tính thêm khách nhận lại bao nhiêu và ba bên còn lại bao nhiêu. Trả hàng thì mặc định là **lỗi của shop**, và Return Fee bằng chiều đi. Shop ra số âm nghĩa là shop phải trả thêm.

### 13.1. Bài thường

**D1. Đơn đơn giản.** Hàng 500.000đ, ship 30.000đ, không mã.
a) Tính ba số. b) Khách trả lại toàn bộ sau khi nhận. Chiều về cũng 30.000đ.

**D2. Shop tự miễn ship.** Shop miễn ship từ 300.000đ. Hàng 350.000đ, Shop Voucher giảm 60.000đ, ship 30.000đ.
a) Sau voucher chỉ còn 290.000đ, có mất miễn ship không? Tính ba số. b) Khách trả hết hàng, chiều về 30.000đ.

**D3. Freeship Threshold gặp Freeship Voucher.** Điện thoại 200.000đ (Commission 4%) và bóp 50.000đ (8%), cùng shop, ship 30.000đ. Shop miễn ship từ 300.000đ. Freeship Voucher cho Điện tử từ 200.000đ, giảm tối đa 30.000đ.
a) Tính ba số. b) Khách dùng thêm Shop Voucher giảm 10.000đ cho điện thoại. Lợi hay thiệt? c) Từ câu a, khách trả lại bóp.

**D4. Đơn nhỏ và VNPay.** Ship 15.000đ, Freeship Voucher giảm tối đa 15.000đ, không Min Order Value.
a) Hàng 20.000đ, Shop Voucher giảm 16.000đ. Trả VNPay được không? b) Hàng 6.000đ, khách có 3.000 Điểm và muốn dùng hết. Làm sao trả được VNPay?

### 13.2. Bài khó

**K1. Đụng trần 85%.** Hàng 100.000đ, ship 15.000đ. Shop Voucher giảm 50.000đ, Platform Voucher giảm 50.000đ, khách có 20.000 Điểm.
a) Tính ba số. b) Khách trả hết hàng, chiều về 15.000đ.

**K2. Số lẻ, trả ba lần.** Mua 3 cái giá 33.333đ, ship 30.000đ. Shop Voucher giảm 10.000đ, dùng 5.000 Điểm.
a) Tính ba số. b) Khách trả từng cái một, thành ba yêu cầu, đều trong 7 ngày. Mỗi lần nhận lại bao nhiêu?

**K3. Đơn ác mộng.** Một Checkout Session, ba shop:

| Món | Shop | Giá | Danh mục | Commission danh mục |
|---|---|---:|---|---:|
| A1 | A | 300.000 | Điện tử > Điện thoại | 4% |
| A2 | A | 200.000 | Điện tử > Vi tính | 5% |
| A3 | A | 1.000.000 | Mẹ & Bé | 6% |
| B1 | B | 250.000 | Thời trang > Nam | 8% |
| B2 | B | 150.000 | Thời trang > Nữ | 8% |
| C1 | C | 500.000 | Điện tử > Điện thoại | 4% |

- Ship: A 30.000đ, B 30.000đ, C 15.000đ. Shop B miễn ship từ 300.000đ và có thỏa thuận Commission riêng 3%.
- Shop Voucher A: `SA` giảm 20.000đ cho Mẹ & Bé.
- Shop Voucher B: `SB1` giảm 20.000đ cho Thời trang, loại trừ Nữ. `SB2` giảm 10% cho Thời trang > Nam, tối đa 30.000đ.
- Platform Voucher: `P1` giảm 10%, tối đa 100.000đ, đơn từ 800.000đ, chọn Điện tử, loại trừ Vi tính. `P2` giảm 50.000đ, đơn từ 1.000.000đ, cho Mẹ & Bé.
- Freeship Voucher `F1`: toàn sàn, đơn từ 500.000đ, tối đa 40.000đ.
- Khách có 60.000 Điểm và dùng hết.

a) Mã nào được dùng, vì sao? b) Chia giảm giá xuống từng dòng. c) Tính ba số cho từng shop và cả Checkout Session.

**K4. Hoàn tiền từ K3.** Mỗi câu độc lập, đều bắt đầu từ kết quả K3.
a) Trả A3, có gửi lại hàng. b) Trả hết đơn C sau khi nhận. c) Hủy đơn C trước khi giao. Đơn A có bị tính lại `P1` không? d) Trả B2. Shop B có đòi lại được tiền miễn ship không?

**K5. Hãng làm vỡ hàng.** Đơn như D1. Sàn kết luận lỗi do hãng, hoàn đủ cho khách. Sàn lãi / lỗ bao nhiêu nếu hãng đền 500.000đ? Nếu hãng không đền?

**K6. COD bị từ chối nhận.** Hàng 500.000đ, ship 30.000đ mỗi chiều, hàng quay về shop và shop không giao lại. Ai mất tiền?

**K7. Hàng rẻ, shop chịu ship.** Hàng 20.000đ, cài Seller-paid Shipping, ship 30.000đ. Shop có bị âm tiền không?

**K8. Bài về ngày.** Đơn giao thành công 10/03 lúc 09:00. Khách yêu cầu trả hàng và hoàn tiền 16/03 lúc 20:00. Shop im lặng.
a) Yêu cầu có kịp hạn không? b) Chuyện gì xảy ra, vào lúc nào? c) Hạn cuối gửi hàng? d) Khách không gửi hàng thì sao? e) Ngày 17/03 đơn có tự hoàn tất và Release không?

**K9. Thất lạc đơn COD.** Đơn như D1 nhưng trả COD. Hãng báo mất kiện khi đang giao, nhân viên xác nhận.
a) Khách, shop nhận gì? Ghi Ledger Entry. b) Sàn lãi / lỗ nếu hãng đền 500.000đ? Nếu hãng không đền?

**K10. Thất lạc có voucher và Điểm.** Đơn như D1, có Platform Voucher 50.000đ và dùng 20.000 Điểm, trả VNPay. Hãng làm mất kiện trước khi giao.
a) Khách trả bao nhiêu, nhận lại gì? b) Sàn lãi / lỗ nếu hãng đền đúng giá trị 530.000đ? Đền 500.000đ? Không đền?

**K11. Mất trên đường trả về.** Đơn như D1. Khách trả toàn bộ vì hàng lỗi (lỗi shop), giao hàng cho hãng, nhưng hãng làm mất kiện trên đường về shop. Ship chiều về 30.000đ.
a) Khách, shop nhận gì? b) Sàn đòi hãng bao nhiêu là hợp lý? Sàn lãi / lỗ nếu hãng đền đủ mức gợi ý? Đền 500.000đ?

## 14. Tình trạng làm vào hệ thống

| # | Việc | Mục |
|---|---|---|
| 1 | ✅ Khóa VNPay dưới 5.000đ | 6 |
| 2 | ✅ Trần 85% cho cả Shop Voucher; tiền hàng còn lại ít nhất 1.000đ | 4.5 |
| 3 | ✅ Đã bỏ voucher Co-sponsor | 3 |
| 4 | ✅ Đã cấm voucher freeship của shop; mã cũ bị tắt | 5.2 |
| 5 | ✅ Đã bắt buộc Max Discount cho Freeship Voucher | 5.3 |
| 6 | ✅ Không cộng hàng của shop đã tự miễn ship vào Min Order Value freeship | 5.3 |
| 7 | ✅ Hủy trước khi giao: xóa khoản Shipping Payable | 10.3 |
| 8 | ✅ Thu ship của bên có lỗi khi trả hàng: ghi sổ hai chiều, trừ Escrow → Vendor Wallet → Vendor Receivable | 5.2, 11.4 |
| 9 | ✅ Tự chọn bộ mã tốt nhất tính gộp cả ship | 4.6 |
| 10 | ✅ Freeship Voucher chọn hoặc loại trừ shop | 5.3 |
| 11 | ✅ Đã khôi phục Freeship Threshold và Seller-paid Shipping (PR #154 từng tạm tắt) | 5.2 |
| 12 | ✅ Nhãn và bộ lọc Freeship tính cả shop tự miễn ship | 5.2 |
| 13 | ✅ Đơn trả trước giao thất bại: ghi Ledger cho Return Fee sàn chịu | 10.3 |
| 14 | ✅ Refund chỉ gồm Điểm (tiền mặt 0đ): hoàn Điểm rồi đóng yêu cầu | 11.2 |
| 15 | ✅ Lỗi hãng mà shop tự đồng ý hoặc để quá 48 giờ: chuyển sàn xác nhận, không tự trừ tiền shop | 11.4 |
| 16 | ✅ Không phong tỏa khi lệnh hoàn đang chạy; tiền đã ra thì luôn ghi sổ; shop vẫn được Release sau khi gỡ phong tỏa | 9.3 |
| 17 | ✅ Tự khớp lại giao dịch ngân hàng lỗi và đồng bộ lệnh hoàn VNPay còn chờ | 9.3 |
| 18 | ✅ Hàng thất lạc chiều đi: nhân viên xác nhận, hủy đơn `CARRIER_LOST`, hoàn khách, Release shop | 10.6 |
| 19 | ✅ Hàng thất lạc chiều về: tính là lỗi hãng | 10.6 |
| 20 | ✅ Lệnh hoàn cho khoản trả trùng, trả trễ | 9.4 |
| 21 | ✅ Tất toán Gateway Clearing, Shipping Payable, Carrier Claim | 9.4 |
| 22 | ✅ Đối soát hằng đêm bắt các lỗi trên | 9 |
| 23 | ✅ Nhắc shop trễ bàn giao và tự hủy sau 7 ngày; hủy được đơn đang chờ giao lại | 10.5, 10.7 |

Cách làm việc 1 đến 15 nằm trong [plan sửa code](../../../plan/2026-12-22/code/plan_sua_code_policy.md); việc 16 đến 22 trong [plan sửa sổ cái](../../../plan/2026-12-22/so-cai/plan_sua_so_cai.md); việc 23 trong [plan đồng bộ](../../../plan/2026-12-24/dong-bo-toan-dien/plan_logic.md).

### 14.1. Bảng tham số

Giá trị mặc định trong code. Đổi số nào thì sửa bảng này trước, rồi sửa code và test cùng một lần.

| Tham số | Giá trị | Nơi đặt | Test |
|---|---|---|---|
| Trần Shop Voucher + Platform Voucher mỗi dòng | 85% | `StackingEngine.CAP_PERCENT` | `PolicyScenariosIT` K1 |
| Điểm dùng tối đa | 50% tiền hàng sau voucher | `StackingEngine.COIN_PERCENT` | `PolicyScenariosIT` K3 |
| Tiền hàng còn lại tối thiểu | 1.000đ | `CHECKOUT_MIN_NET_GOODS` | `PolicyScenariosIT` D4 |
| Tổng tối thiểu trả VNPay / VietQR | 5.000đ / 1.000đ | `VNPAY_MIN_AMOUNT` / `VIETQR_MIN_AMOUNT` | `PaymentMinAmountIT` |
| Commission theo danh mục | 3,5% đến 8%, mặc định 5% | `CommissionRates` + bảng `platform_settings` | `PolicyScenariosIT` D1 |
| Commission riêng của shop | 0% đến 8% | `ShopCommissionService` | `ShopCommissionIT` |
| Phí ship dự phòng cùng tỉnh / khác tỉnh | 15.000đ / 30.000đ | `FlatFeeTable` | `PolicyScenariosIT` D1 |
| Max Discount của Freeship Voucher | bắt buộc, từ 1.000đ | `VoucherInputValidator.MIN_MONEY` | — |
| Giữ hàng chờ thanh toán | 15 phút | `genie.checkout.reservation-ttl` | — |
| Giữ tiền sau khi giao, hạn yêu cầu trả hàng | 7 ngày | `EscrowLedger.scheduleRelease`, `OrderActions.RETURN_WINDOW`, `genie.order.auto-complete-after` | `PolicyScenariosIT` K8 |
| Shop phản hồi, khách bổ sung, khách khiếu nại | 48 giờ mỗi bước | `RefundRequest`, `RefundRequestService` | `PolicyScenariosIT` K8, `RefundDeadlineJobIT` |
| Khách gửi hàng trả | 7 ngày | `RefundRequest` | `PolicyScenariosIT` K8 |
| Shop quyết định khi giao thất bại | 48 giờ | `genie.order.return-decision-window` | — |
| Hạn bàn giao sau khi xác nhận | 48 giờ | `genie.order.handover-window` | `OverdueHandoverIT` |
| Hạn bàn giao sau khi bấm chuẩn bị hoặc giao lại | 24 giờ | `genie.order.handover-after-prepare` | `HandoverPolicyTest` |
| Tự hủy khi trễ bàn giao | 7 ngày sau hạn | `genie.order.handover-cancel-after` | `OverdueHandoverIT` |
| Cảnh báo trước khi tự hủy | 24 giờ | `genie.order.handover-final-notice` | `OverdueHandoverIT` |
| Nhắc nhân viên xác minh hàng thất lạc | sau 24 và 48 giờ | `LostParcelReminderJob` | `LostParcelIT` |
| Rút tiền tối thiểu | 100.000đ | `genie.wallet.min-withdrawal` | `WithdrawalRequestIT` |
| Điểm hết hạn | 12 tháng | `genie.coin.expiry-months` | — |

## 15. Checklist QA

Ca thử và kết quả gần nhất: [kich-ban-policy-2-2.md](../../kiem-thu/kich-ban-policy-2-2.md).

**Voucher**
- [ ] Danh mục cha gồm con, con không lan lên cha; loại trừ luôn thắng.
- [ ] Min Order Value chỉ cộng Eligible Item; Platform Voucher tính sau Shop Voucher.
- [ ] Shop Voucher + Platform Voucher ≤ 85% mỗi dòng; Điểm ≤ 50%; tiền hàng còn lại ≥ 1.000đ.
- [ ] Hết lượt, hết ngân sách, hết hạn đều bị từ chối.

**Freeship**
- [ ] Một shop một phí ship, không nhân theo số món.
- [ ] Freeship Threshold tính trước voucher; đã miễn ship thì Freeship Voucher không áp và không mất lượt.
- [ ] Một Eligible Item thì giảm ship cả kiện, không vượt mức tối đa.
- [ ] Shop không tạo được voucher freeship.
- [ ] Shop lưu cài đặt hoặc sửa sản phẩm không làm mất Freeship Threshold và Seller-paid Shipping.
- [ ] Đổi hãng vận chuyển thì phí ship và Freeship Voucher tính lại đúng.

**Escrow**
- [ ] Grand Total + sàn tài trợ = Gross Amount + phí ship.
- [ ] Mọi Ledger Entry có tổng Debit = tổng Credit; Escrow về 0 sau Release.
- [ ] Tiền Release và số dư Vendor Wallet không âm; ship còn thiếu ghi thành nợ riêng.

**Hoàn tiền**
- [ ] Đúng các mốc 7 ngày, 48 giờ, 7 ngày; quá hạn xử lý đúng bảng 10.1.
- [ ] Trả nhiều lần cộng lại đúng bằng số đã trả, không lệch 1đ.
- [ ] Partial Refund không hoàn ship; trả hết mới hoàn.
- [ ] Shop có lỗi thì shop chịu ship; hãng có lỗi thì shop không bị trừ.
- [ ] Partial Refund không tính lại voucher, freeship của phần còn lại.
- [ ] Hoàn hai lần cùng một yêu cầu không xảy ra.
- [ ] Hủy trước khi giao: khách nhận 100%, sàn không lỗ ship.
- [ ] Giao thất bại: shop giao lại thì shop chịu phí lượt đó; quá 48 giờ thì tự kết thúc và hoàn đủ.
- [ ] Trễ bàn giao: nhắc ở H, cảnh báo ở H + 6 ngày, tự hủy ở H + 7 ngày và hoàn 100%; chưa cảnh báo đủ 24 giờ thì không hủy.
- [ ] Không phong tỏa được khi lệnh hoàn đang chạy; gỡ phong tỏa thì shop vẫn được Release đúng một lần.

**Thất lạc và tất toán**
- [ ] Hãng báo mất: không tự hoàn; nhân viên xác nhận thì khách được hoàn, shop được Release, tồn kho không đổi.
- [ ] Hãng tìm lại được hàng: bỏ qua khoản đòi, đơn chạy tiếp.
- [ ] Tất toán xong một vòng thì Gateway Clearing, Shipping Payable, Carrier Claim, Customer Refund Payable về 0.

---

## 16. Lời giải

> Giải xong phần 13 rồi hãy xem 😄

### D1

a) Khách trả **530.000**. Net Amount 500.000 − 25.000 = **475.000**. Sàn **lãi 25.000**.

b) Trả hết nên hoàn cả ship: khách nhận **530.000**. Shop không có tiền hàng, nhận lại hàng và chịu ship hai chiều: **−60.000**. Sàn mất Commission, ship được shop trả lại: **0đ**.

| Debit | Số tiền | Credit | Số tiền |
|---|---:|---|---:|
| Escrow | 500.000 | Cash Out cho khách | 530.000 |
| Marketing Expense (ship hoàn) | 30.000 | | |
| Vendor Receivable | 60.000 | Marketing Expense (ship đi) | 30.000 |
| | | Shipping Payable (ship về) | 30.000 |
| **Tổng** | 590.000 | **Tổng** | 590.000 |

### D2

a) Không mất, vì ngưỡng tính trước voucher: 350.000 ≥ 300.000. Khách trả **290.000**. Commission 290.000 × 5% = 14.500. Net Amount 290.000 − 14.500 − 30.000 = **245.500**. Sàn **lãi 14.500**.

b) Khách nhận lại **290.000**. Shop chịu ship hai chiều: **−60.000**. Sàn **0đ**.

### D3

a) Cả đơn 250.000 < 300.000 nên shop không miễn ship. Điện tử 200.000 vừa đủ, sàn trả ship 30.000. Khách trả **250.000**. Commission 8.000 + 4.000 = 12.000, Net Amount **238.000**. Sàn 12.000 − 30.000 = **lỗ 18.000**.

b) **Thiệt.** Điện thoại còn 190.000 < 200.000 nên rớt Freeship Voucher. Khách trả 240.000 + 30.000 = **270.000**, đắt hơn 20.000. Net Amount 240.000 − 11.600 = 228.400, sàn lãi 11.600. Nếu để hệ thống tự chọn, bộ mã đúng là câu a.

c) Khách nhận **50.000**, không hoàn ship vì vẫn giữ điện thoại, và trước đó khách cũng không trả ship. Shop còn 200.000 − 8.000 − 30.000 ship về = **162.000**. Sàn 8.000 − 30.000 Freeship Voucher chiều đi = **lỗ 22.000**.

### D4

a) Shop Voucher bằng 80%, chưa tới trần 85%. Khách trả 4.000 + 0 ship = **4.000**, dưới 5.000 nên **khóa VNPay**, dùng VietQR hoặc COD. Net Amount 4.000 − 200 = **3.800**. Sàn 200 − 15.000 = **lỗ 14.800**.

b) Dùng 3.000 Điểm (đúng 50%) thì khách trả **3.000**, khóa VNPay. **Dùng bớt 2.000 Điểm**, chỉ còn 1.000 Điểm: khách trả **5.000**, mở VNPay. Net Amount 6.000 − 300 = **5.700**. Sàn 300 − 15.000 − 1.000 = **lỗ 15.700**.

### K1

a)

1. Shop Voucher: 50.000, còn 50.000.
2. Platform Voucher muốn giảm 50.000, nhưng trần là 85.000 − 50.000 = **35.000**. Còn 15.000.
3. Điểm tối đa 50% × 15.000 = **7.500**, dù khách có 20.000.
4. Khách trả 7.500 + 15.000 ship = **22.500**.
5. Commission 50.000 × 5% = 2.500. Net Amount **47.500**.
6. Sàn 2.500 − 35.000 − 7.500 = **lỗ 40.000**.

b) Khách nhận **22.500** và **7.500 Điểm**. Shop chịu ship hai chiều: **−30.000**. Sàn không còn chịu voucher và Điểm, ship được shop trả lại: **0đ**. Ledger Entry hoàn, chưa gồm phần thu ship của shop:

| Debit | Số tiền | Credit | Số tiền |
|---|---:|---|---:|
| Escrow | 50.000 | Marketing Expense (35.000 + 7.500) | 42.500 |
| Marketing Expense (ship hoàn) | 15.000 | Cash Out cho khách | 22.500 |

### K2

a) Hàng 99.999 − 10.000 = 89.999. Khách trả 89.999 − 5.000 + 30.000 = **114.999**. Commission 4.499,95 làm tròn thành **4.500**. Net Amount **85.499**. Sàn 4.500 − 5.000 = **lỗ 500**.

b)

| Lần | Gross Amount | Điểm hoàn | Ship hoàn | Tiền mặt hoàn |
|---|---:|---:|---:|---:|
| 1 | 29.999 | 1.666 | 0 | 28.333 |
| 2 | 30.000 | 1.667 | 0 | 28.333 |
| 3 | 30.000 | 1.667 | 30.000 | 58.333 |
| **Tổng** | 89.999 | 5.000 | 30.000 | **114.999** |

Đúng bằng số khách đã trả. Lần thứ ba đơn mới được trả hết nên mới hoàn ship. Shop chịu 1 lượt đi và 3 lượt về: **−120.000**. Sàn **0đ**.

Trả ba lần tốn ship hơn cả tiền hàng. Với hàng rẻ, shop nên chọn "Đồng ý hoàn tiền, không cần gửi lại".

### K3

**a) Mã được dùng**

- `SA`: có, cho A3.
- Shop B: `SB1` giảm 20.000, `SB2` giảm 25.000. Mỗi shop một mã nên chọn **`SB2`**.
- `P1`: Eligible Item là A1 + C1 = 800.000, vừa đủ. Giảm 10% = **80.000**.
- `P2`: A3 sau `SA` còn 980.000 < 1.000.000, **không đạt**.
- Shop B: 400.000 ≥ 300.000 nên tự miễn ship, bỏ qua khi áp `F1`.
- `F1`: ship còn lại A 30.000 + C 15.000 = 45.000, giảm tối đa **40.000**.
- Tiền hàng sau voucher 2.275.000, trần Điểm 1.137.500, nên dùng đủ **60.000 Điểm**.

**b) Chia xuống từng dòng**

| Món | Subtotal | Shop Voucher | Platform Voucher | Điểm | Khách trả | Commission |
|---|---:|---:|---:|---:|---:|---:|
| A1 | 300.000 | 0 | 30.000 | 7.120 | 262.880 | 12.000 |
| A2 | 200.000 | 0 | 0 | 5.274 | 194.726 | 10.000 |
| A3 | 1.000.000 | 20.000 | 0 | 25.848 | 954.152 | 58.800 |
| B1 | 250.000 | 25.000 | 0 | 5.934 | 219.066 | 6.750 |
| B2 | 150.000 | 0 | 0 | 3.956 | 146.044 | 4.500 |
| C1 | 500.000 | 0 | 50.000 | 11.868 | 438.132 | 20.000 |
| **Tổng** | 2.400.000 | 45.000 | 80.000 | 60.000 | 2.215.000 | 112.050 |

Điểm làm tròn xuống được 59.998, dư 2đ cộng vào A3. Commission shop B dùng 3%, không dùng 8%. Freeship: A 26.666, C 13.333, dư 1đ cộng vào A thành 26.667.

**c) Ba số**

| | Shop A | Shop B | Shop C | Cả Checkout Session |
|---|---:|---:|---:|---:|
| Khách trả | 1.415.091 | 365.110 | 439.799 | **2.220.000** |
| Net Amount | 1.399.200 | 333.750 | 480.000 | 2.212.950 |
| Commission | 80.800 | 11.250 | 20.000 | 112.050 |
| Platform Voucher | 30.000 | 0 | 50.000 | 80.000 |
| Freeship Voucher | 26.667 | 0 | 13.333 | 40.000 |
| Điểm | 38.242 | 9.890 | 11.868 | 60.000 |
| **Sàn lãi / lỗ** | −14.109 | +1.360 | −55.201 | **−67.950** |

Kiểm: khách 2.220.000 + sàn 180.000 = 2.400.000. Shop 2.212.950 + Commission 112.050 + hãng 75.000 = 2.400.000 ✓

### K4

**a) Trả A3**

Khách nhận **954.152** và **25.848 Điểm**. Không hoàn ship.

| Đơn A | Trước | Sau |
|---|---:|---:|
| Khách đã chi | 1.415.091 | 460.939 |
| Net Amount | 1.399.200 | **448.000** |
| Commission | 80.800 | 22.000 |
| Sàn tài trợ | 94.909 | 69.061 |
| Sàn lãi / lỗ | −14.109 | **−47.061** |

Shop mất 951.200 = 980.000 − 58.800 + 30.000 ship về. Cả Checkout Session sàn lỗ 100.902. Ledger Entry hoàn, chưa gồm phần thu ship của shop:

| Debit | Số tiền | Credit | Số tiền |
|---|---:|---|---:|
| Escrow | 980.000 | Marketing Expense (Điểm) | 25.848 |
| | | Cash Out cho khách | 954.152 |

**b) Trả hết đơn C sau khi nhận**

Khách chỉ trả 15.000 − 13.333 = 1.667 tiền ship, nên nhận 438.132 + 1.667 = **439.799** và **11.868 Điểm**. Shop C chịu 15.000 ship đi và 15.000 ship về: **−30.000**. Khoản ship đi bù lại 13.333 Freeship Voucher và 1.667 sàn vừa hoàn cho khách, nên sàn **0đ** trên đơn C. Ledger Entry hoàn, chưa gồm phần thu ship của shop:

| Debit | Số tiền | Credit | Số tiền |
|---|---:|---|---:|
| Escrow | 500.000 | Marketing Expense (50.000 + 11.868) | 61.868 |
| Marketing Expense (ship hoàn) | 1.667 | Cash Out cho khách | 439.799 |

**c) Hủy đơn C trước khi giao**

Khách nhận **439.799** và **11.868 Điểm**, giống câu b. Khác ở chỗ chưa phát sinh ship, nên shop C và sàn đều **0đ**.

| Debit | Số tiền | Credit | Số tiền |
|---|---:|---|---:|
| Escrow | 500.000 | Marketing Expense (50.000 + 11.868 + 13.333) | 75.201 |
| Shipping Payable | 15.000 | Cash Out cho khách | 439.799 |

Đơn A **không bị tính lại**: A1 vẫn giữ 30.000đ của `P1` dù chỉ còn 300.000đ hàng hợp lệ. Lượt `P1` và `F1` chưa được trả, vì đơn A và B vẫn còn.

**d) Trả B2**

Khách nhận **146.044** và **3.956 Điểm**. Hàng còn lại 250.000 < 300.000, nhưng **không đòi lại** tiền miễn ship. Shop B còn 225.000 − 6.750 − 30.000 ship đi − 30.000 ship về = **158.250**. Sàn 6.750 − 5.934 = **lãi 816** trên đơn B.

### K5

Khách nhận lại **530.000**. Shop không có lỗi nên vẫn nhận **475.000**. Sàn ứng 530.000 và giữ Commission 25.000.

| Hãng đền | Sàn lãi / lỗ |
|---|---:|
| 530.000 | lãi 25.000 |
| 500.000 | 500.000 − 530.000 + 25.000 = **lỗ 5.000** |
| 0 | **lỗ 505.000** |

### K6

Khách chưa trả gì nên **0đ**. Shop **0đ**, nhận lại hàng. Sàn trả ship đi và về: **lỗ 60.000**. Không phải hoàn tiền.

### K7

Không âm. Khách trả **20.000**. Commission 1.000, shop còn 19.000 nên chỉ chịu ship tối đa 19.000 và nhận **0đ**. Sàn bù 11.000 còn thiếu: 1.000 − 11.000 = **lỗ 10.000**.

Nên cảnh báo shop khi cài Seller-paid Shipping cho hàng rẻ.

### K8

a) Kịp. Hạn là 17/03 lúc 09:00.
b) Shop có 48 giờ, tới **18/03 lúc 20:00**. Quá hạn thì hệ thống tự đồng ý, chậm nhất khoảng 15 phút sau.
c) 7 ngày từ lúc được đồng ý: **khoảng 25/03 lúc 20:00**.
d) Yêu cầu đóng, không hoàn tiền. Đơn hoàn tất, Escrow mở khóa và shop được Release.
e) **Không.** Đơn đang có yêu cầu trả hàng nên Escrow bị khóa từ 16/03.

### K9

a) Khách chưa trả nên **không bị thu tiền** và không có tiền mặt để hoàn. Shop không có lỗi nên vẫn nhận **475.000**, ngay khi nhân viên xác nhận. Sàn nạp Escrow bằng khoản đòi hãng:

| Bước | Debit | Credit |
|---|---|---|
| Nạp Escrow | Carrier Claim 530.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Release | Escrow 500.000 | Commission Revenue 25.000 · Vendor Payable 475.000 |

b) Hãng đền 500.000: Debit Bank 500.000 và Carrier Loss 30.000 / Credit Carrier Claim 530.000. Sàn thu 500.000, trả shop 475.000 và hãng 30.000: **lỗ 5.000**. Hãng không đền: **lỗ 505.000**. Giống K5.

### K10

a) Khách trả 500.000 − 50.000 − 20.000 + 30.000 = **460.000**. Khách nhận lại **460.000** và **20.000 Điểm**. Shop vẫn nhận **475.000**, vì voucher sàn và Điểm không làm giảm Net Amount.

| Bước | Debit | Credit |
|---|---|---|
| Tiền vào | Bank 460.000 · Marketing Expense 70.000 | Escrow 500.000 · Shipping Payable 30.000 |
| Hoàn cho khách | Carrier Claim 460.000 | Bank 460.000 |

b) Sàn đã chi 70.000 cho voucher và Điểm.

| Hãng đền | Ledger Entry | Sàn lãi / lỗ |
|---|---|---|
| 530.000 | Bank 530.000 / Carrier Claim 460.000 · Carrier Loss 70.000 | 25.000 − 70.000 + 70.000 = **lãi 25.000** |
| 500.000 | Bank 500.000 / Carrier Claim 460.000 · Carrier Loss 40.000 | 25.000 − 70.000 + 40.000 = **lỗ 5.000** |
| 0 | Carrier Loss 460.000 / Carrier Claim 460.000 | 25.000 − 70.000 − 460.000 = **lỗ 505.000** |

Kiểm dòng đền 500.000: sàn thu 460.000 + 500.000 = 960.000, chi 460.000 hoàn khách + 475.000 shop + 30.000 hãng = 965.000, lỗ 5.000 ✓

### K11

a) Hàng mất do hãng nên tính là **lỗi hãng**, dù lý do trả ban đầu là lỗi shop. Khách trả hết nên nhận **530.000**. Shop không nhận lại được hàng nên giữ **475.000** và không chịu ship chiều về.

b) Gợi ý đòi hãng = tiền hàng 500.000 + ship đi 30.000 + ship về 30.000 = **560.000**. Sàn ứng 530.000 cho khách và vẫn trả hãng 30.000 ship chiều về.

| Hãng đền | Sàn lãi / lỗ |
|---|---:|
| 560.000 | 560.000 − 530.000 − 30.000 + 25.000 = **lãi 25.000** |
| 500.000 | 500.000 − 530.000 − 30.000 + 25.000 = **lỗ 35.000** |
| 0 | **lỗ 535.000** |
