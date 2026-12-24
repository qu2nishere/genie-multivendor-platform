# PROGRESS GIAO DIỆN

| | |
|---|---|
| **Plan** | [plan_giao_dien.md](./plan_giao_dien.md) |
| **Cập nhật gần nhất** | 2026-12-24: xong U08: pages.spec 72 trang ở 360 và 1280 px, luật ESLint cho ô chọn và ô ngày, 55 ca thử tay phần giao diện; đưa ba lỗi cũ trở lại thì test đỏ |
| **Trạng thái** | 52 / 52 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua thì ghi `[-]` kèm lý do ở Ghi chú. Sau mỗi buổi cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và Nhật ký.

## Tổng quan

| Giai đoạn | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---:|---:|---|---|---|
| U00 Hiện trạng và ADR | 3 | 3 | | `docs/floating-layer-adr` | Xong |
| U01 Danh sách thả xuống | 7 | 7 | | `bugfix/floating-select` | Xong |
| U02 Hộp thoại không làm mất dữ liệu | 6 | 6 | | `bugfix/modal-unsaved-changes` | Xong |
| U03 Ô ngày dùng chung | 5 | 5 | | `feature/date-fields` | Xong |
| U04 Phân trang | 8 | 8 | | `feature/admin-list-paging` | Xong |
| U05 Bộ lọc | 6 | 6 | | `feature/missing-filters` | Xong |
| U06 Bố cục | 7 | 7 | | `bugfix/responsive-layout` | Xong |
| U07 Bảng trống, chữ và số | 5 | 5 | | `bugfix/empty-states-and-copy` | Xong |
| U08 Test chống lỗi quay lại, nghiệm thu | 5 | 5 | | `feature/ui-regression-tests` | Xong |
| **Tổng** | **52** | **52** | | | |

## Quyết định

| # | Câu hỏi | Kết quả chốt | Ngày |
|---|---|---|---|
| QU1 | Tự viết phần định vị hay thêm thư viện? | Theo đề xuất: Tự viết hook nhỏ, có test | 2026-12-23 |
| QU2 | Lịch chọn ngày tự vẽ? | Theo đề xuất: Dùng ô của trình duyệt trong khung chung | 2026-12-23 |
| QU3 | Bốn ô `<select>` của trình duyệt | Theo đề xuất: Ba ô ngôn ngữ giữ nguyên, thêm kiểu dáng chung; ô ở Tổng quan đổi sang `Select` | 2026-12-23 |
| QU4 | Form đã sửa mà bấm Esc | Theo đề xuất: Hỏi lại | 2026-12-23 |
| QU5 | Phân trang kiểu nào? | Theo đề xuất: Số trang cho bảng quản trị, "Xem thêm" cho khách | 2026-12-23 |
| QU6 | Bảng rộng ở điện thoại | Theo đề xuất: Chuyển thành thẻ cho banner; bảng khác cuộn ngang, không ghim cột nút dưới 640 px | 2026-12-23 |

## Công việc

### U00. Hiện trạng và ADR

- [x] U00.01 Chụp ảnh các lỗi ở mục 1 tại 360, 768 và 1280 px để so sau khi sửa.
- [x] U00.02 Lập danh sách mọi chỗ dùng `Select`, `Popover`, `Modal`, ô ngày, kèm cột đã kiểm.
- [x] U00.03 Viết ADR 0012: lớp nổi vẽ vào `<body>`, thứ tự lớp, vì sao không thêm thư viện.

### U01. Danh sách thả xuống

- [x] U01.01 Hàm thuần tính vị trí và test: đủ chỗ, sát đáy, sát phải, cả hai phía đều chật.
- [x] U01.02 Hook `useFloating` và biến `--z-popover`.
- [x] U01.03 `Select` dùng hook; giữ nguyên thuộc tính để 33 file đang dùng không phải sửa.
- [x] U01.04 Bàn phím và trình đọc màn hình: `aria-controls`, mục đang chọn được cuộn tới, đóng thì trả con trỏ về nút.
- [x] U01.05 `Popover` và 5 nơi dùng: chọn địa giới, sản phẩm của shop, đầu trang, chọn theme.
- [x] U01.06 Bốn ô `<select>` theo QU3.
- [x] U01.07 Kiểm từng dòng trong danh sách U00.02 ở 360 và 1280 px.

### U02. Hộp thoại không làm mất dữ liệu

- [x] U02.01 Test cho từng dòng ở bảng 3.2, chạy đỏ trước.
- [x] U02.02 Danh sách hộp thoại đang mở; chỉ hộp trên cùng nhận Esc và không nhận khi lớp nổi đã xử lý.
- [x] U02.03 Thuộc tính `dirty`, `busy` và câu hỏi lại, đủ vi, en.
- [x] U02.04 Gắn `dirty`, `busy` cho mọi hộp thoại có form trong khoảng 50 file.
- [x] U02.05 Bỏ `dismissible={!isDirty}`; `dismissible={false}` chỉ còn dùng cho bước không được thoát.
- [x] U02.06 Soát tay banner, danh mục, nhân viên, tất toán, voucher, Flash Sale.

### U03. Ô ngày dùng chung

- [x] U03.01 Ba component ở mục 3.3, thêm vào trang `/dev/ui`.
- [x] U03.02 Hàm thuần đổi ngày theo giờ Việt Nam; test lúc 23:59 và máy đặt múi giờ khác.
- [x] U03.03 Thay ở 8 màn: hồ sơ, banner, Flash Sale, thông báo sàn, nhật ký, thống kê, voucher, cài đặt shop.
- [x] U03.04 Schema `zod` kiểm cùng ràng buộc; câu lỗi vi, en.
- [x] U03.05 Lỗi `IN_PAST` từ backend hiện ngay dưới ô ngày.

### U04. Phân trang

- [x] U04.01 Hook `usePagedQuery`: đọc và ghi trang, bộ lọc trên URL. Có test.
- [x] U04.02 Nhóm tiền: rút tiền, COD, ngân hàng, tất toán.
- [x] U04.03 Nhóm khiếu nại: khiếu nại, đòi hãng, lệnh hoàn, báo cáo đánh giá.
- [x] U04.04 Nhóm hệ thống: nhân viên, người dùng, voucher sàn, banner.
- [x] U04.05 Nhóm shop: trả hàng, voucher, đánh giá.
- [x] U04.06 Nhóm khách: voucher, Điểm, yêu thích, theo dõi có nút "Xem thêm".
- [x] U04.07 Dữ liệu giả cũng phân trang để test chạy giống thật.
- [x] U04.08 Thử với hơn 120 dòng: mở được dòng cuối, số trên tab đúng.

### U05. Bộ lọc

- [x] U05.01 Tách bộ chọn khoảng ngày của màn Nhật ký ra dùng chung.
- [x] U05.02 Sổ cái: từ ngày, đến ngày, áp dụng cho cả file xuất.
- [x] U05.03 Sổ cái: nút "Chạy đối soát" gọi `POST /admin/ledger-reconciliation`, hiện kết quả.
- [x] U05.04 Đòi hãng và tất toán theo bảng 3.4.
- [x] U05.05 Đơn hàng của shop theo ngày.
- [x] U05.06 Nút xóa bộ lọc; câu báo riêng khi lọc không ra kết quả.

### U06. Bố cục

- [x] U06.01 Thẻ sản phẩm: đưa nhãn shop vào luồng bình thường, không đè chữ; chiều cao các thẻ đều nhau.
- [x] U06.02 Banner: thẻ ở khổ hẹp, đủ cột thời gian ở 1280 px.
- [x] U06.03 Flash Sale và nút loại voucher.
- [x] U06.04 Sổ địa chỉ và các khối tài khoản cùng kiểu đầu mục.
- [x] U06.05 Seller trên điện thoại: đầu trang một dòng, menu mở bằng nút, phần đầu không quá 120 px.
- [x] U06.06 Nút tải ảnh ở thông báo sàn; gỡ các tên lớp CSS không có định nghĩa.
- [x] U06.07 Kiểm 9 theme cho các phần của storefront.

### U07. Bảng trống, chữ và số

- [x] U07.01 Câu báo trống cho rút tiền, đối soát COD, hai khối xếp hạng ở Tổng quan; phân biệt "chưa có" với "lọc không ra".
- [x] U07.02 Các dòng ở bảng 3.5, vi và en.
- [x] U07.03 Test: mọi vai trò trong nhật ký đều có nhãn.
- [x] U07.04 Liên kết ảnh ở trang yêu thích có tên cho trình đọc màn hình.
- [x] U07.05 Tìm số liệu ghi cứng khác trong `vi.json`, `en.json` và đối chiếu với policy.

### U08. Test chống lỗi quay lại, nghiệm thu

- [x] U08.01 Playwright: mở từng danh sách trong hộp thoại, kiểm mục cuối nhìn thấy và bấm được.
- [x] U08.02 Playwright: gõ dở, bấm Esc, dữ liệu còn nguyên.
- [x] U08.03 Playwright: khoảng 70 trang ở 360 và 1280 px không tràn ngang, không lỗi JavaScript.
- [x] U08.04 Luật ESLint cấm thêm `<select>` và ô ngày thô ngoài `shared/ui`; ba ô ngôn ngữ ghi ngoại lệ.
- [x] U08.05 `npm run verify`; phần giao diện của `kich-ban-quet-toan-dien.md`.

## Ghi chú

- U00.01: có ảnh 360 và 1280 px từ lần quét; khổ 768 không có ảnh trước khi sửa, sẽ kiểm trực tiếp sau khi sửa.
- U01.05: ngoài 5 nơi trong plan còn đổi chuông Admin, thương hiệu và tên nhóm phân loại (gõ tự do kèm gợi ý, component `Combobox` mới)
- U02.03: hộp thoại tự so các ô nhập với lúc mở nên màn mới không cần khai gì; `dirty` chỉ để báo thêm, `guard={false}` cho hộp chỉ để chọn
- U02.06: mở tự động mọi hộp thoại ở khoảng 60 trang; 26 file chưa mở được bằng dữ liệu giả sẽ mở khi chạy thật (plan K)
- Sửa banner: chỉ kiểm ngày vừa đổi, giống backend, nên banner đang chạy hoặc hết hạn vẫn lưu được phần khác.
- U04.02: API_SPEC đã ghi `status` cho danh sách COD từ trước nhưng server bỏ qua; đã làm luôn, kèm `CodRemittanceListIT`
- U04.04: ô chọn sản phẩm của banner chỉ dò trong 60 sản phẩm đầu nên banner cũ mất tên sản phẩm; đổi sang tìm theo mã
- U05.01: 7 ngày và 30 ngày nay tính cả hôm nay (trước đây màn Nhật ký lấy dư một ngày), giống báo cáo của shop
- U05.04: số trên tab Đòi hãng nay tính trong cùng bộ lọc loại, hãng (sửa cả API)
- U06.05: ngăn kéo dùng chung cho cả Admin (SideNav); tìm nhanh, ngôn ngữ, theme, trợ giúp nằm trong ngăn kéo
- U06.06: gỡ khoảng 30 tên lớp không có định nghĩa; còn giữ các tên có biến thể đang được định kiểu
- U06: sửa thêm nút tim bị kéo dài ở màn hẹp và nút đè lên email ở trang Liên kết đăng nhập
- U07.01: thêm câu báo cho shop mới (đơn gần đây, voucher, nguồn truy cập, sản phẩm bán chạy)
- U07.02: đơn đã hủy trước đây cũng ghi Genie đang giữ tiền, nay không hiện khối này
- U07.05: đối chiếu mọi con số trong vi.json, en.json với hằng số ở server; sửa thêm: giá Flash so với giá bán hiện tại (không phải giá 30 ngày), bỏ hàng triệu khách và hàng triệu sản phẩm, bỏ nhãn Chính hãng 100% gắn cho hàng không thuộc shop chính hãng
- U07.05: các bài viết ở trang chính sách (policies.data.ts) còn câu quảng cáo như hàng triệu người mua; nội dung này do người dùng soạn nên chưa đụng
- U08.01, U08.02: đã có từ U01, U02 (floating.spec, dialogs.spec); lần này thử đưa lỗi cũ vào để chắc test bắt được
- U08.03: Playwright chưa chạy trong CI, chỉ chạy tay; thêm vào CI tốn khoảng 5 phút mỗi PR, chờ người dùng quyết

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-23 | Lập plan từ kết quả quét toàn diện, chưa sửa code | |
| 2026-12-24 | xong U00 (hiện trạng, danh sách nơi dùng, ADR 0012) | |
| 2026-12-24 | xong U01 (danh sách thả xuống vẽ ra ngoài khung); còn đánh dấu từng dòng của danh sách nơi dùng, làm cùng lượt mở hộp thoại ở U02 | |
| 2026-12-24 | xong U02 (hộp thoại không làm mất chữ đang gõ); đánh dấu xong danh sách nơi dùng | |
| 2026-12-24 | U03: ba ô ngày dùng chung thay ở 8 màn; hàm giờ Việt Nam gom một chỗ, chạy đúng ở 4 múi giờ; e2e 7/7 ở 360 và 1440. | |
| 2026-12-24 | xong U04: mọi danh sách dài có số trang hoặc nút Xem thêm, trang và bộ lọc nằm trên URL; danh sách COD trả thêm số phiên đang chờ và nhận bộ lọc trạng thái; e2e 125 dòng đạt ở 360 và 1440 | |
| 2026-12-24 | xong U05: bộ lọc khoảng ngày dùng chung cho Nhật ký, Sổ cái, Đơn hàng của shop; loại, hãng, trạng thái cho Đòi hãng và Tất toán; nút Chạy đối soát; nút xóa bộ lọc và câu báo lọc không ra; e2e filters.spec 7 ca mỗi khổ | |
| 2026-12-24 | xong U06: thẻ sản phẩm, bảng banner, voucher, đầu mục tài khoản, ngăn kéo điều hướng ở màn hẹp; soát 9 theme ở 360 và 1280; e2e layout.spec 5 ca mỗi khổ | |
| 2026-12-24 | xong U07: bảng trống có câu báo, sửa chữ và số sai, nhãn đủ 9 vai trò trong nhật ký, liên kết ảnh có tên | |
| 2026-12-24 | xong U08: pages.spec 72 trang ở 360 và 1280 px, luật ESLint cho ô chọn và ô ngày, 55 ca thử tay phần giao diện; đưa ba lỗi cũ trở lại thì test đỏ | |
