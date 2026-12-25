# TIẾN ĐỘ: TÀI LIỆU

| | |
|---|---|
| Plan | [plan_tai_lieu.md](./plan_tai_lieu.md) |
| Cập nhật | 2026-12-25 |
| Trạng thái | Đang làm (48/49) |

`[ ]` chưa làm · `[~]` đang làm · `[x]` xong · `[-]` bỏ, kèm lý do

## Tổng quan

| Giai đoạn | Nội dung | Task | Xong | Phụ trách | Nhánh | Trạng thái |
|---|---|---|---|---|---|---|
| TL01 | Đường dẫn và mục lục | 3 | 3 | | `docs/fix-index-paths` | Xong |
| TL02 | Đăng nhập nhanh là Google và Zalo | 5 | 5 | | `docs/oauth-google-zalo` | Xong |
| TL03 | Usecase.md khớp với API và hành vi thật | 12 | 12 | | `docs/usecase-api-sync` | Xong |
| TL04 | Xác minh danh tính | 2 | 2 | | `docs/kyc-capabilities` | Xong |
| TL05 | Ghi chú đã cũ | 5 | 4 | | `docs/stale-notes` | Đang làm |
| TL06 | Phép kiểm chống lệch | 5 | 5 | | `feature/docs-usecase-check` | Xong |
| TL08 | Tài liệu đi cùng từng thay đổi | 14 | 14 | | — | Xong |
| TL07 | Chốt cuối | 3 | 3 | | `docs/final-sync` | Xong |
| **Tổng** | | **49** | **48** | | | |

## Công việc

### TL01. Đường dẫn và mục lục

- [x] **TL01.01** `CLAUDE.md` mục 8 ghi `diagrams/UseCaseDiagram/Document/Usecase.md`; đúng là `diagrams/UseCaseDiagram/Usecase.md`
- [x] **TL01.02** `CLAUDE.md` mục 2 thêm dòng cho bộ plan này; mục 8 thêm bộ kịch bản toàn diện
- [x] **TL01.03** `check-docs.mjs` kiểm luôn đường dẫn đặt trong dấu nháy ngược ở `CLAUDE.md`, vì phép kiểm hiện tại chỉ xem liên kết

### TL02. Đăng nhập nhanh là Google và Zalo

- [x] **TL02.01** Nguồn chuẩn trước: Usecase.md, ENTITY.md, API_SPEC.md, TECH_STACK_VA_QUY_UOC.md
- [x] **TL02.02** Tài liệu dẫn lại: SRS, Document_Vi, BRD, PRD, HLD, LLD, GIAI_NGHIA_ENTITY, UML_UseCase_PlantUML, implement, Kien_Thuc_Can_Nam, LUU_TRU_DU_LIEU, hai báo cáo chi phí và pháp lý
- [x] **TL02.03** Ba báo cáo phạm vi, đối chiếu giao diện, use case độc lập và CHECKLIST: ghi rõ Apple ngoài phạm vi TLCN
- [x] **TL02.04** `Quản Lý UseCase.xlsx`, sheet Tác nhân: "Google, Apple" thành "Google, Zalo"
- [x] **TL02.05** Ghi chú code nhắc Apple: `LoginService`, `PasswordChangeService`, `PasswordResetService`, `User`

### TL03. Usecase.md khớp với API và hành vi thật

- [x] **TL03.01** dòng 1051 → `POST /api/v1/checkout/preview`
- [x] **TL03.02** dòng 1541 → `/internal/vendor/{id}/kyc-result`
- [x] **TL03.03** dòng 1674 → `/vendor/analytics/overview`
- [x] **TL03.04** dòng 2532 → `/admin/notifications/unread-count`
- [x] **TL03.05** dòng 756, 780 → `PUT /seller/products`
- [x] **TL03.06** UC-ORD-01 → "lỗi 400"
- [x] **TL03.07** UC-VND-04, dòng 1562 → "MVP không chia quyền chi tiết"
- [x] **TL03.08** UC-VND-01 → Không nhắc mã OTP
- [x] **TL03.09** UC-PRO-05 → "giá 30 ngày gần nhất"
- [x] **TL03.10** UC-ADM-12 → Trang chiến dịch `/{slug}`
- [x] **TL03.11** UC-PAY-03 bước 7 → "hoàn kho"
- [x] **TL03.12** UC-ORD-06, dòng 1879 → Chênh lệch phí giữa các hãng do sàn chịu

### TL04. Xác minh danh tính

- [x] **TL04.01** Vector khuôn mặt chưa được lưu: sửa ENTITY:1158, GIAI_NGHIA_ENTITY:331, Usecase:1527 và 1535, SRS:372, DU_TOAN_AI:145, Kien_Thuc:214 và 218, LUU_TRU:484 và 494, TECH_STACK:615. Cột có sẵn trong CSDL giữ nguyên, ghi "chưa dùng"
- [x] **TL04.02** `liveness_score` là điểm chất lượng ảnh; quốc huy, vân tay và khuôn mặt trùng (`FACE_DUPLICATE`) chưa kiểm

### TL05. Ghi chú đã cũ

- [x] **TL05.01** `BAO_CAO_PHAM_VI_MVP.md:137` ghi bỏ VietQR và PhoBERT: cả hai đang có
- [x] **TL05.02** `docs/web-backend-handoff.md:71`, `:469`: cập nhật hoặc ghi rõ là tài liệu lịch sử
- [x] **TL05.03** `docs/kiem-thu/ket-qua-chay-that.md`: phần mở đầu ghi 11 lỗi, bảng có 16 dòng
- [~] **TL05.04** `docs/kiem-thu/README.md`: các dòng C5, C6, C8, C9, C11 "Chưa ghi" điền kết quả sau khi chạy plan nghiệm thu *(chờ chạy tay theo plan nghiệm thu)*
- [x] **TL05.05** Ghi chú code: `catalog.api.ts:5`, `product.api.ts:44`, `KycSubmittedNotificationListener.java:29`, "18 mục" ở `nav.ts`, "4 API chưa làm" ở `deploy/.env.example`

### TL06. Phép kiểm chống lệch

- [x] **TL06.01** `check-docs.mjs`: mỗi mã UC trong Usecase.md có ít nhất một ca trong `docs/kiem-thu/toan-dien/`, và không có ca cho UC không tồn tại
- [x] **TL06.02** Mọi đường dẫn API trong Usecase.md có trong controller
- [x] **TL06.03** Mọi mã `GNE-…` trong tài liệu và kịch bản có trong `ErrorCode.java`
- [x] **TL06.04** Tổng số ca trong README kịch bản khớp với số dòng thật; mã ca không trùng
- [x] **TL06.05** Test cho từng phép kiểm mới trong `check-docs.test.mjs`

### TL08. Tài liệu đi cùng từng thay đổi

- [x] **TL08.01** SL01 → Usecase.md (UC-ORD-01, UC-ORD-07, UC-CAT-08, UC-ADM-03, UC-PRO-06); API_SPEC 3.10, 6.1, 6.8, 6.10
- [x] **TL08.02** SL02 → API_SPEC (trả hàng, chi tiết đơn, mục 16 enum); ENTITY phụ lục A; UC-SUP-01 đến UC-SUP-03
- [x] **TL08.03** SL03 → API_SPEC (trang shop, trang sản phẩm); UC-CAT-16
- [x] **TL08.04** SL04 → Usecase.md (UC-VND-02, UC-VND-03); ENTITY 1.6; `server-python/README.md`; `kyc-viec-chua-lam.md`
- [x] **TL08.05** SL05, SL06 → API_SPEC nếu API trả thêm mốc thời gian; CLAUDE.md mục 9
- [x] **TL08.06** SL07 → Policy tiền: 9.1, 10.3, 10.4, bảng tham số 14.1, checklist QA mục 15
- [x] **TL08.07** SL07 → Usecase.md: UC-LOG-01, UC-LOG-16, UC-ORD-09, UC-ORD-10, UC-VND-08; SRS
- [x] **TL08.08** SL07 → API_SPEC 7.3, 12.2, 16.4; LLD 6.2 và 10; Document_Vi 3.4
- [x] **TL08.09** SL07 → ENTITY, GIAI_NGHIA_ENTITY: `orders.shipping_expected_at`
- [x] **TL08.10** SL07 → `docs/cau-hinh-moi-truong.md`, `.env.example`, `deploy/.env.example`
- [x] **TL08.11** SL07 → Trang chính sách `help-center`, `shipping`, `seller-terms`
- [x] **TL08.12** CU01 đến CU07 → `docs/tu-dien-giao-dien.md`, mục lục tài liệu, CLAUDE.md mục 5
- [x] **TL08.13** CS02 → Sơ đồ trang, BAO_CAO_DOI_CHIEU_GIAO_DIEN
- [x] **TL08.14** Mọi giai đoạn → `docs/kiem-thu/toan-dien/`, CHECKLIST_TIEN_DO_UC, file tiến độ

### TL07. Chốt cuối

- [x] **TL07.01** Cập nhật API_SPEC, ENTITY, checklist theo những gì các plan khác đã đổi
- [x] **TL07.02** Chạy `node scripts/check-docs.mjs --write`, `python scripts/sync-usecase-status.py --write`
- [x] **TL07.03** Cập nhật CLAUDE.md mục 2 và mục 9

## Nhật ký

| Ngày | Việc | PR |
|---|---|---|
| 2026-12-24 | Lập plan; bổ sung SL07 (tự hủy sau 7 ngày trễ) và TL08 (tài liệu đi cùng thay đổi). Chưa sửa code | |
| 2026-12-25 | TL08.01 làm cùng SL01 | |
| 2026-12-25 | TL08.02 làm cùng SL02 | |
| 2026-12-25 | TL08.06–TL08.10 làm cùng SL07 | |
| 2026-12-25 | TL08.03 làm cùng SL03 | |
| 2026-12-25 | TL08.04 làm cùng SL04 | |
| 2026-12-25 | TL08.13: BAO_CAO_DOI_CHIEU S27; sơ đồ trang tự sinh từ danh sách trang | |
| 2026-12-25 | TL08.11: mốc trễ bàn giao có ở ba trang chính sách | |
| 2026-12-25 | TL01: sửa đường dẫn Usecase.md, thêm bộ plan và bộ kịch bản vào CLAUDE.md; check-docs kiểm đường dẫn trong dấu nháy ngược của CLAUDE.md | |
| 2026-12-25 | TL02: Google / Zalo ở mọi tài liệu, sơ đồ, java-code, Excel (sửa trong zip để giữ định dạng); bỏ biến APPLE_* ở deploy/.env.example; lịch sử phiên bản và ADR 0007 giữ nguyên | |
| 2026-12-25 | TL03: sửa 12 chỗ lệch ở Usecase.md; thêm mã lỗi đúng cho UC-ADM-04 khi rút quá số dư | |
| 2026-12-25 | TL04: ghi đúng việc AI không lưu vector khuôn mặt; sửa thêm ngưỡng khớp mặt cũ (0,60 / 0,85) ở ENTITY và Kien_Thuc | |
| 2026-12-25 | TL05: sửa ghi chú cũ; tài liệu bàn giao web đã ghi là lưu trữ; dòng 'Chưa ghi' chờ kết quả nghiệm thu | |
| 2026-12-25 | TL08.05: CLAUDE.md mục 9 ghi cách thêm nhãn cho enum mới | |
| 2026-12-25 | TL08.12: từ điển và CLAUDE.md mục 5 trỏ tới phép kiểm | |
| 2026-12-25 | TL06: bốn phép kiểm mới trong check-docs (API ở Usecase.md, mã lỗi lạ, use case và ca kiểm thử, bảng phủ), 2 test, 8 ngoại lệ có lý do; bộ kịch bản thêm SQL tua hạn bàn giao | |
| 2026-12-25 | TL07, TL08.14: CLAUDE.md, CHANGELOG, checklist, số liệu, Usecase.md và Excel khớp code; bộ kịch bản có SQL và tác vụ trễ bàn giao. TL05.04 chờ người chạy tay | |
