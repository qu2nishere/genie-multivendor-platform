# PLAN ĐỒNG BỘ TÀI LIỆU

| | |
|---|---|
| Ngày lập | 2026-12-24 |
| Mã task | `TLxx.yy` |
| Theo dõi | [progress_tai_lieu.md](./progress_tai_lieu.md) |
| Mục lục bộ plan | [README.md](./README.md) |
| Phạm vi | `docs/`, `CLAUDE.md`, ghi chú cũ trong code |
| Nguyên tắc | Tài liệu theo code khi code đúng ý đồ; code sai thì sửa ở [plan_logic.md](./plan_logic.md) |
| Trạng thái | Chưa làm |

Số dòng tính theo bản ngày 2026-12-24. Tìm theo nội dung nếu dòng đã xê dịch.

## Công việc

### TL01. Đường dẫn và mục lục

**Nhánh** `docs/fix-index-paths` · **PR** `docs(common): fix broken pointers in project guide`

- **TL01.01** `CLAUDE.md` mục 8 ghi `diagrams/UseCaseDiagram/Document/Usecase.md`; đúng là `diagrams/UseCaseDiagram/Usecase.md`.
- **TL01.02** `CLAUDE.md` mục 2 thêm dòng cho bộ plan này; mục 8 thêm bộ kịch bản toàn diện.
- **TL01.03** `check-docs.mjs` kiểm luôn đường dẫn đặt trong dấu nháy ngược ở `CLAUDE.md`, vì phép kiểm hiện tại chỉ xem liên kết.

### TL02. Đăng nhập nhanh là Google và Zalo

**Nhánh** `docs/oauth-google-zalo` · **PR** `docs(auth): replace apple sign-in with zalo`

Code làm Google và Zalo, không có Apple. Mã UC-AUTH-03 giữ nguyên.

- **TL02.01** Nguồn chuẩn trước: Usecase.md, ENTITY.md, API_SPEC.md, TECH_STACK_VA_QUY_UOC.md.
- **TL02.02** Tài liệu dẫn lại: SRS, Document_Vi, BRD, PRD, HLD, LLD, GIAI_NGHIA_ENTITY, UML_UseCase_PlantUML, implement, Kien_Thuc_Can_Nam, LUU_TRU_DU_LIEU, hai báo cáo chi phí và pháp lý.
- **TL02.03** Ba báo cáo phạm vi, đối chiếu giao diện, use case độc lập và CHECKLIST: ghi rõ Apple ngoài phạm vi TLCN.
- **TL02.04** `Quản Lý UseCase.xlsx`, sheet Tác nhân: "Google, Apple" thành "Google, Zalo".
- **TL02.05** Ghi chú code nhắc Apple: `LoginService`, `PasswordChangeService`, `PasswordResetService`, `User`. Không đổi tên cột.

**Xong khi:** tìm "Apple" trong `docs/` chỉ còn chỗ nói ngoài phạm vi và tên sản phẩm.

### TL03. Usecase.md khớp với API và hành vi thật

**Nhánh** `docs/usecase-api-sync` · **PR** `docs(api): align use case spec with real endpoints`

| Task | Chỗ | Đang ghi | Đúng |
|---|---|---|---|
| **TL03.01** | dòng 1051 | `POST /api/v1/checkout/preview` | `POST /api/v1/me/checkout/preview` |
| **TL03.02** | dòng 1541 | `/internal/vendor/{id}/kyc-result` | `PATCH /api/v1/internal/kyc/{id}/result` |
| **TL03.03** | dòng 1674 | `/vendor/analytics/overview` | Đường dẫn `/seller/…` ở API_SPEC |
| **TL03.04** | dòng 2532 | `/admin/notifications/unread-count` | Đường dẫn thật ở API_SPEC |
| **TL03.05** | dòng 756, 780 | `PUT /seller/products` | Thêm `/{id}` |
| **TL03.06** | UC-ORD-01 | "lỗi 400" | `409 GNE-INV-4094` |
| **TL03.07** | UC-VND-04, dòng 1562 | "MVP không chia quyền chi tiết" | Cần quyền `REVIEW_KYC` |
| **TL03.08** | UC-VND-01 | Không nhắc mã OTP | Mở shop cần mã OTP gửi email |
| **TL03.09** | UC-PRO-05 | "giá 30 ngày gần nhất" | So với giá đang bán, giảm ít nhất 15% |
| **TL03.10** | UC-ADM-12 | Trang chiến dịch `/{slug}` | `/campaign/{slug}` |
| **TL03.11** | UC-PAY-03 bước 7 | "hoàn kho" | Trả lại hàng đang giữ; đối chiếu với code trước khi sửa |
| **TL03.12** | UC-ORD-06, dòng 1879 | Chênh lệch phí giữa các hãng do sàn chịu | Đối chiếu policy 2.2 rồi ghi theo policy |

### TL04. Xác minh danh tính

**Nhánh** `docs/kyc-capabilities` · **PR** `docs(vendor): state what identity checks really do`

- **TL04.01** Vector khuôn mặt chưa được lưu: sửa ENTITY:1158, GIAI_NGHIA_ENTITY:331, Usecase:1527 và 1535, SRS:372, DU_TOAN_AI:145, Kien_Thuc:214 và 218, LUU_TRU:484 và 494, TECH_STACK:615. Cột có sẵn trong CSDL giữ nguyên, ghi "chưa dùng".
- **TL04.02** `liveness_score` là điểm chất lượng ảnh; quốc huy, vân tay và khuôn mặt trùng (`FACE_DUPLICATE`) chưa kiểm. Làm cùng SL04.05, không sửa hai lần.

### TL05. Ghi chú đã cũ

**Nhánh** `docs/stale-notes` · **PR** `docs(common): remove outdated status notes`

- **TL05.01** `BAO_CAO_PHAM_VI_MVP.md:137` ghi bỏ VietQR và PhoBERT: cả hai đang có. `BAO_CAO_UC_DOC_LAP.md:114` ghi UC-CAT-17 là dữ liệu mẫu: đối chiếu checklist.
- **TL05.02** `docs/web-backend-handoff.md:71`, `:469`: cập nhật hoặc ghi rõ là tài liệu lịch sử.
- **TL05.03** `docs/kiem-thu/ket-qua-chay-that.md`: phần mở đầu ghi 11 lỗi, bảng có 16 dòng.
- **TL05.04** `docs/kiem-thu/README.md`: các dòng C5, C6, C8, C9, C11 "Chưa ghi" điền kết quả sau khi chạy plan nghiệm thu.
- **TL05.05** Ghi chú code: `catalog.api.ts:5`, `product.api.ts:44`, `KycSubmittedNotificationListener.java:29`, "18 mục" ở `nav.ts`, "4 API chưa làm" ở `deploy/.env.example`.

### TL06. Phép kiểm chống lệch

**Nhánh** `feature/docs-usecase-check` · **PR** `test(common): check use case docs against code and test cases`

- **TL06.01** `check-docs.mjs`: mỗi mã UC trong Usecase.md có ít nhất một ca trong `docs/kiem-thu/toan-dien/`, và không có ca cho UC không tồn tại.
- **TL06.02** Mọi đường dẫn API trong Usecase.md có trong controller. Chỗ cố ý khác khai ở `scripts/docs-check-allow.json` kèm lý do.
- **TL06.03** Mọi mã `GNE-…` trong tài liệu và kịch bản có trong `ErrorCode.java`.
- **TL06.04** Tổng số ca trong README kịch bản khớp với số dòng thật; mã ca không trùng.
- **TL06.05** Test cho từng phép kiểm mới trong `check-docs.test.mjs`.

**Xong khi:** đổi thử một đường dẫn trong Usecase.md thì CI đỏ.

### TL08. Tài liệu đi cùng từng thay đổi

Không có PR riêng: mỗi dòng làm **trong PR của giai đoạn đó**. Người duyệt PR đối chiếu bảng này; TL07 kiểm lại lần cuối.

| Task | Đi cùng | Tài liệu phải sửa | Nội dung |
|---|---|---|---|
| **TL08.01** | SL01 | Usecase.md (UC-ORD-01, UC-ORD-07, UC-CAT-08, UC-ADM-03, UC-PRO-06); API_SPEC 3.10, 6.1, 6.8, 6.10 | Hàng của shop bị khóa không mua được; mã `GNE-CAT-4042` khi đặt hàng; Flash Sale lọc hàng khóa |
| **TL08.02** | SL02 | API_SPEC (trả hàng, chi tiết đơn, mục 16 enum); ENTITY phụ lục A; UC-SUP-01 đến UC-SUP-03 | `close_reason`, `message_from`, lý do `CARRIER_LOST` |
| **TL08.03** | SL03 | API_SPEC (trang shop, trang sản phẩm); UC-CAT-16 | `is_online` là kết nối thật |
| **TL08.04** | SL04 | Usecase.md (UC-VND-02, UC-VND-03); ENTITY 1.6; `server-python/README.md`; `kyc-viec-chua-lam.md` | Phần kiểm người thật chưa có; làm cùng TL04 |
| **TL08.05** | SL05, SL06 | API_SPEC nếu API trả thêm mốc thời gian; CLAUDE.md mục 9 | Phép kiểm nhãn enum và cách thêm enum mới |
| **TL08.06** | SL07 | Policy tiền: 9.1, 10.3, 10.4, bảng tham số 14.1, checklist QA mục 15 | Hạn bàn giao, tự hủy sau 7 ngày trễ, ai chịu tiền. **Sửa trước code** |
| **TL08.07** | SL07 | Usecase.md: UC-LOG-01, UC-LOG-16, UC-ORD-09, UC-ORD-10, UC-VND-08; SRS | Luồng nhắc và tự hủy; tính vào tỷ lệ hủy của shop |
| **TL08.08** | SL07 | API_SPEC 7.3, 12.2, 16.4; LLD 6.2 và 10; Document_Vi 3.4 | Lý do `HANDOVER_TIMEOUT`, tác vụ mới, mũi tên trạng thái |
| **TL08.09** | SL07 | ENTITY, GIAI_NGHIA_ENTITY: `orders.shipping_expected_at` | Đang ghi "ngày dự kiến giao hàng", thực chất là hạn shop bàn giao |
| **TL08.10** | SL07 | `docs/cau-hinh-moi-truong.md`, `.env.example`, `deploy/.env.example` | Chỉ khi tham số được đưa ra biến môi trường |
| **TL08.11** | SL07 | Trang chính sách `help-center`, `shipping`, `seller-terms` | Khách biết quyền hủy, shop biết mốc 7 ngày; làm cùng CS01, CS03 |
| **TL08.12** | CU01 đến CU07 | `docs/tu-dien-giao-dien.md`, mục lục tài liệu, CLAUDE.md mục 5 | Từ điển và phép kiểm từ kỹ thuật |
| **TL08.13** | CS02 | Sơ đồ trang, BAO_CAO_DOI_CHIEU_GIAO_DIEN | Bỏ trang tuyển dụng, chuyển hướng |
| **TL08.14** | Mọi giai đoạn | `docs/kiem-thu/toan-dien/`, CHECKLIST_TIEN_DO_UC, file tiến độ | Ca kiểm thử đúng hành vi mới; thêm SQL tua thời gian cho hạn bàn giao |

**Xong khi:** mỗi PR có dòng "Tài liệu đã sửa" trỏ về mã TL08 tương ứng; `node scripts/check-docs.mjs` xanh.

### TL07. Chốt cuối

**Nhánh** `docs/final-sync` · **PR** `docs(common): sync status after the full pass`

- **TL07.01** Cập nhật API_SPEC, ENTITY, checklist theo những gì các plan khác đã đổi.
- **TL07.02** Chạy `node scripts/check-docs.mjs --write`, `python scripts/sync-usecase-status.py --write`.
- **TL07.03** Cập nhật CLAUDE.md mục 2 và mục 9.

## Rủi ro

| Rủi ro | Cách xử lý |
|---|---|
| Tài liệu đã nộp cho giảng viên khác bản mới | Giữ bản đã nộp bằng tag git trước TL02 |
| Sửa bằng tìm và thay hàng loạt làm hỏng câu | Đọc từng chỗ; "Apple" còn là tên hãng trong dữ liệu sản phẩm |
| File Excel không xem được khác biệt khi duyệt PR | Ghi ô đã sửa trong mô tả PR |
