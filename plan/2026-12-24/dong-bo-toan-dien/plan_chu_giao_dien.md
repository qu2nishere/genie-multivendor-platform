# PLAN SỬA CHỮ TRÊN GIAO DIỆN

| | |
|---|---|
| Ngày lập | 2026-12-24 |
| Mã task | `CUxx.yy` |
| Theo dõi | [progress_chu_giao_dien.md](./progress_chu_giao_dien.md) |
| Mục lục bộ plan | [README.md](./README.md) |
| Bảng thay chữ | [bang_thay_chu.md](./bang_thay_chu.md): từng khóa, chữ cũ, chữ mới tiếng Việt và tiếng Anh |
| Phạm vi | `web/src/i18n/vi.json`, `en.json` và mã thô in thẳng ra màn |
| Ngoài phạm vi | Trang chính sách ([plan_chinh_sach.md](./plan_chinh_sach.md)); nhãn thiếu hoặc sai nghĩa ([plan_logic.md](./plan_logic.md)) |
| Trạng thái | Chưa làm |

## 1. Vấn đề

Ba loại chữ đang làm người dùng khó hiểu:

1. **Từ của người làm phần mềm**: Escrow, GMV, webhook, Seq, CTR, SKU không giải thích.
2. **Mã trong hệ thống**: `MANAGE_USERS`, `SUCCESS`, `MULTI_ENUM`, mã vi phạm của AI.
3. **Một việc nhiều tên, chính tả lẫn lộn**: "khoá" và "khóa", "huỷ" và "hủy".

## 2. Nguyên tắc viết

- Gọi tên theo việc người dùng làm, không theo cách hệ thống chạy.
- Báo lỗi nói hai điều: chuyện gì xảy ra, làm gì tiếp.
- Một khái niệm một tên trên cả ba bề mặt, theo từ điển CU01.
- Từ chuyên môn bắt buộc phải dùng (Admin tài chính) thì có một dòng giải thích ở đầu trang.
- Mã kỹ thuật cần cho tra cứu thì để chữ phụ hoặc trong phần chi tiết, không làm dòng chính.

## 3. Công việc

### CU01. Từ điển chuẩn

**Nhánh** `docs/ui-glossary` · **PR** `docs(web): add the user-facing glossary`

| Không dùng | Người mua | Người bán | Admin |
|---|---|---|---|
| Escrow, ký quỹ | Genie đang giữ tiền | Tiền đang chờ về ví | Tiền đang giữ |
| GMV, Gross | Không dùng | Doanh thu | Tổng giá trị đơn |
| Net | Không dùng | Shop thực nhận | Shop thực nhận |
| Commission | Không dùng | Phí hoa hồng | Phí hoa hồng |
| KYC, eKYC | Không dùng | Xác minh danh tính, hồ sơ xác minh | KYC |
| Vendor, Seller | Shop | Shop | Người bán, shop |
| 3PL, carrier | Đơn vị vận chuyển | Đơn vị vận chuyển | Đơn vị vận chuyển |
| SKU | Phân loại | Mã phân loại (SKU) | Mã phân loại (SKU) |
| CK, ND | Chuyển khoản, nội dung | Chuyển khoản, nội dung | Chuyển khoản, nội dung |
| CTR | Không dùng | Tỷ lệ bấm | Tỷ lệ bấm |
| Mã quyền | Không dùng | Không dùng | Tên quyền tiếng Việt, mã là chữ phụ |

Tên chức danh: Kiểm duyệt viên, Chăm sóc khách hàng, Nhân viên tài chính.

- **CU01.01** Đưa bảng trên vào `docs/tu-dien-giao-dien.md`, thêm vào mục lục tài liệu.
- **CU01.02** Chốt cách viết: khóa, hủy, hóa đơn, thỏa thuận (dấu ở nguyên âm đầu); "đăng nhập" không "login"; giờ dạng `14:30, 24/12/2026`.

**Xong khi:** cả nhóm đọc và đồng ý từ điển.

### CU02. Chuẩn bị cho việc thay hàng loạt

**Nhánh** `chore/i18n-apply-script` · gộp vào PR của CU03.

- **CU02.01** Viết script nhỏ đọc bảng thay chữ, chỉ ghi khi chữ đang có khớp cột "Đang ghi"; lệch thì dừng và báo khóa đó.
- **CU02.02** Liệt kê test Vitest, Playwright đang khẳng định chữ cũ để sửa cùng PR.
- **CU02.03** Chụp màn hình các trang chịu ảnh hưởng ở 1280 và 360 px để so trước và sau.

**Xong khi:** chạy thử script không ghi file, báo đủ 172 khóa khớp.

### CU03. Người mua

**Nhánh** `bugfix/buyer-wording` · **PR** `fix(web): use plain wording on buyer pages`

- **CU03.01** Áp bảng CU03.
- **CU03.02** `promotions.campaign.gone_text` bỏ biến `{slug}`: sửa luôn nơi gọi ở `web/src/pages/campaign/[slug].astro`.
- **CU03.03** Chữ thử nghiệm (OTP `123456`, tài khoản mẫu) chỉ hiện khi chạy dữ liệu mẫu; có test ở bản gọi API thật.
- **CU03.04** Đọc lại mọi trạng thái trống, lỗi mạng, hết hạn của giỏ, thanh toán, đơn, trả hàng.

**Xong khi:** TC-PAY01-10 đạt.

### CU04. Kênh Người bán

**Nhánh** `bugfix/seller-wording` · **PR** `fix(seller-ui): use plain wording across seller center`

- **CU04.01** Áp bảng CU04.
- **CU04.02** Ví và báo cáo: mỗi con số có chú thích ngắn cách tính.
- **CU04.03** Menu, tiêu đề trang, đường dẫn phân cấp dùng cùng một tên.
- **CU04.04** Soát chữ dài làm vỡ nút và bảng ở 360 px.

**Xong khi:** TC-VND05-07, TC-VND20-08 đạt.

### CU05. Admin và mã thô trong code

**Nhánh** `bugfix/admin-wording` · **PR** `fix(admin-ui): replace raw codes with readable labels`

- **CU05.01** Áp bảng CU05.
- **CU05.02** `RequirePermission.tsx`: hiện tên quyền và "Liên hệ quản trị viên để được cấp quyền"; mã quyền là chữ phụ.
- **CU05.03** `StaffPage.tsx`, `StaffModals.tsx`: tên quyền là dòng chính, mã là dòng phụ.
- **CU05.04** `AuditLogDetail.tsx`: hành động và kết quả có tên tiếng Việt ("Thành công", "Thất bại", "Bị chặn"); mã gốc nằm trong phần chi tiết.
- **CU05.05** `LedgerPage.tsx` "Seq" thành "Số thứ tự"; `CarrierClaimsPage.tsx` trạng thái bút toán qua `t()`.
- **CU05.06** `ProductModerationDetail.tsx`: "AI đề xuất: Duyệt / Từ chối / Cần người xem"; mã vi phạm có tên, mã lạ hiện "Vi phạm khác" kèm mã.
- **CU05.07** `BannerRows.tsx` "CTR" thành "Tỷ lệ bấm"; `AttributePanel.tsx` ví dụ tiếng Việt; kiểu dữ liệu thuộc tính có tên ("Chọn nhiều").
- **CU05.08** Thêm một dòng giải thích đầu trang Tất toán, Giao dịch chưa khớp, Sổ cái.
- **CU05.09** Màn cài đặt AI kiểm duyệt đang tắt: nói rõ cần khai cấu hình ở máy chủ, ai làm được.

**Xong khi:** TC-ADM02-10, TC-ADM06-08, TC-ADM07-08, TC-PAY06-11, TC-CAT12-05, TC-CAT12-09, TC-CAT15-01 đạt.

### CU06. Chính tả và thống nhất

**Nhánh** `bugfix/spelling-consistency` · **PR** `fix(web): unify vietnamese spelling`

- **CU06.01** Áp bảng CU06.
- **CU06.02** Cùng cách viết cho email, thông báo trong ứng dụng và câu báo lỗi của backend (`ErrorCode.java`, mẫu thư).

**Xong khi:** tìm "khoá", "huỷ", "hoá" trong chữ hiển thị không còn kết quả.

### CU07. Phép kiểm từ kỹ thuật

**Nhánh** `feature/wording-check` · **PR** `test(web): block technical jargon in user-facing text`

- **CU07.01** `scripts/check-wording.mjs`: đọc `vi.json`, `en.json`, đỏ khi có từ trong danh sách cấm. Danh sách chia theo người mua, người bán, Admin, lấy từ CU01.
- **CU07.02** Ngoại lệ khai theo khóa, mỗi khóa kèm lý do: `_meta.convention`; `auth.login.demo`, `auth.otp.demo` (chỉ dữ liệu mẫu); CSV khi nói về tệp; KYC và "MRZ" trong ngoặc ở Admin. Ngoại lệ không còn dùng thì phép kiểm cũng đỏ.
- **CU07.03** Test cho chính phép kiểm: từ cấm, chữ hoa thường, từ nằm trong từ khác.
- **CU07.04** Gắn vào `npm run verify` và `ci.yml`; thêm một dòng ở CLAUDE.md mục 5.

**Xong khi:** thêm thử "Escrow" vào một khóa người mua thì `npm run verify` đỏ; TC-E2E-08-05 đạt.

## 4. Rủi ro

| Rủi ro | Cách xử lý |
|---|---|
| Test cũ tìm theo chữ bị đỏ | CU02.02; ưu tiên đổi test sang tìm theo vai trò |
| Bản tiếng Anh bị bỏ quên | Bảng thay chữ có cột tiếng Anh; phép kiểm chạy trên cả hai file |
| Hai nhánh cùng sửa `vi.json` | CU03 đến CU06 làm lần lượt |
