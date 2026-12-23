# PLAN GIAO DIỆN

| | |
|---|---|
| **Ngày lập** | 2026-12-23 |
| **Nguồn chuẩn** | [TECH_STACK_VA_QUY_UOC.md](../../../docs/Document/kien-thuc/TECH_STACK_VA_QUY_UOC.md) mục 5, ADR [0001](../../../docs/adr/0001-web-chin-theme-storefront.md), [0002](../../../docs/adr/0002-web-css-lai-tailwind-va-lop-tr.md) |
| **Theo dõi** | [progress_giao_dien.md](./progress_giao_dien.md) |
| **Mục lục bộ plan** | [README.md](./README.md) |
| **Phạm vi** | `web`: storefront, Seller Center, Admin |
| **Ngoài phạm vi** | Thiết kế lại giao diện, thêm thư viện giao diện, thêm theme |
| **Tổng** | 52 task, 9 giai đoạn, 9 PR |
| **Trạng thái** | Đã chốt mục 4 theo đề xuất (2026-12-23), chưa làm |

Viết tắt: `UI/` = `web/src/shared/ui/` · `FE/` = `web/src/features/`.

## 1. Tóm tắt

| # | Lỗi | Thấy ở đâu | Giai đoạn |
|---|---|---|---|
| 1 | Danh sách thả xuống bị cắt, không tự mở lên trên khi sát đáy, không cuộn theo mục đang chọn | Flash Sale của shop, form banner, đề xuất danh mục, ví, mở shop, Tổng quan Admin; `Select` dùng ở khoảng 33 file | U01 |
| 2 | Bấm Esc là đóng hộp thoại, **mất hết dữ liệu đang nhập**. Bấm Esc để đóng danh sách cũng đóng luôn hộp thoại | Đã gặp ở banner, danh mục, nhân viên, tất toán | U02 |
| 3 | Ô ngày mỗi màn một kiểu, đa số không chặn ngày đã qua hay ngày kết thúc trước ngày bắt đầu | 8 màn hình | U03 |
| 4 | Bảng chỉ tải 50 đến 100 dòng đầu, không báo còn nữa | Khoảng 16 danh sách | U04 |
| 5 | Thiếu bộ lọc dù backend đã có | Sổ cái, đòi hãng, tất toán, đơn của shop | U05 |
| 6 | Lỗi bố cục | Thẻ sản phẩm, banner, Flash Sale, voucher, sổ địa chỉ, đầu trang Seller | U06 |
| 7 | Bảng trống không có câu báo; chữ và số sai | Rút tiền, đối soát COD, Tổng quan, trang mở shop | U07 |
| 8 | Không có test nào bắt được các lỗi trên | | U08 |

**Đã soát và đúng:** khoảng 70 trang ở 1280 và 360 px không có lỗi JavaScript, không trang nào tràn ngang cả trang. Danh sách sản phẩm và đơn hàng của shop, hàng chờ duyệt sản phẩm đã có phân trang.

| Giai đoạn | Nội dung | Phụ thuộc |
|---|---|---|
| U00 | Chụp ảnh hiện trạng, viết ADR | |
| U01 | Danh sách thả xuống | U00 |
| U02 | Hộp thoại không làm mất dữ liệu | U01 |
| U03 | Ô ngày dùng chung | |
| U04 | Phân trang | |
| U05 | Bộ lọc | U03, U04, N08 |
| U06 | Bố cục | |
| U07 | Bảng trống, chữ và số | |
| U08 | Test chống lỗi quay lại, nghiệm thu | Tất cả |

## 2. Nguyên nhân trong code

### 2.1 Danh sách thả xuống

[Select.tsx](../../../web/src/shared/ui/Select.tsx) vẽ danh sách ngay bên trong khung chứa nó. Khung có `overflow` (hộp thoại, `.dash-sheet--flush`) sẽ cắt phần thò ra. Nếu đưa ra ngoài mà giữ lớp `z-dropdown` (400) thì lại nằm dưới hộp thoại (900).

Còn 4 ô `<select>` của trình duyệt: ba ô đổi ngôn ngữ ở `AdminLayout.tsx:206`, `SellerLayout.tsx:142`, `AuthTools.tsx:11`, và `DashboardPage.tsx:446` chưa có nhãn cho trình đọc màn hình.

### 2.2 Hộp thoại

[Modal.tsx](../../../web/src/shared/ui/Modal.tsx) nghe phím Esc trên cả trang và luôn đóng, không xét `dismissible`. `Select` chỉ gọi `preventDefault()`, mà hộp thoại không xem cờ này.

### 2.3 Danh sách bị cắt ngắn

| Màn hình | Số dòng đang tải | Chỗ sửa |
|---|---:|---|
| Rút tiền; đối soát COD | 50 | `FE/admin-finance/infrastructure/finance.api.ts:75, 317` |
| Giao dịch ngân hàng; tất toán | 100 | `bank.api.ts:24`, `settlement.api.ts:86` |
| Khiếu nại; đòi hãng; lệnh hoàn | 50; 100; 100 | `FE/admin-disputes/infrastructure/` |
| Voucher sàn; banner | 50; 60 | `FE/admin-marketing/infrastructure/marketing.api.ts:95, 319` |
| Nhân viên; người dùng | 60 | `FE/admin-system/infrastructure/system.api.ts:107, 258` |
| Báo cáo đánh giá | 50 | `FE/admin-moderation/infrastructure/review.api.ts:45` |
| Trả hàng, voucher, đánh giá của shop | 50 | `refund.api.ts:47`, `promo.api.ts:209`, `review.api.ts:140` |
| Voucher, Điểm, yêu thích, theo dõi của khách | 50 | Dạng tải thêm bằng con trỏ |

Backend của các API này đều đã nhận `page`, `size` hoặc con trỏ. `TablePager` và `Pagination` cũng có sẵn.

### 2.4 Bố cục

| Lỗi | Chỗ |
|---|---|
| Nhãn shop đè lên tên shop và "Miễn phí vận chuyển" | `FE/product/ui/ProductGrid.tsx:44-52` |
| Bảng banner rộng tối thiểu 900 px; ở 360 px chỉ còn thấy cột nút | `FE/admin-marketing/ui/BannersPage.tsx` |
| Hai ô ngày giờ tràn 94 px ở khổ 360 | `FlashSalePage.tsx:116` |
| Nút chọn loại voucher bị ép dẹt | `VoucherFormModal.tsx:266-276` |
| Đầu sổ địa chỉ bị ép ở khổ 360 | `FE/account/ui/address/AddressPanel.tsx` |
| Đầu trang và menu Seller chiếm khoảng nửa màn hình điện thoại | `web/src/app/seller/SellerLayout.tsx` |
| Biểu tượng nút tải ảnh lệch trái | `PlatformNotificationsPage.tsx:313` |

## 3. Thiết kế sau khi sửa

### 3.1 Lớp nổi dùng chung

Một hook `useFloating` ở `web/src/shared/hooks`, dùng cho `Select` và `Popover`:

- Vẽ vào cuối `<body>` để không khung nào cắt được. Theme đặt ở thẻ `<html>` nên màu vẫn đúng.
- Thêm biến `--z-popover: 950`: trên hộp thoại (900), dưới thông báo (1000).
- Tính vị trí theo nút bấm. Bên dưới không đủ chỗ thì mở lên trên; cả hai phía đều chật thì giới hạn chiều cao và cho cuộn.
- Cập nhật khi cuộn hoặc đổi cỡ. Nút bấm ra khỏi vùng nhìn thấy thì đóng.
- Mục đang chọn luôn nằm trong vùng nhìn thấy.
- Bấm vào danh sách không bị hiểu là "bấm ra ngoài", cũng không đóng hộp thoại.

### 3.2 Phím Esc và dữ liệu đang nhập

| Tình huống | Kết quả |
|---|---|
| Danh sách hoặc bảng nhỏ đang mở | Chỉ đóng thứ đó |
| Hai hộp thoại chồng nhau | Chỉ đóng hộp trên cùng |
| Form chưa sửa gì | Đóng |
| Form đã sửa; bấm Esc, X, Hủy hay nền | Hỏi "Bỏ các thay đổi?", nút mặc định là "Tiếp tục sửa" |
| Đang gửi dữ liệu | Không đóng |

`Modal` thêm hai thuộc tính `dirty` và `busy`; phần hỏi lại nằm trong `Modal` để không phải viết ở từng màn. Màn hình đang dùng `dismissible={!isDirty}` chuyển sang `dirty={isDirty}`.

### 3.3 Ô ngày

`DateField`, `DateTimeField`, `DateRangeField` ở `UI/`, bên trong vẫn là ô ngày của trình duyệt. Có nhãn, câu lỗi, `min`, `max`. Khoảng ngày xếp dọc ở khổ hẹp.

| Form | Ràng buộc |
|---|---|
| Voucher, Flash Sale, banner khi tạo | Bắt đầu từ hiện tại; kết thúc sau bắt đầu |
| Hạn đăng ký Flash Sale | Trước giờ bắt đầu |
| Thông báo hẹn giờ | Theo khoảng chờ tối thiểu của backend |
| Sửa mục đang chạy | Không ép ngày bắt đầu; ngày kết thúc phải ở tương lai |
| Bộ lọc báo cáo | Không quá hôm nay; "đến" không trước "từ" |
| Ngày sinh | Không quá hôm nay |

Thuộc tính `min` chỉ là gợi ý của trình duyệt, nên schema `zod` vẫn phải kiểm và backend vẫn là chốt cuối.

### 3.4 Phân trang và bộ lọc

- Bảng quản trị: `TablePager`, 20 dòng một trang. Danh sách của khách: nút "Xem thêm".
- Trang và bộ lọc nằm trên URL, tải lại hay gửi đường dẫn vẫn giữ nguyên. Đổi bộ lọc thì về trang 1.
- Số trên các tab lấy từ `summary` của API, không đếm số dòng đang hiện.
- Duyệt xong dòng cuối của trang cuối thì lùi về trang trước.

| Màn hình | Bộ lọc thêm |
|---|---|
| Sổ cái Admin | Từ ngày, đến ngày; file xuất ra dùng cùng bộ lọc |
| Đơn hàng của shop | Hôm nay, 7 ngày, 30 ngày, tự chọn (cần N08) |
| Đòi hãng | Loại, hãng vận chuyển |
| Tất toán | Loại, trạng thái |

Kiểu chọn khoảng ngày lấy theo màn Nhật ký hệ thống.

### 3.5 Chữ và số

| Chỗ | Hiện tại | Sửa thành |
|---|---|---|
| Trang mở shop | "2,8tr+ Người bán" | Bỏ, vì không có số liệu; thay bằng "7 ngày: tiền về ví sau khi giao" |
| Trang mở shop | "5% Hoa hồng từ" | "3,5–8%: hoa hồng theo ngành hàng" |
| Tổng quan Admin | "(5% trên GMV)" | Tính tỷ lệ thật từ hoa hồng và GMV của kỳ; GMV bằng 0 thì ẩn |
| Đơn chờ thanh toán | "Genie đang giữ tiền" | "Chưa thanh toán", vì chưa có đồng nào được giữ |
| Nhật ký hệ thống | Thiếu nhãn vai trò shop | Đủ nhãn mọi vai trò, vi và en |
| Phân tích của shop | Tỷ lệ chuyển đổi trên 100% | Có đơn mà lượt xem ít hơn thì hiện "—" kèm chú thích |

## 4. Quyết định đã chốt

| # | Câu hỏi | Chốt | Đã cân nhắc |
|---|---|---|---|
| QU1 | Tự viết phần định vị hay thêm thư viện? | Tự viết hook nhỏ, có test | `@floating-ui`: tốt nhưng thêm phụ thuộc cho nhu cầu đơn giản |
| QU2 | Lịch chọn ngày tự vẽ? | Dùng ô của trình duyệt trong khung chung | Lịch tự vẽ: đẹp đều hơn nhưng nhiều việc về bàn phím và điện thoại |
| QU3 | Bốn ô `<select>` của trình duyệt | Ba ô ngôn ngữ giữ nguyên, thêm kiểu dáng chung; ô ở Tổng quan đổi sang `Select` | Đổi hết: chọn ngôn ngữ trên điện thoại bằng ô gốc tiện hơn |
| QU4 | Form đã sửa mà bấm Esc | Hỏi lại | Chặn hẳn Esc: người dùng bàn phím không thoát được |
| QU5 | Phân trang kiểu nào? | Số trang cho bảng quản trị, "Xem thêm" cho khách | Cuộn vô hạn: khó quay lại dòng cũ |
| QU6 | Bảng rộng ở điện thoại | Chuyển thành thẻ cho banner; bảng khác cuộn ngang, không ghim cột nút dưới 640 px | Thẻ cho mọi bảng: quá nhiều việc cho màn ít dùng trên điện thoại |

## 5. Công việc

### U00. Hiện trạng và ADR

**Nhánh** `docs/floating-layer-adr` · **PR** `docs(web): record floating layer decision`

- **U00.01** Chụp ảnh các lỗi ở mục 1 tại 360, 768 và 1280 px để so sau khi sửa.
- **U00.02** Lập danh sách mọi chỗ dùng `Select`, `Popover`, `Modal`, ô ngày, kèm cột đã kiểm.
- **U00.03** Viết ADR 0012: lớp nổi vẽ vào `<body>`, thứ tự lớp, vì sao không thêm thư viện.

**Xong khi:** có danh sách màn hình để tick và ADR đã vào mục lục.

### U01. Danh sách thả xuống

**Nhánh** `bugfix/floating-select` · **PR** `fix(web): keep dropdowns from being clipped`

- **U01.01** Hàm thuần tính vị trí và test: đủ chỗ, sát đáy, sát phải, cả hai phía đều chật.
- **U01.02** Hook `useFloating` và biến `--z-popover`.
- **U01.03** `Select` dùng hook; giữ nguyên thuộc tính để 33 file đang dùng không phải sửa.
- **U01.04** Bàn phím và trình đọc màn hình: `aria-controls`, mục đang chọn được cuộn tới, đóng thì trả con trỏ về nút.
- **U01.05** `Popover` và 5 nơi dùng: chọn địa giới, sản phẩm của shop, đầu trang, chọn theme.
- **U01.06** Bốn ô `<select>` theo QU3.
- **U01.07** Kiểm từng dòng trong danh sách U00.02 ở 360 và 1280 px.

**Xong khi:** mọi danh sách hiện đủ trong hộp thoại, trong bảng và sát đáy màn hình.

### U02. Hộp thoại không làm mất dữ liệu

**Nhánh** `bugfix/modal-unsaved-changes` · **PR** `fix(web): protect unsaved changes in dialogs`

- **U02.01** Test cho từng dòng ở bảng 3.2, chạy đỏ trước.
- **U02.02** Danh sách hộp thoại đang mở; chỉ hộp trên cùng nhận Esc và không nhận khi lớp nổi đã xử lý.
- **U02.03** Thuộc tính `dirty`, `busy` và câu hỏi lại, đủ vi, en.
- **U02.04** Gắn `dirty`, `busy` cho mọi hộp thoại có form trong khoảng 50 file.
- **U02.05** Bỏ `dismissible={!isDirty}`; `dismissible={false}` chỉ còn dùng cho bước không được thoát.
- **U02.06** Soát tay banner, danh mục, nhân viên, tất toán, voucher, Flash Sale.

**Xong khi:** gõ dở rồi bấm Esc không mất chữ nào ở mọi form.

### U03. Ô ngày dùng chung

**Nhánh** `feature/date-fields` · **PR** `feat(web): add shared date fields with limits`

- **U03.01** Ba component ở mục 3.3, thêm vào trang `/dev/ui`.
- **U03.02** Hàm thuần đổi ngày theo giờ Việt Nam; test lúc 23:59 và máy đặt múi giờ khác.
- **U03.03** Thay ở 8 màn: hồ sơ, banner, Flash Sale, thông báo sàn, nhật ký, thống kê, voucher, cài đặt shop.
- **U03.04** Schema `zod` kiểm cùng ràng buộc; câu lỗi vi, en.
- **U03.05** Lỗi `IN_PAST` từ backend hiện ngay dưới ô ngày.

**Xong khi:** không form tạo mới nào cho lưu ngày đã qua.

### U04. Phân trang

**Nhánh** `feature/admin-list-paging` · **PR** `feat(web): page long lists instead of truncating`

- **U04.01** Hook `usePagedQuery`: đọc và ghi trang, bộ lọc trên URL. Có test.
- **U04.02** Nhóm tiền: rút tiền, COD, ngân hàng, tất toán.
- **U04.03** Nhóm khiếu nại: khiếu nại, đòi hãng, lệnh hoàn, báo cáo đánh giá.
- **U04.04** Nhóm hệ thống: nhân viên, người dùng, voucher sàn, banner.
- **U04.05** Nhóm shop: trả hàng, voucher, đánh giá.
- **U04.06** Nhóm khách: voucher, Điểm, yêu thích, theo dõi có nút "Xem thêm".
- **U04.07** Dữ liệu giả cũng phân trang để test chạy giống thật.
- **U04.08** Thử với hơn 120 dòng: mở được dòng cuối, số trên tab đúng.

**Xong khi:** không còn chỗ nào gọi `size: 50` trở lên mà bỏ qua các trang sau.

### U05. Bộ lọc

**Nhánh** `feature/missing-filters` · **PR** `feat(web): add missing date, kind and carrier filters`

- **U05.01** Tách bộ chọn khoảng ngày của màn Nhật ký ra dùng chung.
- **U05.02** Sổ cái: từ ngày, đến ngày, áp dụng cho cả file xuất.
- **U05.03** Sổ cái: nút "Chạy đối soát" gọi `POST /admin/ledger-reconciliation`, hiện kết quả.
- **U05.04** Đòi hãng và tất toán theo bảng 3.4.
- **U05.05** Đơn hàng của shop theo ngày.
- **U05.06** Nút xóa bộ lọc; câu báo riêng khi lọc không ra kết quả.

**Xong khi:** bộ lọc giữ nguyên khi tải lại trang và số liệu khớp API.

### U06. Bố cục

**Nhánh** `bugfix/responsive-layout` · **PR** `fix(web): repair broken layouts on cards and small screens`

- **U06.01** Thẻ sản phẩm: đưa nhãn shop vào luồng bình thường, không đè chữ; chiều cao các thẻ đều nhau.
- **U06.02** Banner: thẻ ở khổ hẹp, đủ cột thời gian ở 1280 px.
- **U06.03** Flash Sale và nút loại voucher.
- **U06.04** Sổ địa chỉ và các khối tài khoản cùng kiểu đầu mục.
- **U06.05** Seller trên điện thoại: đầu trang một dòng, menu mở bằng nút, phần đầu không quá 120 px.
- **U06.06** Nút tải ảnh ở thông báo sàn; gỡ các tên lớp CSS không có định nghĩa.
- **U06.07** Kiểm 9 theme cho các phần của storefront.

**Xong khi:** so với ảnh U00.01, mọi lỗi đã hết ở cả 3 khổ.

### U07. Bảng trống, chữ và số

**Nhánh** `bugfix/empty-states-and-copy` · **PR** `fix(web): add empty states and correct misleading copy`

- **U07.01** Câu báo trống cho rút tiền, đối soát COD, hai khối xếp hạng ở Tổng quan; phân biệt "chưa có" với "lọc không ra".
- **U07.02** Các dòng ở bảng 3.5, vi và en.
- **U07.03** Test: mọi vai trò trong nhật ký đều có nhãn.
- **U07.04** Liên kết ảnh ở trang yêu thích có tên cho trình đọc màn hình.
- **U07.05** Tìm số liệu ghi cứng khác trong `vi.json`, `en.json` và đối chiếu với policy.

**Xong khi:** không còn số nào trên giao diện mâu thuẫn với dữ liệu thật.

### U08. Test chống lỗi quay lại, nghiệm thu

**Nhánh** `feature/ui-regression-tests` · **PR** `test(web): guard dropdowns, dialogs and layout`

- **U08.01** Playwright: mở từng danh sách trong hộp thoại, kiểm mục cuối nhìn thấy và bấm được.
- **U08.02** Playwright: gõ dở, bấm Esc, dữ liệu còn nguyên.
- **U08.03** Playwright: khoảng 70 trang ở 360 và 1280 px không tràn ngang, không lỗi JavaScript.
- **U08.04** Luật ESLint cấm thêm `<select>` và ô ngày thô ngoài `shared/ui`; ba ô ngôn ngữ ghi ngoại lệ.
- **U08.05** `npm run verify`; phần giao diện của `kich-ban-quet-toan-dien.md`.

**Xong khi:** đưa lại lỗi cũ vào thì test đỏ.

## 6. Rủi ro

| Rủi ro | Cách giảm |
|---|---|
| Đổi `Select`, `Modal` ảnh hưởng hàng chục màn | Giữ nguyên thuộc tính cũ; làm hai PR riêng; kiểm theo danh sách U00.02 |
| Bẫy con trỏ của hộp thoại coi danh sách ở `<body>` là bên ngoài | Con trỏ vẫn ở nút bấm; `Popover` có ô nhập thì đăng ký thêm vùng được phép |
| Hỏi lại quá nhiều | Chỉ hỏi khi giá trị thật sự khác lúc mở |
| Test Playwright chạy lâu | Chia nhóm chạy song song; phần quét 70 trang dùng dữ liệu giả |
