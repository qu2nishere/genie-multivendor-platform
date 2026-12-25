# PROGRESS SỬA LỖI RÀ SOÁT

| | |
|---|---|
| **Plan** | [plan_sua_loi_ra_soat.md](./plan_sua_loi_ra_soat.md) |
| **Cập nhật gần nhất** | 2026-12-23: F08.01: dựng sạch và chạy hết test backend chia 3 nhóm song song: 562 unit + 820 tích hợp, 0 lỗi, 1 bỏ qua; npm run verify 485 test; Playwright 56 qua, 8 bỏ qua (cần backend thật). Ba API mới đã xem trên web nối backend thật. Còn F08.03 chờ chủ dự án bấm tay |
| **Trạng thái** | 48 / 49 task |

**Cách dùng:** xong task đổi `[ ]` thành `[x]`; làm dở ghi `[~]`; bỏ qua có lý do thì `[-]` và ghi vào Ghi chú. Sau mỗi buổi: cập nhật bảng Tổng quan, dòng *Cập nhật gần nhất* và một dòng Nhật ký có mã commit hoặc PR.

## Tổng quan

| Giai đoạn | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---:|---:|---|---|---|
| F00 Chốt và sửa tài liệu | 4 | 4 | Claude | `docs/audit-fixes` | Xong |
| F01 Bật cờ và phép kiểm cờ | 6 | 6 | Claude | `bugfix/enable-ledger-api-flags` | Xong |
| F02 Luật voucher theo ngành | 6 | 6 | Claude | `bugfix/voucher-category-rules` | Xong |
| F03 Ô chọn ngành dạng cây | 7 | 7 | Claude | `feature/voucher-category-picker` | Xong |
| F04 Nhật ký danh mục và khóa nhật ký | 8 | 8 | Claude | `feature/category-audit-log` | Xong |
| F05 Hoa hồng riêng của shop | 5 | 5 | Claude | `feature/shop-commission-override` | Xong |
| F06 "Cần chú ý" dùng nhãn AI | 4 | 4 | Claude | `feature/seller-review-attention` | Xong |
| F07 Ba API còn thiếu | 5 | 5 | Claude | `feature/missing-public-apis` | Xong |
| F08 Nghiệm thu | 4 | 3 | Claude | `feature/audit-fixes-acceptance` | Đang làm |
| **Tổng** | **49** | **48** | | | |

## Quyết định

| # | Câu hỏi | Đề xuất | Kết quả chốt / ngày |
|---|---|---|---|
| Q1 | Loại trừ ngành cha của ngành đang áp dụng? | A | Theo đề xuất (A) — 2026-12-23 |
| Q2 | Shop được chọn ngành cấp mấy? | A | Theo đề xuất (A) — 2026-12-23 |
| Q3 | Khoảng hoa hồng riêng của shop? | A | Theo đề xuất (A) — 2026-12-23 |
| Q4 | Shop đang có mức riêng trên 8%? | A | Theo đề xuất (A) — 2026-12-23 |
| Q5 | "Cần chú ý" tính thế nào? | A | Theo đề xuất (A) — 2026-12-23 |
| Q6 | Nội dung trang chiến dịch để ở đâu? | A | Theo đề xuất (A) — 2026-12-23 |
| Q7 | Ghi `WITHDRAWAL_REQUESTED`? | A | Theo đề xuất (A) — 2026-12-23 |

## Công việc

### F00. Chốt và sửa tài liệu

- [x] F00.01 Chốt Q1 đến Q7, ghi vào progress
- [x] F00.02 Policy: phạm vi ngành của voucher, khoảng hoa hồng riêng
- [x] F00.03 `ENTITY.md`, `GIAI_NGHIA_ENTITY.md`
- [x] F00.04 `API_SPEC.md`

### F01. Bật cờ và phép kiểm cờ

- [x] F01.01 Viết `scripts/check-api-flags.mjs`, chạy thử cho thấy thiếu đúng 4 cờ, `seller-search` nằm trong danh sách chờ
- [x] F01.02 Thêm 4 cờ vào `web/.env.example`, `web/Dockerfile`, `deploy/.env.example`, `deploy/docker-compose.yml`
- [x] F01.03 Gắn script vào `npm run verify`
- [x] F01.04 Sửa `docs/kiem-thu/kich-ban-so-cai.md` (thiếu `payment-refunds`) và `docs/huong-dan-chay-local.md`
- [x] F01.05 Chạy web với backend thật, kiểm 4 màn vừa bật cờ
- [x] F01.06 E2E không phụ thuộc `web/.env`, chạy lại Playwright

### F02. Luật voucher theo ngành

- [x] F02.01 Test đơn vị đủ 7 dòng của bảng 3.2
- [x] F02.02 IT với cây 3 cấp thật
- [x] F02.03 Chặn loại trừ ngành cha của ngành đang áp dụng
- [x] F02.04 Không chọn mới ngành có cha đã ẩn
- [x] F02.05 `SellerCatalogService.tree()` trả đủ 3 cấp
- [x] F02.06 Viết câu SQL chỉ đọc liệt kê voucher đang chạy bị lỗi 5, để vận hành sửa tay

### F03. Ô chọn ngành dạng cây

- [x] F03.01 Hàm thuần ở `domain`
- [x] F03.02 `CategoryTreePicker` ở `seller-promotions/ui`, nơi có `VoucherEditor` dùng chung cho cả hai màn
- [x] F03.03 Form Admin dùng cây công khai đủ cấp thay cho `listRootCategories`
- [x] F03.04 Form shop dùng cây từ F02.05
- [x] F03.05 Loại trừ nhiều ngành
- [x] F03.06 Câu xác nhận phạm vi, trạng thái "Đã ẩn", giới hạn 20 ngành áp dụng và 50 ngành loại trừ
- [x] F03.07 Dùng được bằng bàn phím và trình đọc màn hình

### F04. Nhật ký danh mục và khóa nhật ký

- [x] F04.01 Sửa 4 chỗ test ở mục 2.4 trước
- [x] F04.02 Migration V46 và IT chặn sửa, xóa
- [x] F04.03 `AuditAction` thêm 8 mã và nhóm của chúng
- [x] F04.04 Ghi nhật ký tạo, sửa, ẩn, hiện, xóa danh mục
- [x] F04.05 Ghi nhật ký thuộc tính và đề xuất danh mục
- [x] F04.06 `WithdrawalService` ghi `WITHDRAWAL_REQUESTED` (Q7)
- [x] F04.07 Web: nhãn, bộ lọc, hộp chi tiết cho 8 mã
- [x] F04.08 IT: mỗi thao tác đúng một dòng nhật ký

### F05. Hoa hồng riêng của shop

- [x] F05.01 Gom khoảng cho phép vào một chỗ, dùng cho cả duyệt KYC và API mới (Q3)
- [x] F05.02 Hai API ở mục 3.5, bắt buộc có lý do
- [x] F05.03 Nhật ký và thông báo cho shop
- [x] F05.04 Khối "Shop có mức riêng" trên `/admin/commission`
- [x] F05.05 IT: đơn mới, đơn cũ, bỏ mức riêng, thiếu quyền

### F06. "Cần chú ý" dùng nhãn AI

- [x] F06.01 Đổi điều kiện `LOW_RATING` theo Q5 ở **cả hai** chỗ
- [x] F06.02 Ngưỡng 0,85 dùng chung một hằng số với hàng chờ kiểm duyệt của Admin
- [x] F06.03 Web: nhãn "AI nhận thấy tiêu cực"
- [x] F06.04 IT: ngưỡng AI và số đếm trên tab

### F07. Ba API còn thiếu

- [x] F07.01 `GET /seller/search`
- [x] F07.02 `GET /public/brands/verified`, có cache
- [x] F07.03 `GET /public/campaigns/{slug}` và `/slugs` theo Q6. Hết hạn trả `404 GNE-CMP-4041`
- [x] F07.04 Web: cờ `campaigns`, thống nhất DTO chiến dịch
- [x] F07.05 Bật 3 cờ ở 4 file, xóa `seller-search` khỏi danh sách chờ

### F08. Nghiệm thu

- [x] F08.01 `./mvnw clean verify`, `npm run verify`, Playwright
- [x] F08.02 Viết `docs/kiem-thu/kich-ban-ra-soat.md`
- [ ] F08.03 Bạn bấm tay các phần đã có code nhưng chưa chạy thật
- [x] F08.04 Cập nhật `CLAUDE.md` (migration tiếp theo), `CHECKLIST_TIEN_DO_UC.md`, `Usecase.md`, file Excel theo dõi

## Ghi chú

- F01.05: gọi thật cả 4 nhóm API trên CSDL tạm, mọi trường khớp DTO của web, không phải sửa. Chưa bấm tay trên giao diện.
- 2026-12-23: chủ dự án quyết định **bỏ** chức năng phân cụm khách hàng. Không thêm use case, bảng, màn hình hay mục menu nào cho phần này.

## Nhật ký

| Ngày | Việc | Commit / PR |
|---|---|---|
| 2026-12-23 | Lập plan từ kết quả rà soát code, chưa sửa code | |
| 2026-12-23 | Bỏ phân cụm khách hàng khỏi phạm vi, gỡ plan riêng của phần này | |
| 2026-12-23 | chốt Q1 đến Q7, sửa policy, ENTITY, API_SPEC | |
| 2026-12-23 | F01: bật 4 cờ, thêm phép kiểm cờ, kiểm 4 màn với API thật, Playwright 48 qua | |
| 2026-12-23 | F02 xong: 422 OVERLAP khi loại trừ ngành cha của ngành áp dụng, ngành có cha ẩn không chọn mới được, /seller/categories trả đủ 3 cấp; checkout và tìm kiếm cho cùng kết quả trên cây 3 cấp | |
| 2026-12-23 | F03 xong: ô chọn ngành dạng cây cho voucher shop và sàn, loại trừ nhiều ngành, câu xác nhận phạm vi, đã xem ở 9 theme và khổ 360 px. Sửa kèm: Tab tới ô tick bị khuất thì danh sách cuộn theo; hai mục nav Admin thiếu tên | |
| 2026-12-23 | F04 xong: V46 (8 mã nhật ký, trigger chỉ ghi thêm), nhật ký danh mục / thuộc tính / đề xuất / lệnh rút; bổ sung kèm 15 nhãn hành động cũ còn thiếu trên màn Nhật ký, có test đối chiếu enum | |
| 2026-12-23 | F05 xong: API xem / đặt / bỏ hoa hồng riêng của shop (0–8%, bắt buộc lý do, khóa dòng), dùng chung khoảng với duyệt KYC, báo cho shop, khối trên /admin/commission; nhật ký đổi hoa hồng hiện được giá trị cũ → mới | |
| 2026-12-23 | F06 xong: tab Cần chú ý gồm đánh giá từ 3 sao trở xuống hoặc AI báo tiêu cực ≥ 0,85, số đếm khớp danh sách, nhãn AI nhận thấy tiêu cực | |
| 2026-12-23 | F07 xong: tìm nhanh của shop, thương hiệu xác minh, trang chiến dịch đọc campaigns.yml; bật 3 cờ, danh sách chờ rỗng. Sửa thêm: badge đơn chờ xác nhận ở menu Seller luôn là 0; ô tìm sản phẩm coi % và _ là ký tự đại diện | |
| 2026-12-23 | F08: viết kịch bản bấm tay (16 ca), cập nhật CLAUDE.md, checklist, Usecase.md, Excel (trạng thái UC không đổi, chờ chạy thật) | |
| 2026-12-23 | F08.01: dựng sạch và chạy hết test backend chia 3 nhóm song song: 562 unit + 820 tích hợp, 0 lỗi, 1 bỏ qua; npm run verify 485 test; Playwright 56 qua, 8 bỏ qua (cần backend thật). Ba API mới đã xem trên web nối backend thật. Còn F08.03 chờ chủ dự án bấm tay | |
