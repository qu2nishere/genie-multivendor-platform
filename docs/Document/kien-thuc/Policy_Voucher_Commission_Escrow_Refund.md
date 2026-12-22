# POLICY VOUCHER, FREESHIP, HOA HỒNG, KÝ QUỸ & HOÀN TIỀN

**Phiên bản:** 2.1 · **Ngày:** 2026-12-22 · **Thay thế:** bản 1.0
**Đọc kèm:** [Policy_Thanh_Toan_Toi_Thieu.md](Policy_Thanh_Toan_Toi_Thieu.md)

Tài liệu chốt cách tính tiền từ lúc khách đặt hàng tới lúc shop nhận tiền hoặc khách được hoàn. Luật nào hệ thống chưa làm được đánh dấu **[Chưa làm]** và gom ở mục 14.

## Mục lục

- **Phần A. Luật tính tiền:** [1. Tóm tắt](#1-tóm-tắt) · [2. Thuật ngữ](#2-thuật-ngữ) · [3. Ai chịu tiền](#3-ai-chịu-tiền) · [4. Voucher giảm tiền hàng](#4-voucher-giảm-tiền-hàng) · [5. Phí ship và freeship](#5-phí-ship-và-freeship) · [6. Điểm và tổng khách trả](#6-điểm-và-tổng-khách-trả) · [7. Hoa hồng và tiền shop nhận](#7-hoa-hồng-và-tiền-shop-nhận) · [8. Làm tròn](#8-làm-tròn)
- **Phần B. Dòng tiền và hoàn tiền:** [9. Tiền đi như thế nào](#9-tiền-đi-như-thế-nào) · [10. Luồng hoàn tiền theo ngày](#10-luồng-hoàn-tiền-theo-ngày) · [11. Cách tính tiền hoàn](#11-cách-tính-tiền-hoàn) · [12. Hoàn tiền mẫu từng bước](#12-hoàn-tiền-mẫu-từng-bước)
- **Phần C. Kiểm thử:** [13. Đề bài](#13-đề-bài) · [14. Việc hệ thống chưa làm](#14-việc-hệ-thống-chưa-làm) · [15. Checklist QA](#15-checklist-qa) · [16. Lời giải](#16-lời-giải)

---

# PHẦN A. LUẬT TÍNH TIỀN

## 1. Tóm tắt

Tính **từ trong ra ngoài: shop trước, sàn sau**.

| Bước | Việc | Tính trên số nào |
|---|---|---|
| 1 | Shop có tự miễn ship không | Tiền hàng của shop **trước** mọi voucher |
| 2 | Voucher Shop | Tiền các món hợp lệ của shop |
| 3 | Voucher Sàn | Tiền các món hợp lệ **sau bước 2** |
| 4 | Voucher freeship sàn | Điều kiện: tiền món hợp lệ **sau bước 3**. Giảm trên phí ship còn lại |
| 5 | Điểm | Tối đa 50% tiền hàng sau bước 3 |
| 6 | Tổng khách trả | Dưới 5.000đ thì khóa VNPay |

## 2. Thuật ngữ

| Từ | Nghĩa |
|---|---|
| **Phiên** | Một lần khách bấm đặt hàng, có thể gồm nhiều shop, chỉ thanh toán một lần |
| **Đơn con** | Phần của một shop trong phiên. Ký quỹ, giao hàng, hoàn tiền tính theo đơn con |
| **Tiền gốc** | Giá bán × số lượng, trước giảm giá |
| **Tiền hàng của shop** | Tiền gốc − voucher Shop. Là số nằm trong ký quỹ |
| **Món hợp lệ** | Món nằm trong phạm vi của voucher và không bị loại trừ |
| **Ký quỹ** | Tiền sàn giữ tới khi đơn hoàn tất |
| **Giải ngân** | Chuyển tiền từ ký quỹ vào ví shop |

## 3. Ai chịu tiền

| Khoản | Ai chịu | Shop bị trừ tiền? |
|---|---|---|
| Voucher Shop | Shop | Có |
| Shop tự miễn ship | Shop | Có |
| Voucher Sàn | Sàn 100% | Không |
| Voucher freeship sàn | Sàn 100% | Không |
| Điểm (1 Điểm = 1đ) | Sàn 100% | Không |
| Ship phát sinh khi trả hàng | Bên có lỗi (mục 11.4) | Có, nếu shop có lỗi |

Không có voucher đồng tài trợ. Sàn luôn chịu trọn voucher của sàn. **[Chưa làm]**

## 4. Voucher giảm tiền hàng

### 4.1. Số mã được dùng trong một phiên

- Mỗi shop: tối đa 1 voucher Shop.
- Cả phiên: tối đa 1 voucher Sàn và 1 voucher freeship sàn.
- Điểm dùng chung được với tất cả.

### 4.2. Phạm vi

- Không chọn gì nghĩa là áp dụng tất cả.
- Chọn danh mục cha thì gồm mọi danh mục con. Chọn danh mục con thì không lan lên cha.
- Loại trừ danh mục cha thì loại luôn mọi danh mục con. Loại trừ danh mục con không ảnh hưởng cha và các nhánh khác.
- **Loại trừ luôn thắng.** Món vừa được chọn vừa bị loại thì bị loại.

| Voucher | iPhone (Điện tử > Điện thoại) | Laptop (Điện tử > Vi tính) | Áo (Thời trang) |
|---|---|---|---|
| Chọn Điện tử | ✅ | ✅ | ❌ |
| Chọn Vi tính | ❌ | ✅ | ❌ |
| Chỉ loại trừ Điện thoại | ❌ | ✅ | ✅ |
| Chọn Điện tử, loại trừ Điện thoại | ❌ | ✅ | ❌ |

### 4.3. Đơn tối thiểu

Chỉ cộng tiền các **món hợp lệ**, không lấy cả đơn. Voucher Shop tính trên tiền gốc. Voucher Sàn tính trên tiền còn lại sau voucher Shop.

### 4.4. Số tiền giảm

- Theo %: `tiền món hợp lệ × %`, không vượt mức giảm tối đa.
- Theo số tiền: đúng số tiền của mã, không vượt tiền món hợp lệ.

### 4.5. Các giới hạn

| Giới hạn | Luật |
|---|---|
| Voucher Shop + voucher Sàn | Tối đa **85%** tiền gốc của từng dòng. Vượt thì cắt voucher Sàn trước. Voucher Shop một mình cũng không được vượt 85% **[Chưa làm phần này]** |
| Tiền hàng còn lại sau voucher và Điểm | Ít nhất 1.000đ mỗi phiên, hoặc bằng tiền hàng nếu hàng rẻ hơn 1.000đ **[Chưa làm]** |

### 4.6. Tự chọn mã

Khách tự chọn thì theo lựa chọn của khách. Khách để hệ thống chọn thì lấy bộ mã có **tổng giảm lớn nhất**, tính cả ship. **[Chưa làm đủ]** Hiện hệ thống chọn voucher Shop trước nên có thể bỏ sót bộ tốt hơn (xem bài D3).

## 5. Phí ship và freeship

### 5.1. Phí ship tính theo kiện

Mỗi shop có một kho. Trong một phiên, các món cùng shop gộp thành **một kiện, tính ship một lần**, không nhân theo số món. Phí thay đổi theo cân nặng, kích thước, giá trị hàng và tuyến giao. Khi dùng phí giả lập hoặc GHN lỗi: 15.000đ cùng tỉnh, 30.000đ khác tỉnh.

### 5.2. Shop tự miễn ship

Có hai cách, không cần mã, shop chịu tiền:

1. **Ngưỡng đơn:** ví dụ miễn ship từ 300.000đ, tính trên tiền gốc của shop, **trước voucher**.
2. **Người bán trả ship:** cài theo sản phẩm. Mọi món mua của shop đó đều phải được cài thì mới miễn.

Đủ cả hai điều kiện vẫn chỉ miễn một lần. Shop chịu tối đa bằng số tiền còn lại sau hoa hồng, nên tiền shop nhận không âm. Phần ship còn thiếu do sàn chịu.

**Shop không được tạo voucher freeship. [Chưa làm]** Lý do: trùng chức năng với hai cách trên, chiếm suất voucher duy nhất của shop, và bị tính như giảm tiền hàng nên làm lệch hoa hồng.

### 5.3. Voucher freeship sàn

| Cấu hình | Luật |
|---|---|
| Phạm vi shop | Toàn sàn (mặc định), chỉ một số shop, hoặc trừ một số shop. **[Chưa làm hai loại sau]** |
| Phạm vi danh mục | Tùy chọn, có loại trừ danh mục và sản phẩm. Không có kiểu "chỉ một số sản phẩm" |
| Mức giảm tối đa | **Bắt buộc [Chưa làm]**, hiện cho phép bỏ trống |
| Đơn tối thiểu, số lượt, lượt mỗi khách, ngân sách, thời gian | Như voucher Sàn |

Thứ tự kiểm tra:

1. Mã còn hạn, còn lượt, còn ngân sách.
2. Shop nằm trong phạm vi. Shop vừa được chọn vừa bị loại thì bị loại.
3. Shop đã tự miễn ship thì bỏ qua shop đó, kể cả tiền hàng của shop đó khi xét đơn tối thiểu. **[Chưa làm phần đơn tối thiểu]**
4. Shop có ít nhất một món thuộc danh mục hợp lệ.
5. Tổng tiền món hợp lệ, sau voucher Shop và Sàn, đạt đơn tối thiểu.
6. Giảm trên phí ship **cả kiện** của các shop đạt điều kiện, chia theo phí ship từng shop.

"Cả kiện" nghĩa là chỉ cần một món hợp lệ thì phí ship của kiện được giảm. Phần vượt mức giảm tối đa khách vẫn trả.

### 5.4. Ngưỡng của shop gặp voucher freeship sàn

Shop miễn ship từ 300.000đ. Voucher sàn cho Điện tử từ 200.000đ, giảm ship tối đa 30.000đ. Ship 30.000đ.

| Giỏ hàng | Ngưỡng shop | Voucher sàn | Ai trả ship |
|---|---|---|---|
| Điện thoại 200.000 + bóp 50.000 | ❌ 250.000 | ✅ | Sàn |
| Điện thoại 200.000 + bóp 100.000 | ✅ 300.000 | Không áp, không mất lượt | Shop |
| Điện thoại 150.000 + bóp 50.000 | ❌ 200.000 | ❌ Điện tử chỉ 150.000 | Khách |

## 6. Điểm và tổng khách trả

- Số Điểm dùng = số nhỏ hơn giữa số dư và **50% tiền hàng sau voucher**.
- Điểm không trừ vào ship, không ảnh hưởng đơn tối thiểu và hoa hồng.

```
Khách trả = tiền gốc − voucher Shop − voucher Sàn − Điểm + phí ship − freeship sàn
```

Tổng cả phiên dưới 5.000đ thì khóa VNPay, khách dùng VietQR hoặc COD. **[Chưa làm]**

## 7. Hoa hồng và tiền shop nhận

```
Tiền hàng của shop = tiền gốc − voucher Shop
Hoa hồng          = tiền hàng của shop × tỷ lệ          (tính từng dòng)
Shop nhận         = tiền hàng của shop − hoa hồng − ship shop chịu
```

Voucher Sàn, freeship sàn và Điểm **không** làm giảm hoa hồng hay tiền shop nhận.

Tỷ lệ lấy theo thứ tự: thỏa thuận riêng của shop → danh mục (không có thì lấy cha gần nhất) → mặc định 5%. Không có tỷ lệ riêng cho từng sản phẩm.

```
Sàn lãi / lỗ trên đơn = hoa hồng − voucher Sàn − freeship sàn − Điểm − phí ship sàn chịu thêm
```

Số này chưa trừ phí cổng thanh toán và chi phí vận hành. "Shop nhận" cũng chưa phải lãi của shop, vì chưa trừ giá vốn.

## 8. Làm tròn

- Mọi số tiền là số nguyên đồng.
- Chia giảm giá xuống từng dòng: làm tròn xuống, phần dư cộng vào dòng có số tiền còn lại lớn nhất. Tổng sau khi chia phải bằng đúng số giảm.
- Voucher Sàn và Điểm chia theo **số tiền còn lại** của dòng ở bước đó, không theo tiền gốc.
- Hoa hồng: làm tròn tới đồng gần nhất, từng dòng.

---

# PHẦN B. DÒNG TIỀN VÀ HOÀN TIỀN

## 9. Tiền đi như thế nào

### 9.1. Các mốc

| Lúc | Tiền ở đâu |
|---|---|
| Khách trả online | Sàn giữ. Ký quỹ ghi tiền hàng của shop, phí ship ghi nợ hãng vận chuyển |
| Đặt COD | Chưa có tiền. Ký quỹ ở trạng thái chờ |
| COD giao xong, đối soát với hãng | Tiền về sàn, ký quỹ mới có tiền |
| Đã giao, trong 7 ngày | Sàn vẫn giữ, khách được yêu cầu trả hàng |
| Khách bấm "Đã nhận hàng", hoặc hết 7 ngày không khiếu nại | Đơn hoàn tất, tiền vào **ví shop**. COD phải đối soát xong mới giải ngân |
| Shop rút tiền | Từ 100.000đ, chuyển về tài khoản ngân hàng của shop |

### 9.2. Bút toán

Lúc tiền vào:

| Nợ | Có |
|---|---|
| Tiền khách trả | Ký quỹ = tiền hàng của shop |
| Chi phí khuyến mãi của sàn = voucher Sàn + freeship sàn + Điểm | Phải trả hãng = phí ship tính cho đơn (0 nếu shop tự miễn) |

Lúc giải ngân:

| Nợ | Có |
|---|---|
| Ký quỹ = tiền hàng của shop | Doanh thu hoa hồng |
| | Phải trả hãng = ship shop chịu |
| | Phải trả shop = shop nhận |

Đẳng thức phải luôn đúng:

```
Khách trả + sàn tài trợ = tiền hàng của shop + phí ship tính cho đơn
```

Hoa hồng chỉ được ghi nhận khi **giải ngân**. Trước đó sàn chưa có doanh thu, nên hoàn tiền trước giải ngân không có bút toán "thu hồi hoa hồng".

## 10. Luồng hoàn tiền theo ngày

### 10.1. Khách trả hàng sau khi nhận

| Bước | Ai làm | Thời hạn | Quá hạn thì sao |
|---|---|---|---|
| 1. Gửi yêu cầu | Khách | **7 ngày** từ lúc giao thành công, chưa bấm "Đã nhận hàng" | Không trả được nữa, đơn hoàn tất, shop được giải ngân |
| 2. Phản hồi | Shop | **48 giờ** | Tự động đồng ý theo phương án khách chọn |
| 2a. Bổ sung bằng chứng (tối đa 1 lần) | Khách | 48 giờ | Đóng yêu cầu, không hoàn. Nộp đúng hạn thì shop có lại 48 giờ |
| 2b. Shop từ chối, khách khiếu nại lên sàn | Khách | 48 giờ | Đóng yêu cầu, không hoàn |
| 3. Giao hàng trả cho hãng | Khách | **7 ngày** từ lúc được đồng ý | Đóng yêu cầu, không hoàn, shop được giải ngân |
| 4. Hàng về kho shop | Hãng | Theo hãng | Shop cũng có thể tự xác nhận đã nhận |
| 5. Hoàn tiền | Sàn | Tạo lệnh ngay sau bước 4 | Lỗi thì nhân viên sàn xử lý |

- Bằng chứng: ít nhất 1 ảnh và 1 video. Riêng "không nhận được hàng" thì không bắt buộc.
- Yêu cầu "chỉ hoàn tiền" được đồng ý thì bỏ qua bước 3 và 4.
- Từ bước 1, ký quỹ của **cả đơn con** bị khóa. Đơn con của shop khác vẫn chạy bình thường.
- Các mốc quá hạn được quét 15 phút một lần, nên có thể trễ tối đa khoảng 15 phút.

### 10.2. Tiền về với khách bằng cách nào

| Khách đã trả bằng | Cách hoàn |
|---|---|
| VNPay | Gọi API hoàn, tiền về nguồn đã thanh toán. Thời gian lên tài khoản tùy ngân hàng |
| VietQR | Nhân viên chuyển khoản, nội dung `TRRF{số}`; khách phải nhập số tài khoản |
| COD | Như VietQR, nhưng phải chờ hãng nộp tiền thu hộ về sàn |

Điểm trả về ví Điểm của khách khi lệnh hoàn thành công.

### 10.3. Các trường hợp khác

| Trường hợp | Khách | Shop | Sàn |
|---|---|---|---|
| Hủy đơn đã thanh toán, trước khi giao | Nhận lại 100% tiền và Điểm, gồm cả ship | 0đ | 0đ, vì chưa phát sinh ship |
| COD giao không thành công, hàng về shop | Không mất gì, vì chưa trả | 0đ, nhận lại hàng | Lỗ 2 lượt ship |
| Hãng làm mất hoặc vỡ | Nhận lại đủ tiền | **Vẫn nhận đủ** | Ứng tiền trước rồi đòi hãng |
| Yêu cầu sau khi đã giải ngân | Không nhận trong bản TLCN | | |

Hoàn sau giải ngân (trừ ví shop, ví âm, trừ kỳ sau) là phần mở rộng, chưa áp dụng.

### 10.4. Lượt voucher

- Hủy một đơn con: trả lượt voucher Shop của đơn đó. Voucher Sàn và freeship chỉ trả lượt khi **mọi** đơn con trong phiên đều hủy.
- Trả hàng sau khi đã giao: **không** trả lại lượt voucher.
- Trả hoặc hủy một phần **không tính lại** voucher của phần còn lại, kể cả khi phần còn lại không đủ đơn tối thiểu hoặc ngưỡng miễn ship. Số đã chốt lúc đặt hàng được giữ nguyên.

## 11. Cách tính tiền hoàn

### 11.1. Tính trước lúc đặt hàng

Khi đặt hàng, mỗi dòng đã lưu sẵn: tiền gốc, voucher Shop, voucher Sàn, Điểm, hoa hồng. Hoàn tiền chỉ **đọc lại** các số này, không tính lại voucher.

### 11.2. Công thức cho phần bị trả

```
Tiền mặt hoàn khách = tiền gốc − voucher Shop − voucher Sàn − Điểm  (của phần trả)
Điểm hoàn khách     = Điểm của phần trả
Shop mất            = tiền gốc − voucher Shop − hoa hồng             (của phần trả)
Sàn mất             = hoa hồng của phần trả
Sàn lấy lại         = voucher Sàn + Điểm của phần trả
```

"Sàn lấy lại" nghĩa là không còn phải tài trợ khoản đó nữa.

### 11.3. Trả một phần số lượng

Dòng mua `n` cái, đã trả `c` cái, nay trả thêm `q` cái. Mỗi khoản `X` lấy:

```
⌊X × (c + q) / n⌋ − ⌊X × c / n⌋
```

Trả làm nhiều lần thì tổng vẫn đúng bằng `X`.

### 11.4. Phí ship: ai có lỗi người đó chịu

**Khách không bao giờ trả ship chiều về**, vì các lý do trả hàng được nhận đều là lỗi hàng hoặc vận chuyển, không có lý do "đổi ý".

| Bên có lỗi | Lý do | Ai chịu ship |
|---|---|---|
| Shop | Sai size / màu, hàng giả, thiếu phụ kiện, không đúng mô tả, hàng lỗi | Shop |
| Hãng vận chuyển | Vỡ khi vận chuyển, không nhận được hàng | Sàn ứng trước, đòi lại hãng |

Có tranh chấp thì theo phán quyết của sàn. Shop im lặng quá 48 giờ thì xét theo lý do khách chọn.

| Tình huống | Ship khách đã trả | Ship chiều đi | Ship chiều về |
|---|---|---|---|
| Trả một phần | Không hoàn | Giữ như lúc đặt | Bên có lỗi |
| Trả hết đơn con (kể cả trả nhiều lần, tính ở lần cuối) | **Hoàn** | Bên có lỗi chịu **toàn bộ phí hãng thu**, gồm cả phần freeship sàn đã trả | Bên có lỗi |
| Hủy trước khi giao | Hoàn | Không phát sinh | Không có |

Tiền ship shop phải chịu được thu theo thứ tự:

1. Trừ vào phần ký quỹ còn lại của đơn đó.
2. Trừ vào số dư ví shop.
3. Còn thiếu thì ghi nợ, trừ vào các lần giải ngân sau. Ví shop không bị âm.

Toàn bộ mục thu ship này **[Chưa làm]**. Hiện hệ thống chỉ tạo vận đơn chiều về, chưa ghi sổ phí và chưa thu của shop.

### 11.5. Bút toán hoàn, trước giải ngân

| Nợ | Có |
|---|---|
| Ký quỹ = tiền hàng của shop ở phần trả | Chi phí khuyến mãi = voucher Sàn + Điểm của phần trả |
| Chi phí khuyến mãi = ship khách được hoàn | Tiền ra = tiền mặt hoàn khách |

Trả một phần thì phần ký quỹ còn lại giải ngân cho shop khi đơn hết 7 ngày.

Thu ship khi shop có lỗi:

| Nợ | Có |
|---|---|
| Ký quỹ còn lại, ví shop hoặc phải thu shop | Phải trả hãng = ship chiều về |
| | Chi phí khuyến mãi = ship chiều đi sàn đã chịu (chỉ khi trả hết) |

Đơn shop tự miễn ship bị trả hết thì ship chiều đi ghi Có "Phải trả hãng", vì khoản này chưa được ghi lúc tiền vào.

## 12. Hoàn tiền mẫu từng bước

**Đơn:** một shop, hoa hồng 5%, ship 30.000đ, thanh toán VNPay. Áo 300.000đ và quần 200.000đ. Voucher Shop giảm 50.000đ, voucher Sàn giảm 45.000đ, dùng 40.500 Điểm.

**Bước 1. Lúc đặt hàng**

| Dòng | Gốc | Voucher Shop | Còn | Voucher Sàn | Điểm | Khách trả | Hoa hồng |
|---|---:|---:|---:|---:|---:|---:|---:|
| Áo | 300.000 | 30.000 | 270.000 | 27.000 | 24.300 | 218.700 | 13.500 |
| Quần | 200.000 | 20.000 | 180.000 | 18.000 | 16.200 | 145.800 | 9.000 |
| **Tổng** | 500.000 | 50.000 | 450.000 | 45.000 | 40.500 | 364.500 | 22.500 |

Khách trả: 364.500 + 30.000 ship = **394.500đ**.

| Nếu không trả hàng | Số tiền |
|---|---:|
| Shop nhận: 450.000 − 22.500 | 427.500 |
| Hãng nhận | 30.000 |
| Sàn: 22.500 − 45.000 − 40.500 | **lỗ 63.000** |

Kiểm: khách 394.500 + sàn tài trợ 85.500 = 480.000 = tiền hàng 450.000 + ship 30.000 ✓

**Bước 2. Khách trả áo vì hàng lỗi (lỗi của shop), chiều về 30.000đ**

| Ngày | Việc | Tiền |
|---|---|---|
| 01/03 | Đặt hàng, trả VNPay | Sàn giữ 394.500 |
| 04/03 10:00 | Giao thành công | Hạn trả hàng: 11/03 10:00 |
| 06/03 09:00 | Khách yêu cầu trả áo | Khóa ký quỹ cả đơn |
| 07/03 15:00 | Shop đồng ý nhận lại hàng | Hạn gửi hàng: 14/03 15:00 |
| 09/03 | Khách giao áo cho hãng | |
| 12/03 | Áo về kho shop, sàn gọi VNPay hoàn | Khách nhận 218.700 và 24.300 Điểm |
| Sau đó | Đơn đã qua 7 ngày, lượt quét kế tiếp giải ngân phần quần, trừ ship chiều về | Shop nhận 171.000 − 30.000 = 141.000 |

**Bước 3. Bút toán hoàn**

| Nợ | Số tiền | Có | Số tiền |
|---|---:|---|---:|
| Ký quỹ | 270.000 | Chi phí khuyến mãi (27.000 + 24.300) | 51.300 |
| | | Tiền ra cho khách | 218.700 |
| **Tổng** | 270.000 | **Tổng** | 270.000 |

Thu ship chiều về: Nợ Ký quỹ 30.000 / Có Phải trả hãng 30.000.

**Bước 4. Ai được, ai mất**

| | Trước khi trả | Sau khi trả áo | Chênh |
|---|---:|---:|---:|
| Khách đã chi (tiền mặt) | 394.500 | 175.800 | −218.700 |
| Shop nhận | 427.500 | 141.000 | −286.500 |
| Hoa hồng sàn | 22.500 | 9.000 | −13.500 |
| Sàn tài trợ | 85.500 | 34.200 | −51.300 |
| **Sàn lãi / lỗ** | −63.000 | **−25.200** | +37.800 |

Ship 30.000đ khách đã trả không được hoàn, vì vẫn giữ quần. Shop mất 256.500đ tiền áo và 30.000đ ship chiều về. Nếu áo hỏng do hãng thì shop vẫn nhận đủ 427.500đ, xem bài K5.

---

# PHẦN C. KIỂM THỬ

## 13. Đề bài

**Quy ước chung**, trừ khi đề ghi khác: hoa hồng 5%, trả VNPay, không tính phí cổng, ship là phí hãng thu cho một chiều. Áp dụng **policy trong tài liệu này**, kể cả phần chưa làm.

Mỗi bài tính: **khách trả**, **shop nhận**, **sàn lãi / lỗ**. Có hoàn tiền thì tính thêm khách nhận lại bao nhiêu và ba bên còn lại bao nhiêu. Trả hàng thì mặc định là **lỗi của shop**, và ship chiều về bằng chiều đi. Shop ra số âm nghĩa là shop phải trả thêm.

### 13.1. Bài thường

**D1. Đơn đơn giản.** Hàng 500.000đ, ship 30.000đ, không mã.
a) Tính ba số. b) Khách trả lại toàn bộ sau khi nhận. Chiều về cũng 30.000đ.

**D2. Shop tự miễn ship.** Shop miễn ship từ 300.000đ. Hàng 350.000đ, voucher Shop giảm 60.000đ, ship 30.000đ.
a) Sau voucher chỉ còn 290.000đ, có mất miễn ship không? Tính ba số. b) Khách trả hết hàng, chiều về 30.000đ.

**D3. Ngưỡng shop gặp voucher freeship sàn.** Điện thoại 200.000đ (hoa hồng 4%) và bóp 50.000đ (8%), cùng shop, ship 30.000đ. Shop miễn ship từ 300.000đ. Voucher freeship sàn cho Điện tử từ 200.000đ, giảm tối đa 30.000đ.
a) Tính ba số. b) Khách dùng thêm voucher Shop giảm 10.000đ cho điện thoại. Lợi hay thiệt? c) Từ câu a, khách trả lại bóp.

**D4. Đơn nhỏ và VNPay.** Ship 15.000đ, voucher freeship sàn giảm tối đa 15.000đ, không đơn tối thiểu.
a) Hàng 20.000đ, voucher Shop giảm 16.000đ. Trả VNPay được không? b) Hàng 6.000đ, khách có 3.000 Điểm và muốn dùng hết. Làm sao trả được VNPay?

### 13.2. Bài khó

**K1. Đụng trần 85%.** Hàng 100.000đ, ship 15.000đ. Voucher Shop giảm 50.000đ, voucher Sàn giảm 50.000đ, khách có 20.000 Điểm.
a) Tính ba số. b) Khách trả hết hàng, chiều về 15.000đ.

**K2. Số lẻ, trả ba lần.** Mua 3 cái giá 33.333đ, ship 30.000đ. Voucher Shop giảm 10.000đ, dùng 5.000 Điểm.
a) Tính ba số. b) Khách trả từng cái một, thành ba yêu cầu, đều trong 7 ngày. Mỗi lần nhận lại bao nhiêu?

**K3. Đơn ác mộng.** Một phiên, ba shop:

| Món | Shop | Giá | Danh mục | Hoa hồng danh mục |
|---|---|---:|---|---:|
| A1 | A | 300.000 | Điện tử > Điện thoại | 4% |
| A2 | A | 200.000 | Điện tử > Vi tính | 5% |
| A3 | A | 1.000.000 | Mẹ & Bé | 6% |
| B1 | B | 250.000 | Thời trang > Nam | 8% |
| B2 | B | 150.000 | Thời trang > Nữ | 8% |
| C1 | C | 500.000 | Điện tử > Điện thoại | 4% |

- Ship: A 30.000đ, B 30.000đ, C 15.000đ. Shop B miễn ship từ 300.000đ và có thỏa thuận hoa hồng riêng 3%.
- Voucher shop A: `SA` giảm 20.000đ cho Mẹ & Bé.
- Voucher shop B: `SB1` giảm 20.000đ cho Thời trang, loại trừ Nữ. `SB2` giảm 10% cho Thời trang > Nam, tối đa 30.000đ.
- Voucher Sàn: `P1` giảm 10%, tối đa 100.000đ, đơn từ 800.000đ, chọn Điện tử, loại trừ Vi tính. `P2` giảm 50.000đ, đơn từ 1.000.000đ, cho Mẹ & Bé.
- Freeship sàn `F1`: toàn sàn, đơn từ 500.000đ, tối đa 40.000đ.
- Khách có 60.000 Điểm và dùng hết.

a) Mã nào được dùng, vì sao? b) Chia giảm giá xuống từng dòng. c) Tính ba số cho từng shop và cả phiên.

**K4. Hoàn tiền từ K3.** Mỗi câu độc lập, đều bắt đầu từ kết quả K3.
a) Trả A3, có gửi lại hàng. b) Trả hết đơn C sau khi nhận. c) Hủy đơn C trước khi giao. Đơn A có bị tính lại `P1` không? d) Trả B2. Shop B có đòi lại được tiền miễn ship không?

**K5. Hãng làm vỡ hàng.** Đơn như D1. Sàn kết luận lỗi do hãng, hoàn đủ cho khách. Sàn lãi / lỗ bao nhiêu nếu hãng đền 500.000đ? Nếu hãng không đền?

**K6. COD bị từ chối nhận.** Hàng 500.000đ, ship 30.000đ mỗi chiều, hàng quay về shop. Ai mất tiền?

**K7. Hàng rẻ, shop chịu ship.** Hàng 20.000đ, cài "Người bán trả ship", ship 30.000đ. Shop có bị âm tiền không?

**K8. Bài về ngày.** Đơn giao thành công 10/03 lúc 09:00. Khách yêu cầu trả hàng và hoàn tiền 16/03 lúc 20:00. Shop im lặng.
a) Yêu cầu có kịp hạn không? b) Chuyện gì xảy ra, vào lúc nào? c) Hạn cuối gửi hàng? d) Khách không gửi hàng thì sao? e) Ngày 17/03 đơn có tự hoàn tất và giải ngân không?

## 14. Việc hệ thống chưa làm

| # | Việc | Mục |
|---|---|---|
| 1 | Khóa VNPay dưới 5.000đ | 6 |
| 2 | Trần 85% cho cả voucher Shop; tiền hàng còn lại ít nhất 1.000đ | 4.5 |
| 3 | Bỏ voucher đồng tài trợ (hiện lưu tỷ lệ chia nhưng sàn vẫn chịu hết) | 3 |
| 4 | Cấm voucher freeship của shop (hiện vẫn tạo được, có mã mẫu `TECHSHIP25`) | 5.2 |
| 5 | Bắt buộc mức giảm tối đa cho freeship sàn | 5.3 |
| 6 | Không cộng hàng của shop đã tự miễn ship vào đơn tối thiểu freeship | 5.3 |
| 7 | Hủy trước khi giao: xóa khoản phải trả hãng. Hiện sổ vẫn ghi như đã giao, sàn bị ghi lỗ phí ship | 10.3 |
| 8 | Thu ship của bên có lỗi khi trả hàng: ghi sổ hai chiều, trừ ký quỹ → ví → nợ. Ghi sổ phần ship vượt mức shop chịu | 5.2, 11.4 |
| 9 | Tự chọn bộ mã tốt nhất tính gộp cả ship | 4.6 |
| 10 | Freeship sàn chọn hoặc loại trừ shop | 5.3 |

## 15. Checklist QA

**Voucher**
- [ ] Danh mục cha gồm con, con không lan lên cha; loại trừ luôn thắng.
- [ ] Đơn tối thiểu chỉ cộng món hợp lệ; voucher Sàn tính sau voucher Shop.
- [ ] Shop + Sàn ≤ 85% mỗi dòng; Điểm ≤ 50%; tiền hàng còn lại ≥ 1.000đ.
- [ ] Hết lượt, hết ngân sách, hết hạn đều bị từ chối.

**Freeship**
- [ ] Một shop một phí ship, không nhân theo số món.
- [ ] Ngưỡng shop tính trước voucher; đã miễn ship thì mã sàn không áp và không mất lượt.
- [ ] Một món hợp lệ thì giảm ship cả kiện, không vượt mức tối đa.
- [ ] Shop không tạo được voucher freeship.

**Ký quỹ**
- [ ] Khách trả + sàn tài trợ = tiền hàng của shop + phí ship.
- [ ] Mọi bút toán có tổng Nợ = tổng Có; ký quỹ về 0 sau giải ngân.
- [ ] Tiền giải ngân và số dư ví shop không âm; ship còn thiếu ghi thành nợ riêng.

**Hoàn tiền**
- [ ] Đúng các mốc 7 ngày, 48 giờ, 7 ngày; quá hạn xử lý đúng bảng 10.1.
- [ ] Trả nhiều lần cộng lại đúng bằng số đã trả, không lệch 1đ.
- [ ] Trả một phần không hoàn ship; trả hết mới hoàn.
- [ ] Shop có lỗi thì shop chịu ship; hãng có lỗi thì shop không bị trừ.
- [ ] Trả một phần không tính lại voucher, freeship của phần còn lại.
- [ ] Hoàn hai lần cùng một yêu cầu không xảy ra.
- [ ] Hủy trước khi giao: khách nhận 100%, sàn không lỗ ship.

---

## 16. Lời giải

> Giải xong phần 13 rồi hãy xem 😄

### D1

a) Khách trả **530.000**. Shop nhận 500.000 − 25.000 = **475.000**. Sàn **lãi 25.000**.

b) Trả hết nên hoàn cả ship: khách nhận **530.000**. Shop không có tiền hàng, nhận lại hàng và chịu ship hai chiều: **−60.000**. Sàn mất hoa hồng, ship được shop trả lại: **0đ**.

| Nợ | Số tiền | Có | Số tiền |
|---|---:|---|---:|
| Ký quỹ | 500.000 | Tiền ra cho khách | 530.000 |
| Chi phí khuyến mãi (ship hoàn) | 30.000 | | |
| Phải thu shop | 60.000 | Chi phí khuyến mãi (ship đi) | 30.000 |
| | | Phải trả hãng (ship về) | 30.000 |
| **Tổng** | 590.000 | **Tổng** | 590.000 |

### D2

a) Không mất, vì ngưỡng tính trước voucher: 350.000 ≥ 300.000. Khách trả **290.000**. Hoa hồng 290.000 × 5% = 14.500. Shop nhận 290.000 − 14.500 − 30.000 = **245.500**. Sàn **lãi 14.500**.

b) Khách nhận lại **290.000**. Shop chịu ship hai chiều: **−60.000**. Sàn **0đ**.

### D3

a) Cả đơn 250.000 < 300.000 nên shop không miễn ship. Điện tử 200.000 vừa đủ, sàn trả ship 30.000. Khách trả **250.000**. Hoa hồng 8.000 + 4.000 = 12.000, shop nhận **238.000**. Sàn 12.000 − 30.000 = **lỗ 18.000**.

b) **Thiệt.** Điện thoại còn 190.000 < 200.000 nên rớt mã freeship. Khách trả 240.000 + 30.000 = **270.000**, đắt hơn 20.000. Shop nhận 240.000 − 11.600 = 228.400, sàn lãi 11.600. Nếu để hệ thống tự chọn, bộ mã đúng là câu a.

c) Khách nhận **50.000**, không hoàn ship vì vẫn giữ điện thoại, và trước đó khách cũng không trả ship. Shop còn 200.000 − 8.000 − 30.000 ship về = **162.000**. Sàn 8.000 − 30.000 freeship chiều đi = **lỗ 22.000**.

### D4

a) Voucher Shop bằng 80%, chưa tới trần 85%. Khách trả 4.000 + 0 ship = **4.000**, dưới 5.000 nên **khóa VNPay**, dùng VietQR hoặc COD. Shop nhận 4.000 − 200 = **3.800**. Sàn 200 − 15.000 = **lỗ 14.800**.

b) Dùng 3.000 Điểm (đúng 50%) thì khách trả **3.000**, khóa VNPay. **Dùng bớt 2.000 Điểm**, chỉ còn 1.000 Điểm: khách trả **5.000**, mở VNPay. Shop nhận 6.000 − 300 = **5.700**. Sàn 300 − 15.000 − 1.000 = **lỗ 15.700**.

### K1

a)

1. Voucher Shop: 50.000, còn 50.000.
2. Voucher Sàn muốn giảm 50.000, nhưng trần là 85.000 − 50.000 = **35.000**. Còn 15.000.
3. Điểm tối đa 50% × 15.000 = **7.500**, dù khách có 20.000.
4. Khách trả 7.500 + 15.000 ship = **22.500**.
5. Hoa hồng 50.000 × 5% = 2.500. Shop nhận **47.500**.
6. Sàn 2.500 − 35.000 − 7.500 = **lỗ 40.000**.

b) Khách nhận **22.500** và **7.500 Điểm**. Shop chịu ship hai chiều: **−30.000**. Sàn không còn chịu voucher và Điểm, ship được shop trả lại: **0đ**. Bút toán hoàn, chưa gồm phần thu ship của shop:

| Nợ | Số tiền | Có | Số tiền |
|---|---:|---|---:|
| Ký quỹ | 50.000 | Chi phí khuyến mãi (35.000 + 7.500) | 42.500 |
| Chi phí khuyến mãi (ship hoàn) | 15.000 | Tiền ra cho khách | 22.500 |

### K2

a) Hàng 99.999 − 10.000 = 89.999. Khách trả 89.999 − 5.000 + 30.000 = **114.999**. Hoa hồng 4.499,95 làm tròn thành **4.500**. Shop nhận **85.499**. Sàn 4.500 − 5.000 = **lỗ 500**.

b)

| Lần | Tiền hàng của shop | Điểm hoàn | Ship hoàn | Tiền mặt hoàn |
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
- `P1`: món hợp lệ là A1 + C1 = 800.000, vừa đủ. Giảm 10% = **80.000**.
- `P2`: A3 sau `SA` còn 980.000 < 1.000.000, **không đạt**.
- Shop B: 400.000 ≥ 300.000 nên tự miễn ship, bỏ qua khi áp `F1`.
- `F1`: ship còn lại A 30.000 + C 15.000 = 45.000, giảm tối đa **40.000**.
- Tiền hàng sau voucher 2.275.000, trần Điểm 1.137.500, nên dùng đủ **60.000 Điểm**.

**b) Chia xuống từng dòng**

| Món | Gốc | Voucher Shop | Voucher Sàn | Điểm | Khách trả | Hoa hồng |
|---|---:|---:|---:|---:|---:|---:|
| A1 | 300.000 | 0 | 30.000 | 7.120 | 262.880 | 12.000 |
| A2 | 200.000 | 0 | 0 | 5.274 | 194.726 | 10.000 |
| A3 | 1.000.000 | 20.000 | 0 | 25.848 | 954.152 | 58.800 |
| B1 | 250.000 | 25.000 | 0 | 5.934 | 219.066 | 6.750 |
| B2 | 150.000 | 0 | 0 | 3.956 | 146.044 | 4.500 |
| C1 | 500.000 | 0 | 50.000 | 11.868 | 438.132 | 20.000 |
| **Tổng** | 2.400.000 | 45.000 | 80.000 | 60.000 | 2.215.000 | 112.050 |

Điểm làm tròn xuống được 59.998, dư 2đ cộng vào A3. Hoa hồng shop B dùng 3%, không dùng 8%. Freeship: A 26.666, C 13.333, dư 1đ cộng vào A thành 26.667.

**c) Ba số**

| | Shop A | Shop B | Shop C | Cả phiên |
|---|---:|---:|---:|---:|
| Khách trả | 1.415.091 | 365.110 | 439.799 | **2.220.000** |
| Shop nhận | 1.399.200 | 333.750 | 480.000 | 2.212.950 |
| Hoa hồng | 80.800 | 11.250 | 20.000 | 112.050 |
| Voucher Sàn | 30.000 | 0 | 50.000 | 80.000 |
| Freeship sàn | 26.667 | 0 | 13.333 | 40.000 |
| Điểm | 38.242 | 9.890 | 11.868 | 60.000 |
| **Sàn lãi / lỗ** | −14.109 | +1.360 | −55.201 | **−67.950** |

Kiểm: khách 2.220.000 + sàn 180.000 = 2.400.000. Shop 2.212.950 + hoa hồng 112.050 + hãng 75.000 = 2.400.000 ✓

### K4

**a) Trả A3**

Khách nhận **954.152** và **25.848 Điểm**. Không hoàn ship.

| Đơn A | Trước | Sau |
|---|---:|---:|
| Khách đã chi | 1.415.091 | 460.939 |
| Shop nhận | 1.399.200 | **448.000** |
| Hoa hồng | 80.800 | 22.000 |
| Sàn tài trợ | 94.909 | 69.061 |
| Sàn lãi / lỗ | −14.109 | **−47.061** |

Shop mất 951.200 = 980.000 − 58.800 + 30.000 ship về. Cả phiên sàn lỗ 100.902. Bút toán hoàn, chưa gồm phần thu ship của shop:

| Nợ | Số tiền | Có | Số tiền |
|---|---:|---|---:|
| Ký quỹ | 980.000 | Chi phí khuyến mãi (Điểm) | 25.848 |
| | | Tiền ra cho khách | 954.152 |

**b) Trả hết đơn C sau khi nhận**

Khách chỉ trả 15.000 − 13.333 = 1.667 tiền ship, nên nhận 438.132 + 1.667 = **439.799** và **11.868 Điểm**. Shop C chịu 15.000 ship đi và 15.000 ship về: **−30.000**. Khoản ship đi bù lại 13.333 freeship và 1.667 sàn vừa hoàn cho khách, nên sàn **0đ** trên đơn C. Bút toán hoàn, chưa gồm phần thu ship của shop:

| Nợ | Số tiền | Có | Số tiền |
|---|---:|---|---:|
| Ký quỹ | 500.000 | Chi phí khuyến mãi (50.000 + 11.868) | 61.868 |
| Chi phí khuyến mãi (ship hoàn) | 1.667 | Tiền ra cho khách | 439.799 |

**c) Hủy đơn C trước khi giao**

Khách nhận **439.799** và **11.868 Điểm**, giống câu b. Khác ở chỗ chưa phát sinh ship, nên shop C và sàn đều **0đ**.

| Nợ | Số tiền | Có | Số tiền |
|---|---:|---|---:|
| Ký quỹ | 500.000 | Chi phí khuyến mãi (50.000 + 11.868 + 13.333) | 75.201 |
| Phải trả hãng | 15.000 | Tiền ra cho khách | 439.799 |

Đơn A **không bị tính lại**: A1 vẫn giữ 30.000đ của `P1` dù chỉ còn 300.000đ hàng hợp lệ. Lượt `P1` và `F1` chưa được trả, vì đơn A và B vẫn còn.

**d) Trả B2**

Khách nhận **146.044** và **3.956 Điểm**. Hàng còn lại 250.000 < 300.000, nhưng **không đòi lại** tiền miễn ship. Shop B còn 225.000 − 6.750 − 30.000 ship đi − 30.000 ship về = **158.250**. Sàn 6.750 − 5.934 = **lãi 816** trên đơn B.

### K5

Khách nhận lại **530.000**. Shop không có lỗi nên vẫn nhận **475.000**. Sàn ứng 530.000 và giữ hoa hồng 25.000.

| Hãng đền | Sàn lãi / lỗ |
|---|---:|
| 530.000 | lãi 25.000 |
| 500.000 | 500.000 − 530.000 + 25.000 = **lỗ 5.000** |
| 0 | **lỗ 505.000** |

### K6

Khách chưa trả gì nên **0đ**. Shop **0đ**, nhận lại hàng. Sàn trả ship đi và về: **lỗ 60.000**. Không phải hoàn tiền.

### K7

Không âm. Khách trả **20.000**. Hoa hồng 1.000, shop còn 19.000 nên chỉ chịu ship tối đa 19.000 và nhận **0đ**. Sàn bù 11.000 còn thiếu: 1.000 − 11.000 = **lỗ 10.000**.

Nên cảnh báo shop khi cài "Người bán trả ship" cho hàng rẻ.

### K8

a) Kịp. Hạn là 17/03 lúc 09:00.
b) Shop có 48 giờ, tới **18/03 lúc 20:00**. Quá hạn thì hệ thống tự đồng ý, chậm nhất khoảng 15 phút sau.
c) 7 ngày từ lúc được đồng ý: **khoảng 25/03 lúc 20:00**.
d) Yêu cầu đóng, không hoàn tiền. Đơn hoàn tất, ký quỹ mở khóa và shop được giải ngân.
e) **Không.** Đơn đang có yêu cầu trả hàng nên ký quỹ bị khóa từ 16/03.
