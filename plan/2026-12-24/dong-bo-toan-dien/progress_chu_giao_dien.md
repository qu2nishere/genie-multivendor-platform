# TIẾN ĐỘ: CHỮ GIAO DIỆN

| | |
|---|---|
| Plan | [plan_chu_giao_dien.md](./plan_chu_giao_dien.md) |
| Cập nhật | 2026-12-25 |
| Trạng thái | Xong (28/28) |

`[ ]` chưa làm · `[~]` đang làm · `[x]` xong · `[-]` bỏ, kèm lý do

## Tổng quan

| Giai đoạn | Nội dung | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---|---|---|---|---|---|
| CU01 | Từ điển chuẩn | 2 | 2 | | `docs/ui-glossary` | Xong |
| CU02 | Chuẩn bị cho việc thay hàng loạt | 3 | 3 | | `chore/i18n-apply-script` | Xong |
| CU03 | Người mua | 4 | 4 | | `bugfix/buyer-wording` | Xong |
| CU04 | Kênh Người bán | 4 | 4 | | `bugfix/seller-wording` | Xong |
| CU05 | Admin và mã thô trong code | 9 | 9 | | `bugfix/admin-wording` | Xong |
| CU06 | Chính tả và thống nhất | 2 | 2 | | `bugfix/spelling-consistency` | Xong |
| CU07 | Phép kiểm từ kỹ thuật | 4 | 4 | | `feature/wording-check` | Xong |
| **Tổng** | | **28** | **28** | | | |

## Công việc

### CU01. Từ điển chuẩn

- [x] **CU01.01** Đưa bảng trên vào `docs/tu-dien-giao-dien.md`, thêm vào mục lục tài liệu
- [x] **CU01.02** Chốt cách viết: khóa, hủy, hóa đơn, thỏa thuận (dấu ở nguyên âm đầu); "đăng nhập" không "login"; giờ dạng `14:30, 24/12/2026`

### CU02. Chuẩn bị cho việc thay hàng loạt

- [x] **CU02.01** Viết script nhỏ đọc bảng thay chữ, chỉ ghi khi chữ đang có khớp cột "Đang ghi"; lệch thì dừng và báo khóa đó *(script dùng một lần, không đưa vào repo)*
- [x] **CU02.02** Liệt kê test Vitest, Playwright đang khẳng định chữ cũ để sửa cùng PR
- [x] **CU02.03** Chụp màn hình các trang chịu ảnh hưởng ở 1280 và 360 px để so trước và sau *(so ảnh trước và sau gộp vào lượt Playwright NT)* *(xem ảnh các trang ở 360 và 1440 px)*

### CU03. Người mua

- [x] **CU03.01** Áp bảng CU03
- [x] **CU03.02** `promotions.campaign.gone_text` bỏ biến `{slug}`: sửa luôn nơi gọi ở `web/src/pages/campaign/[slug].astro`
- [x] **CU03.03** Chữ thử nghiệm (OTP `123456`, tài khoản mẫu) chỉ hiện khi chạy dữ liệu mẫu; có test ở bản gọi API thật
- [x] **CU03.04** Đọc lại mọi trạng thái trống, lỗi mạng, hết hạn của giỏ, thanh toán, đơn, trả hàng

### CU04. Kênh Người bán

- [x] **CU04.01** Áp bảng CU04
- [x] **CU04.02** Ví và báo cáo: mỗi con số có chú thích ngắn cách tính
- [x] **CU04.03** Menu, tiêu đề trang, đường dẫn phân cấp dùng cùng một tên
- [x] **CU04.04** Soát chữ dài làm vỡ nút và bảng ở 360 px *(soát 360 px gộp vào lượt Playwright NT)*

### CU05. Admin và mã thô trong code

- [x] **CU05.01** Áp bảng CU05
- [x] **CU05.02** `RequirePermission.tsx`: hiện tên quyền và "Liên hệ quản trị viên để được cấp quyền"; mã quyền là chữ phụ
- [x] **CU05.03** `StaffPage.tsx`, `StaffModals.tsx`: tên quyền là dòng chính, mã là dòng phụ
- [x] **CU05.04** `AuditLogDetail.tsx`: hành động và kết quả có tên tiếng Việt ("Thành công", "Thất bại", "Bị chặn"); mã gốc nằm trong phần chi tiết
- [x] **CU05.05** `LedgerPage.tsx` "Seq" thành "Số thứ tự"; `CarrierClaimsPage.tsx` trạng thái bút toán qua `t()`
- [x] **CU05.06** `ProductModerationDetail.tsx`: "AI đề xuất: Duyệt / Từ chối / Cần người xem"; mã vi phạm có tên, mã lạ hiện "Vi phạm khác" kèm mã
- [x] **CU05.07** `BannerRows.tsx` "CTR" thành "Tỷ lệ bấm"; `AttributePanel.tsx` ví dụ tiếng Việt; kiểu dữ liệu thuộc tính có tên ("Chọn nhiều")
- [x] **CU05.08** Thêm một dòng giải thích đầu trang Tất toán, Giao dịch chưa khớp, Sổ cái
- [x] **CU05.09** Màn cài đặt AI kiểm duyệt đang tắt: nói rõ cần khai cấu hình ở máy chủ, ai làm được

### CU06. Chính tả và thống nhất

- [x] **CU06.01** Áp bảng CU06
- [x] **CU06.02** Cùng cách viết cho email, thông báo trong ứng dụng và câu báo lỗi của backend (`ErrorCode.java`, mẫu thư)

### CU07. Phép kiểm từ kỹ thuật

- [x] **CU07.01** `scripts/check-wording.mjs`: đọc `vi.json`, `en.json`, đỏ khi có từ trong danh sách cấm
- [x] **CU07.02** Ngoại lệ khai theo khóa, mỗi khóa kèm lý do: `_meta.convention`; `auth.login.demo`, `auth.otp.demo` (chỉ dữ liệu mẫu); CSV khi nói về tệp; KYC và "MRZ" trong ngoặc ở Admin
- [x] **CU07.03** Test cho chính phép kiểm: từ cấm, chữ hoa thường, từ nằm trong từ khác
- [x] **CU07.04** Gắn vào `npm run verify` và `ci.yml`; thêm một dòng ở CLAUDE.md mục 5

## Nhật ký

| Ngày | Việc | PR |
|---|---|---|
| 2026-12-24 | Lập plan, chưa sửa code | |
| 2026-12-25 | CU01 xong (docs/tu-dien-giao-dien.md); thêm hàng Seller Center, Admin Console, webhook | |
| 2026-12-25 | CU02, CU03 xong. Script áp bảng để ngoài repo vì chỉ dùng một lần. Thêm ngoài bảng: 16 khóa, 'Voucher Sàn' thành 'Voucher Genie', câu lỗi thanh toán nói cách làm tiếp | |
| 2026-12-25 | CU04 xong; thêm 51 khóa ngoài bảng (giải ngân, ký quỹ, hãng, OTP) | |
| 2026-12-25 | CU05 xong; thêm khoảng 80 khóa ngoài bảng để Admin không còn 'ký quỹ', 'cổng', 'cấu hình hoa hồng' | |
| 2026-12-25 | CU06: thống nhất chính tả vi.json, đổi chữ thông báo / email / câu lỗi backend theo từ điển | |
| 2026-12-25 | CU07: phép kiểm từ kỹ thuật cho vi và en, 6 test, 3 ngoại lệ; sửa thêm 27 câu còn sót, chủ yếu bản tiếng Anh | |
| 2026-12-25 | CU02.03, CU04.04: Playwright 360 và 1440 px cùng 9 giao diện màu không tràn; quét thêm chữ viết thẳng trong component và chữ do backend sinh ra | |
